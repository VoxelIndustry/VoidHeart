package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One research page pinned to the screen while the player builds: a card of how its item is made, in the corner of the world and beside any
 * inventory with room for it. The page pins and unpins it, and the read key held over nothing opens it again.
 */
public final class PinnedPage
{
    private static final int MARGIN = 4;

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
                ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, partialTick) -> extractBeside(container, graphics));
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
        shown.extractCard(graphics, MARGIN, MARGIN, graphics.guiHeight() / 2, carried(minecraft)::applyAsInt, footer);
    }

    /** Left of the inventory, when the screen leaves it the room. */
    private static void extractBeside(AbstractContainerScreen<?> container, GuiGraphicsExtractor graphics)
    {
        var minecraft = Minecraft.getInstance();
        int left = ((ContainerScreenHoveredSlotAccessor) container).voidheart$leftPos();
        if (left < ResearchItemPage.CARD_WIDTH + MARGIN * 2)
            return;
        var shown = card(minecraft);
        if (shown == null)
            return;
        graphics.nextStratum();
        shown.extractCard(graphics, Math.max(MARGIN, (left - ResearchItemPage.CARD_WIDTH) / 2), MARGIN, graphics.guiHeight() - MARGIN * 2, carried(minecraft)::applyAsInt, null);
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
