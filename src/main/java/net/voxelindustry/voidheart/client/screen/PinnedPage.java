package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.research.PinnedPayloads;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One research page pinned to the screen while the player builds: a card of how its item is made, of a litany, of a rune pattern, or of a
 * guide such as the Chart of Habits, in the corner of the world and beside any inventory with room for it. The page pins and unpins it, as does the pin's mark on the card beside any screen, and the read key held over nothing opens it
 * again. Beside a container it marks what the container holds and offers to take what the craft lacks, and beside a crafting table it offers to lay the
 * craft out.
 */
public final class PinnedPage
{
    private static final int MARGIN     = 4;
    private static final int CTA_HEIGHT = 14;
    private static final int CTA_GAP    = 2;

    /** A plate under the card beside a screen, and what pressing it does. */
    private record Action(ResearchButton button, Runnable act)
    {
    }

    private static @Nullable ResearchButton gatherButton;
    private static @Nullable ResearchButton placeButton;
    /** The plates drawn under the card this frame, for the click that follows. */
    private static final List<Action> shownActions = new ArrayList<>();
    /** The card drawn beside the open screen this frame, whose pin's mark a click presses. */
    private static @Nullable ResearchItemPage shownBeside;
    /** Whether a plate took the last press, so its release does not reach the screen, which would throw what the cursor carries. */
    private static boolean            pressTaken;

    private static @Nullable ResearchItemPage card;
    private static final LitanyCard           litanyCard = new LitanyCard();
    private static final HabitsCard           habitsCard = new HabitsCard();
    private static final PatternCard          patternCard = new PatternCard();
    /** Whether the pattern's card was drawn beside the open screen this frame, so its pin's mark takes a click. */
    private static boolean                    patternBeside;
    /** Whether the guide's card was drawn beside the open screen this frame, so its pin's mark and tooltips answer the cursor. */
    private static boolean                    guideBeside;
    private static HabitsCard.@Nullable Model guideModel;
    private static @Nullable Identifier       guideModelId;
    private static @Nullable Object           guideModelLevel;
    private static @Nullable Object           guideModelSnapshot;
    /** Whether the litany card was drawn beside the open screen this frame, so its pin's mark takes a click. */
    private static boolean                    litanyBeside;
    /** Where the card beside the open screen was last drawn, so a click on it is never taken for one outside the screen's panel. */
    private static ResearchItemPage.@Nullable Rect besideBounds;
    private static LitanyCard.@Nullable Model litanyModel;
    private static @Nullable Identifier       litanyModelId;
    private static @Nullable Object           litanyModelLevel;
    private static @Nullable Object           litanyModelSnapshot;
    // What the card was built from, so it is built again only once one of them changes
    private static @Nullable Identifier       cardItem;
    private static @Nullable Object           cardSnapshot;
    private static @Nullable Object           cardSheets;
    private static @Nullable Object           cardLevel;

    private PinnedPage()
    {
    }

