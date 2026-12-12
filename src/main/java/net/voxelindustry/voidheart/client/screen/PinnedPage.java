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
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One research page pinned to the screen while the player builds: a card of how its item is made, in the corner of the world and beside any
 * inventory with room for it. The page pins and unpins it, as does the pin's mark on the card beside any screen, and the read key held over nothing opens it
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

    public static @Nullable Identifier pinned()
    {
        var saved = VoidHeartConfig.HANDLER.instance().researchPinnedPage;
        return saved.isEmpty() ? null : Identifier.tryParse(saved);
    }

    public static boolean isPinned(Identifier item)
    {
        return item.equals(pinned());
    }

    /** Pins the page, or unpins it if it was the one pinned. */
    public static void toggle(Identifier item)
    {
        VoidHeartConfig.HANDLER.instance().researchPinnedPage = isPinned(item) ? "" : item.toString();
        VoidHeartConfig.HANDLER.save();
        forget();
    }

    /** The pinned page, if the research still has something to say of it. */
    static @Nullable Identifier readable()
    {
        var item = pinned();
        return item != null && ResearchScreen.destinationOf(item).leadsAnywhere() ? item : null;
    }

    private static void forget()
    {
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

    /** Whether a card is drawn now, for tests: in the world or beside the open screen. */
    public static boolean showing()
    {
        return card(Minecraft.getInstance()) != null;
    }

    private static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() != null || minecraft.getDebugOverlay().showDebugScreen())
            return;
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
        var minecraft = Minecraft.getInstance();
        int left = ((ContainerScreenHoveredSlotAccessor) container).voidheart$leftPos();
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
            return false;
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
        return false;
    }

    /** The middle of the first item on the card as last drawn, for tests that hover it. */
    public static int @Nullable [] cardSlotPosition()
    {
        return card == null ? null : card.firstSlotCenter().orElse(null);
    }

    /** The middle of the pin's mark on the card beside the open screen, for tests that unpin it there. */
    public static int @Nullable [] cardPinPosition()
    {
        return shownBeside == null ? null : shownBeside.cardPinPosition();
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