    public static void register()
    {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(MODID, "pinned_page"), PinnedPage::extractHud);
        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) ->
        {
            // The Reckoning's orders and the Graving Table's graph already fill the room left of their panels
            if (screen instanceof AbstractContainerScreen<?> container && !(screen instanceof ResearchScreen) && !(screen instanceof GravingScreen)
                && !(screen instanceof HoardScreen hoard && hoard.getMenu().isWorks()))
            {
                shownActions.clear();
                shownBeside = null;
                besideBounds = null;
                ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, partialTick) -> extractBeside(container, graphics, mouseX, mouseY, partialTick));
                ScreenMouseEvents.allowMouseClick(screen).register((shown, event) ->
                {
                    pressTaken = pressAction(event.x(), event.y(), event.button());
                    return !pressTaken;
                });
                ScreenMouseEvents.allowMouseRelease(screen).register((shown, event) ->
                {
                    boolean taken = pressTaken;
                    pressTaken = false;
                    return !taken;
                });
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> forget());
    }

    /** The item whose page is pinned, or null when none is, or a litany is. */
    public static @Nullable Identifier pinned()
    {
        var saved = VoidHeartConfig.HANDLER.instance().researchPinnedPage;
        return saved.isEmpty() ? null : Identifier.tryParse(saved);
    }

    /** The litany whose page is pinned, or null when none is, or an item's is. */
    public static @Nullable Identifier pinnedLitany()
    {
        var saved = VoidHeartConfig.HANDLER.instance().researchPinnedLitany;
        return saved.isEmpty() ? null : Identifier.tryParse(saved);
    }

    /** The guide pinned, or null when none is. */
    public static @Nullable Identifier pinnedGuide()
    {
        var saved = VoidHeartConfig.HANDLER.instance().researchPinnedGuide;
        return saved.isEmpty() ? null : Identifier.tryParse(saved);
    }

    /** The rune pattern pinned, or null when none is. */
    public static @Nullable Identifier pinnedPattern()
    {
        var saved = VoidHeartConfig.HANDLER.instance().researchPinnedPattern;
        return saved.isEmpty() ? null : Identifier.tryParse(saved);
    }

    public static boolean isPatternPinned(Identifier pattern)
    {
        return pattern.equals(pinnedPattern());
    }

    public static boolean isGuidePinned(Identifier guide)
    {
        return guide.equals(pinnedGuide());
    }

    public static boolean isPinned(Identifier item)
    {
        return item.equals(pinned());
    }

    public static boolean isLitanyPinned(Identifier litany)
    {
        return litany.equals(pinnedLitany());
    }

    /** Whether anything is pinned, an item's page or a litany's. */
    public static boolean anyPinned()
    {
        return pinned() != null || pinnedLitany() != null || pinnedGuide() != null || pinnedPattern() != null;
    }

    /** Pins the page, or unpins it if it was the one pinned. Only one page is pinned at once, so pinning it unpins a litany. */
    public static void toggle(Identifier item)
    {
        var config = VoidHeartConfig.HANDLER.instance();
        config.researchPinnedPage = isPinned(item) ? "" : item.toString();
        config.researchPinnedLitany = "";
        config.researchPinnedGuide = "";
        config.researchPinnedPattern = "";
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** Pins a litany's page, or unpins it if it was the one pinned, unpinning any item's page. */
    public static void toggleLitany(Identifier litany)
    {
        var config = VoidHeartConfig.HANDLER.instance();
        config.researchPinnedLitany = isLitanyPinned(litany) ? "" : litany.toString();
        config.researchPinnedPage = "";
        config.researchPinnedGuide = "";
        config.researchPinnedPattern = "";
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** Pins a guide, or unpins it if it was the one pinned, unpinning any page or litany. */
    public static void toggleGuide(Identifier guide)
    {
        var config = VoidHeartConfig.HANDLER.instance();
        config.researchPinnedGuide = isGuidePinned(guide) ? "" : guide.toString();
        config.researchPinnedPattern = "";
        config.researchPinnedPage = "";
        config.researchPinnedLitany = "";
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** Pins a rune pattern in place of whatever was pinned. */
    public static void pinPattern(Identifier pattern)
    {
        var config = VoidHeartConfig.HANDLER.instance();
        config.researchPinnedPattern = pattern.toString();
        config.researchPinnedPage = "";
        config.researchPinnedLitany = "";
        config.researchPinnedGuide = "";
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** Unpins whatever is pinned. */
    public static void unpin()
    {
        var config = VoidHeartConfig.HANDLER.instance();
        config.researchPinnedPage = "";
        config.researchPinnedLitany = "";
        config.researchPinnedGuide = "";
        config.researchPinnedPattern = "";
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** The pinned page, if the research still has something to say of it. */
    static @Nullable Identifier readable()
    {
        var item = pinned();
        return item != null && ResearchScreen.destinationOf(item).leadsAnywhere() ? item : null;
    }

    /** The pinned litany, if a research teaching it is in the player's sight. */
    static @Nullable Identifier readableLitany()
    {
        var litany = pinnedLitany();
        return litany != null && ResearchScreen.litanyInSight(litany) ? litany : null;
    }

    /** The pinned guide, if the research it belongs to is in the player's sight. */
    static @Nullable Identifier readableGuide()
    {
        var guide = pinnedGuide();
        return guide != null && ResearchScreen.guideInSight(guide) ? guide : null;
    }

    private static void forget()
    {
        guideModel = null;
        guideModelId = null;
        guideModelLevel = null;
        guideModelSnapshot = null;
        litanyModel = null;
        litanyModelId = null;
        litanyModelLevel = null;
        litanyModelSnapshot = null;
        card = null;
        cardItem = null;
        cardSnapshot = null;
        cardSheets = null;
        cardLevel = null;
    }

    private static @Nullable ResearchItemPage card(Minecraft minecraft)
    {
        var item = pinned();
        if (item == null || minecraft.level == null)
            return null;
        if (!item.equals(cardItem) || cardSnapshot != ResearchScreen.snapshot || cardSheets != ResearchScreen.recipeSheets || cardLevel != minecraft.level)
        {
            cardItem = item;
            cardSnapshot = ResearchScreen.snapshot;
            cardSheets = ResearchScreen.recipeSheets;
            cardLevel = minecraft.level;
            card = ResearchScreen.cardOf(item);
        }
        return card;
    }

    /**
     * The pinned litany as its card shows it, or null while no research in the player's sight teaches it, as a pin carried into another world may be. Built
     * again only once the litany, the level or what the player knows changes.
     */
    static LitanyCard.@Nullable Model litany(Minecraft minecraft)
    {
        var id = pinnedLitany();
        if (id == null || minecraft.level == null)
            return null;
        if (!id.equals(litanyModelId) || litanyModelLevel != minecraft.level || litanyModelSnapshot != ResearchScreen.snapshot)
        {
            litanyModelId = id;
            litanyModelLevel = minecraft.level;
            litanyModelSnapshot = ResearchScreen.snapshot;
            litanyModel = ResearchScreen.litanyInSight(id) ? LitanyCard.of(id) : null;
        }
        return litanyModel;
    }

    /**
     * The pinned guide as its card shows it, or null while its research is hidden from the player. Built again only once the guide, the level or what
     * the player knows changes.
     */
    static HabitsCard.@Nullable Model guide(Minecraft minecraft)
    {
        var id = pinnedGuide();
        if (id == null || minecraft.level == null)
            return null;
        if (!id.equals(guideModelId) || guideModelLevel != minecraft.level || guideModelSnapshot != ResearchScreen.snapshot)
        {
            guideModelId = id;
            guideModelLevel = minecraft.level;
            guideModelSnapshot = ResearchScreen.snapshot;
            guideModel = id.equals(ResearchGuides.CRYSTAL_HABITS) ? ResearchScreen.habitsCardOf() : null;
        }
        return guideModel;
    }

    /** The pinned rune pattern, or null while the research teaching it is hidden from the player, as a pin carried into another world may be. */
    static @Nullable ComplexPattern pattern(Minecraft minecraft)
    {
        var id = pinnedPattern();
        if (id == null || minecraft.level == null)
            return null;
        return ComplexPatterns.byId(id).filter(pattern -> ResearchScreen.researchInSight(pattern.teacher())).orElse(null);
    }

    /** Whether a card is drawn now, for tests: in the world or beside the open screen. */
    public static boolean showing()
    {
        var minecraft = Minecraft.getInstance();
        return card(minecraft) != null || litany(minecraft) != null || guide(minecraft) != null || pattern(minecraft) != null;
    }

    /** What the player carries of each temper's shards. */
    static LitanyCard.Stock carriedShards(Minecraft minecraft)
    {
        return new LitanyCard.Stock()
        {
            @Override
            public int carried(net.voxelindustry.voidheart.common.content.rune.Glyph temper)
            {
                if (minecraft.player == null)
                    return 0;
                var inventory = minecraft.player.getInventory();
                int count = 0;
                for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                    if (net.voxelindustry.voidheart.common.content.rune.GravingMenu.isShardOf(inventory.getItem(slot), temper.habit()))
                        count += inventory.getItem(slot).getCount();
                return count;
            }

            @Override
            public int reachable(net.voxelindustry.voidheart.common.content.rune.Glyph temper)
            {
                return carried(temper);
            }
        };
    }

    /** What laying the pinned pattern on a tablet takes, or null once the player carries it laid. */
    private static @Nullable List<PatternCard.Need> patternNeeds(Minecraft minecraft, ComplexPattern pattern)
    {
        if (PatternCard.carries(minecraft.player, pattern))
            return null;
        // A pattern of one rune is meant for a slate first, whose glyphs are then its whole price
        var price = pattern.single() ? GravingPrice.of(pattern.design().nodes().getFirst().placements()) : GravingPrice.of(pattern.design());
        return PatternCard.needs(price, minecraft.player, PatternCard.Reach.NOTHING);
    }

    private static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() != null || minecraft.getDebugOverlay().showDebugScreen())
            return;
        var guide = guide(minecraft);
        if (guide != null)
        {
            var footer = ReadKey.READ.isUnbound() ? null : Component.translatable(MODID + ".research.pin.read", ReadKey.READ.getTranslatedKeyMessage());
            // The chart is a row per habit, so it is given more of the screen's height than a recipe's card
            habitsCard.extract(graphics, minecraft.font, MARGIN, MARGIN, graphics.guiHeight() * 2 / 3, guide, footer, -1, -1);
            return;
        }
        var pattern = pattern(minecraft);
        if (pattern != null)
        {
            var footer = ReadKey.READ.isUnbound() ? List.<Component>of() : List.<Component>of(Component.translatable(MODID + ".research.pin.read", ReadKey.READ.getTranslatedKeyMessage()));
            var needs = patternNeeds(minecraft, pattern);
            var notes = new ArrayList<Component>(needs == null ? PatternCard.laying(pattern) : List.of());
            notes.addAll(footer);
            // How to lay it takes more lines than what it costs, and is what the card is for out there
            int height = needs == null ? graphics.guiHeight() - MARGIN * 2 : graphics.guiHeight() * 2 / 3;
            patternCard.extract(graphics, minecraft.font, MARGIN, MARGIN, height, pattern, needs, notes, null, -1, -1, 0);
            return;
        }
        var litany = litany(minecraft);
        if (litany != null)
        {
            var footer = ReadKey.READ.isUnbound() ? List.<Component>of() : List.<Component>of(Component.translatable(MODID + ".research.pin.read", ReadKey.READ.getTranslatedKeyMessage()));
            litanyCard.extract(graphics, minecraft.font, MARGIN, MARGIN, graphics.guiHeight() / 2, litany, carriedShards(minecraft), footer, null, -1, -1, 0);
            return;
        }
        var shown = card(minecraft);
        if (shown == null)
            return;
        var footer = ReadKey.READ.isUnbound() ? null : Component.translatable(MODID + ".research.pin.read", ReadKey.READ.getTranslatedKeyMessage());
        shown.extractCard(graphics, MARGIN, MARGIN, graphics.guiHeight() / 2, stock(minecraft, null), footer);
    }

    /** Left of the inventory, when the screen leaves it the room, with the plates that act on it beneath and the tooltip of what is under the cursor. */
    private static void extractBeside(AbstractContainerScreen<?> container, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        shownActions.clear();
        shownBeside = null;
        litanyBeside = false;
        guideBeside = false;
        patternBeside = false;
        besideBounds = null;
        var minecraft = Minecraft.getInstance();
        int left = ((ContainerScreenHoveredSlotAccessor) container).voidheart$leftPos();
        var guide = guide(minecraft);
        if (guide != null)
        {
            if (left < HabitsCard.WIDTH + MARGIN * 2)
                return;
            graphics.nextStratum();
            int guideX = Math.max(MARGIN, (left - HabitsCard.WIDTH) / 2);
            int drawn = habitsCard.extract(graphics, minecraft.font, guideX, MARGIN, graphics.guiHeight() - MARGIN * 2, guide, null, mouseX, mouseY);
            guideBeside = true;
            besideBounds = new ResearchItemPage.Rect(guideX, MARGIN, HabitsCard.WIDTH, drawn);
            var tooltip = habitsCard.tooltip(mouseX, mouseY);
            if (!tooltip.isEmpty())
            {
                ResearchScreen.wrappedTooltip(graphics, minecraft.font, tooltip, mouseX, mouseY);
                graphics.extractDeferredElements(mouseX, mouseY, partialTick);
            }
            return;
        }
        var pattern = pattern(minecraft);
        if (pattern != null)
        {
            if (left < PatternCard.WIDTH + MARGIN * 2)
                return;
            graphics.nextStratum();
            int patternX = Math.max(MARGIN, (left - PatternCard.WIDTH) / 2);
            var needs = patternNeeds(minecraft, pattern);
            int drawn = patternCard.extract(graphics, minecraft.font, patternX, MARGIN, graphics.guiHeight() - MARGIN * 2, pattern, needs,
                    needs == null ? PatternCard.laying(pattern) : List.of(), null, mouseX, mouseY, partialTick);
            patternBeside = true;
            besideBounds = new ResearchItemPage.Rect(patternX, MARGIN, PatternCard.WIDTH, drawn);
            var tooltip = patternCard.tooltip(mouseX, mouseY);
            if (!tooltip.isEmpty())
            {
                ResearchScreen.wrappedTooltip(graphics, minecraft.font, tooltip, mouseX, mouseY);
                graphics.extractDeferredElements(mouseX, mouseY, partialTick);
            }
            return;
        }
        var litany = litany(minecraft);
        if (litany != null)
        {
            if (left < LitanyCard.WIDTH + MARGIN * 2)
                return;
            graphics.nextStratum();
            int litanyX = Math.max(MARGIN, (left - LitanyCard.WIDTH) / 2);
            int drawn = litanyCard.extract(graphics, minecraft.font, litanyX, MARGIN, graphics.guiHeight() - MARGIN * 2, litany, carriedShards(minecraft), List.of(),
                    null, mouseX, mouseY, partialTick);
            litanyBeside = true;
            besideBounds = new ResearchItemPage.Rect(litanyX, MARGIN, LitanyCard.WIDTH, drawn);
            var tooltip = litanyCard.tooltip(mouseX, mouseY);
            if (!tooltip.isEmpty())
            {
                ResearchScreen.wrappedTooltip(graphics, minecraft.font, tooltip, mouseX, mouseY);
                graphics.extractDeferredElements(mouseX, mouseY, partialTick);
            }
            return;
        }
        if (left < ResearchItemPage.CARD_WIDTH + MARGIN * 2)
            return;
        var shown = card(minecraft);
        if (shown == null)
            return;

        // The creative screen's items are no container the player opened
        var menu = container instanceof CreativeModeInventoryScreen ? null : container.getMenu();
        var stock = stock(minecraft, menu);
        // Only what the card still shows with a plate under it is offered, so a plate never acts on a recipe cut off the card
        var actions = actions(shown, shown.needs(graphics.guiHeight() - MARGIN * 2 - (CTA_HEIGHT + CTA_GAP)), stock, menu, minecraft);
        int x = Math.max(MARGIN, (left - ResearchItemPage.CARD_WIDTH) / 2);
        int maxHeight = graphics.guiHeight() - MARGIN * 2 - actions.size() * (CTA_HEIGHT + CTA_GAP);
        graphics.nextStratum();
        shown.extractCard(graphics, x, MARGIN, maxHeight, stock, null, mouseX, mouseY);
        shownBeside = shown;
        besideBounds = new ResearchItemPage.Rect(x, MARGIN, ResearchItemPage.CARD_WIDTH, shown.cardHeight(maxHeight, null));

        int y = MARGIN + shown.cardHeight(maxHeight, null) + CTA_GAP;
        for (var action : actions)
        {
            action.button().setPosition(x, y);
            action.button().extractRenderState(graphics, mouseX, mouseY, partialTick);
            y += CTA_HEIGHT + CTA_GAP;
        }
        shownActions.addAll(actions);

        // The screen has drawn its own tooltip already, so this one is drawn at once, over the card
        var hovered = shown.cardStackAt(mouseX, mouseY);
        if (shown.overCardPin(mouseX, mouseY))
        {
            ResearchScreen.wrappedTooltip(graphics, minecraft.font, Component.translatable(MODID + ".page.unpin"), mouseX, mouseY);
            graphics.extractDeferredElements(mouseX, mouseY, partialTick);
        }
        else if (hovered.isPresent())
        {
            graphics.setTooltipForNextFrame(minecraft.font, hovered.get(), mouseX, mouseY);
            graphics.extractDeferredElements(mouseX, mouseY, partialTick);
        }
    }

    /**
     * What the card offers beside this menu: to take from the container what a craft lacks, all of it when the container makes it up and otherwise what it
     * holds, and on a crafting table to lay out a craft the player carries all of.
     */
    private static List<Action> actions(ResearchItemPage shown, List<ResearchItemPage.Need> needs, ResearchItemPage.Stock stock, @Nullable AbstractContainerMenu menu,
                                        Minecraft minecraft)
    {
        var actions = new ArrayList<Action>();
        if (menu == null)
            return actions;
        if (menu instanceof CraftingMenu crafting)
        {
            // The table lays a craft out from what is already on its grid as well as from the inventory
            var onGrid = new HashMap<Identifier, Integer>();
            for (var slot : crafting.getInputGridSlots())
            {
                if (slot.hasItem())
                    onGrid.merge(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()), slot.getItem().getCount(), Integer::sum);
            }
            var withGrid = withinOf(carried(minecraft), onGrid);
            if (needs.stream().anyMatch(need -> need.crafting() && need.reachable(withGrid)))
            {
                var item = shown.item();
                actions.add(new Action(button(false), () -> ClientPlayNetworking.send(new PinnedPayloads.Place(menu.containerId, item))));
            }
            return actions;
        }
        // A craft the container makes up comes first, then one it holds only part of
        needs.stream().filter(need -> !need.carried(stock) && need.reachable(stock)).findFirst()
                .or(() -> needs.stream().filter(need -> need.helped(stock)).findFirst()).ifPresent(need ->
        {
            var parts = need.wanted().entrySet().stream().map(entry -> new RecipeSheet.Part(entry.getKey(), entry.getValue())).toList();
            actions.add(new Action(button(true), () -> ClientPlayNetworking.send(new PinnedPayloads.Gather(menu.containerId, parts))));
        });
        return actions;
    }

    private static ResearchButton button(boolean gather)
    {
        if (gather && gatherButton == null)
        {
            gatherButton = new ResearchButton(0, 0, ResearchItemPage.CARD_WIDTH, CTA_HEIGHT, pressed -> { });
            gatherButton.setMessage(Component.translatable(MODID + ".page.gather"));
        }
        if (!gather && placeButton == null)
        {
            placeButton = new ResearchButton(0, 0, ResearchItemPage.CARD_WIDTH, CTA_HEIGHT, pressed -> { });
            placeButton.setMessage(Component.translatable(MODID + ".page.place"));
        }
        return gather ? gatherButton : placeButton;
    }

    /** Presses the plate under the cursor, if any, and says whether one took the click. */
    private static boolean pressAction(double mouseX, double mouseY, int button)
    {
        if (button != InputConstants.MOUSE_BUTTON_LEFT)
            return besideBounds != null && besideBounds.contains(mouseX, mouseY);
        if (guideBeside && habitsCard.overPin(mouseX, mouseY))
        {
            unpin();
            guideBeside = false;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
            return true;
        }
        if (patternBeside && patternCard.overPin(mouseX, mouseY))
        {
            unpin();
            patternBeside = false;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
            return true;
        }
        if (litanyBeside && litanyCard.overPin(mouseX, mouseY))
        {
            unpin();
            litanyBeside = false;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
            return true;
        }
        if (shownBeside != null && shownBeside.overCardPin(mouseX, mouseY))
        {
            var minecraft = Minecraft.getInstance();
            var item = pinned();
            if (item != null)
                toggle(item);
            shownBeside = null;
            shownActions.clear();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8F));
            return true;
        }
        for (var action : shownActions)
        {
            if (action.button().isMouseOver(mouseX, mouseY))
            {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                action.act().run();
                return true;
            }
        }
        // The card itself takes the click, or the screen would count it as outside its panel and throw what the cursor carries
        return besideBounds != null && besideBounds.contains(mouseX, mouseY);
    }

    /** The middle of the first item on the card as last drawn, for tests that hover it. */
    public static int @Nullable [] cardSlotPosition()
    {
        return card == null ? null : card.firstSlotCenter().orElse(null);
    }

    /** The middle of the pin's mark on the card beside the open screen, for tests that unpin it there. */
    public static int @Nullable [] cardPinPosition()
    {
        if (guideBeside)
            return habitsCard.pinPosition();
        if (litanyBeside)
            return litanyCard.pinPosition();
        if (patternBeside)
            return patternCard.pinPosition();
        return shownBeside == null ? null : shownBeside.cardPinPosition();
    }

    /** The middle of the bundle for this habit and crystal on the guide's card beside the open screen, for tests that hover it. */
    public static int @Nullable [] guideCellPosition(net.voxelindustry.voidheart.common.content.crystal.CrystalHabit habit,
                                                     net.voxelindustry.voidheart.common.content.crystal.CrystalKind kind)
    {
        return guideBeside ? habitsCard.cellPosition(habit, kind) : null;
    }

    /** Where the plates under the card beside the open screen stand, for tests: the middle of each, top first. */
    public static List<int[]> actionPositions()
    {
        return shownActions.stream().map(action -> new int[] { action.button().getX() + action.button().getWidth() / 2, action.button().getY() + CTA_HEIGHT / 2 }).toList();
    }

    /**
     * What the player carries of each item, and with what the menu's container holds when one is open.
     */
    private static ResearchItemPage.Stock stock(Minecraft minecraft, @Nullable AbstractContainerMenu menu)
    {
        var within = new HashMap<Identifier, Integer>();
        if (menu != null && minecraft.player != null)
        {
            // Only what the server would hand over: a slot the player may not take from offers nothing
            for (var slot : menu.slots)
            {
                if (slot.hasItem() && PinnedPayloads.fromContainer(menu, slot, minecraft.player.getInventory()) && slot.mayPickup(minecraft.player))
                    within.merge(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()), slot.getItem().getCount(), Integer::sum);
            }
        }
        return withinOf(carried(minecraft), within);
    }

    /** What the player carries, and with what else stands within reach. */
    private static ResearchItemPage.Stock withinOf(Carried carried, Map<Identifier, Integer> within)
    {
        return new ResearchItemPage.Stock()
        {
            @Override
            public int carried(Identifier item)
            {
                return carried.applyAsInt(item);
            }

            @Override
            public int reachable(Identifier item)
            {
                return carried.applyAsInt(item) + within.getOrDefault(item, 0);
            }
        };
    }

    private static Carried carried(Minecraft minecraft)
    {
        var counts = new HashMap<Identifier, Integer>();
        if (minecraft.player != null)
        {
            var inventory = minecraft.player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            {
                var stack = inventory.getItem(slot);
                if (!stack.isEmpty())
                    counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), Integer::sum);
            }
        }
        return new Carried(counts);
    }

    private record Carried(Map<Identifier, Integer> counts)
    {
        int applyAsInt(Identifier item)
        {
            return counts.getOrDefault(item, 0);
        }
    }
}
