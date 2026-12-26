package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.compat.rei.ReiFocus;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;


import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;

/**
 * The read key: held over an item, in any screen or on the block in the crosshair, it opens the research screen on that item's page.
 * A ring fills while it is held, and only starts over something the research says something about, so a miss stays silent.
 */
public final class ReadKey
{
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MODID, "voidheart"));
    public static final KeyMapping           READ     = new KeyMapping("key." + MODID + ".read", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, CATEGORY);

    static final int HOLD_TICKS = 10;

    private static final int RING_SEGMENTS = 20;
    private static final int RING_RADIUS   = 10;
    // An item's tooltip starts a dozen units right of the cursor, so the ring in a screen stays inside that
    private static final int SCREEN_RING_RADIUS = 7;
    private static final int RING_DOT      = 2;
    private static final int RING_UNLIT    = 0x90101818;

    private static int                  held;
    private static boolean              spent;
    // A screen takes the mouse's buttons too, so a key bound to one is followed through the screen's own clicks
    private static boolean              buttonHeld;
    private static @Nullable Target     target;

    /** What the key is held over: an item, a research a toast just announced, or the pinned litany or guide. */
    private record Target(Identifier id, Kind kind)
    {
    }

    private enum Kind
    {
        ITEM,
        RESEARCH,
        LITANY,
        GUIDE
    }

    private ReadKey()
    {
    }

    public static void register()
    {
        KeyMappingHelper.registerKeyMapping(READ);
        ClientTickEvents.END_CLIENT_TICK.register(ReadKey::tick);
        TooltipHints.register();
        PinnedPage.register();
        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) ->
        {
            ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, partialTick) -> extractRing(graphics, mouseX, mouseY, SCREEN_RING_RADIUS, partialTick));
            ScreenMouseEvents.beforeMouseClick(screen).register((shown, event) ->
            {
                if (boundTo(event.button()))
                    buttonHeld = true;
            });
            ScreenMouseEvents.beforeMouseRelease(screen).register((shown, event) ->
            {
                if (boundTo(event.button()))
                    buttonHeld = false;
            });
            ScreenEvents.remove(screen).register(shown -> buttonHeld = false);
        });
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(MODID, "read_ring"), ReadKey::extractHud);
    }

    /**
     * How far the ring has filled, from 0 until the key starts over something readable to 1 as it opens.
     */
    public static float progress(float partialTick)
    {
        if (target == null || spent)
            return 0;
        return Math.min(1, (held + partialTick) / HOLD_TICKS);
    }

    private static void tick(Minecraft minecraft)
    {
        if (!keyDown(minecraft) || minecraft.player == null || minecraft.level == null)
        {
            reset();
            spent = false;
            return;
        }
        if (spent)
            return;

        var aimed = aimed(minecraft);
        if (aimed == null)
        {
            reset();
            return;
        }
        if (!aimed.equals(target))
        {
            target = aimed;
            held = 0;
        }
        held++;
        if (held >= HOLD_TICKS)
        {
            spent = true;
            var reading = target;
            reset();
            boolean opened = switch (reading.kind())
            {
                case ITEM -> ResearchScreen.read(reading.id());
                case RESEARCH -> ResearchScreen.readResearch(reading.id());
                case LITANY -> ResearchScreen.readLitany(reading.id());
                case GUIDE -> ResearchScreen.readGuide(reading.id());
            };
            if (opened)
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        }
    }

    private static void reset()
    {
        held = 0;
        target = null;
    }

    /**
     * A screen takes the keyboard's events, so the binding's own state only follows the key outside them.
     */
    private static boolean keyDown(Minecraft minecraft)
    {
        if (minecraft.gui.screen() == null)
            return READ.isDown();
        var key = KeyMappingHelper.getBoundKeyOf(READ);
        if (key.getType() == InputConstants.Type.MOUSE)
            return buttonHeld;
        return key.getType() == InputConstants.Type.KEYBOARD && key.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(key.getValue());
    }

    private static boolean boundTo(int button)
    {
        var key = KeyMappingHelper.getBoundKeyOf(READ);
        return key.getType() == InputConstants.Type.MOUSE && key.getValue() == button;
    }

    /**
     * The item the key is held over, if the research leads anywhere from it.
     */
    private static @Nullable Target aimed(Minecraft minecraft)
    {
        var screen = minecraft.gui.screen();
        if (screen == null)
        {
            // A research just finished, its toast naming the key, is what the player was told the key reads
            var announced = ResearchToast.showingResearch();
            if (announced != null)
                return new Target(announced, Kind.RESEARCH);
            var fromBlock = readable(blockInSight(minecraft));
            var item = fromBlock != null ? fromBlock : readable(minecraft.player.getItemInHand(InteractionHand.MAIN_HAND));
            // Over nothing it reads, the key opens the page pinned to the screen
            if (item == null)
                return pinned();
            return new Target(item, Kind.ITEM);
        }
        // The creative search and the recipe book's take the keyboard without being the screen's focused widget
        if (screen instanceof ResearchScreen || screen.getFocused() instanceof EditBox || screen.isInputCaptured() || ReiFocus.typing())
            return null;
        var item = readable(hoveredIn(minecraft, screen));
        // Over nothing it reads, the page pinned beside the inventory
        if (item != null)
            return new Target(item, Kind.ITEM);
        // Over nothing it reads, the litany or pattern pinned beside the inventory or the Graving Table, their cards as wide
        if (PinnedPage.pinnedLitany() != null || PinnedPage.pinnedPattern() != null)
            return litanyBeside(screen) ? pinned() : null;
        return pinnedBeside(screen) ? pinned() : null;
    }

    /** The page pinned to the screen, an item's, a litany's or a guide's, if the research still has something to say of it. */
    private static @Nullable Target pinned()
    {
        var guide = PinnedPage.readableGuide();
        if (guide != null)
            return new Target(guide, Kind.GUIDE);
        // A pattern has no page of its own, so its research is read, whose scene shows it at work
        var pattern = PinnedPage.pattern(Minecraft.getInstance());
        if (pattern != null)
            return new Target(pattern.teacher(), Kind.RESEARCH);
        var litany = PinnedPage.readableLitany();
        if (litany != null)
            return new Target(litany, Kind.LITANY);
        var item = PinnedPage.readable();
        return item == null ? null : new Target(item, Kind.ITEM);
    }

    /** Whether the pinned litany's card is drawn with this screen: beside the Graving Table, or left of a container's panel with room for it. */
    private static boolean litanyBeside(Screen screen)
    {
        if (screen instanceof GravingScreen)
            return true;
        return screen instanceof AbstractContainerScreen<?> container && !(screen instanceof HoardScreen hoard && hoard.getMenu().isWorks())
               && ((ContainerScreenHoveredSlotAccessor) container).voidheart$leftPos() >= LitanyCard.WIDTH + 8;
    }

    /** Whether the pinned card is drawn beside this screen, as PinnedPage draws it: left of a container's panel with room for it. */
    private static boolean pinnedBeside(Screen screen)
    {
        return screen instanceof AbstractContainerScreen<?> container && !(screen instanceof GravingScreen) && !(screen instanceof HoardScreen hoard && hoard.getMenu().isWorks())
               && ((ContainerScreenHoveredSlotAccessor) container).voidheart$leftPos() >= ResearchItemPage.CARD_WIDTH + 8;
    }

    private static ItemStack hoveredIn(Minecraft minecraft, Screen screen)
    {
        if (screen instanceof AbstractContainerScreen<?> container)
        {
            var slot = ((ContainerScreenHoveredSlotAccessor) container).voidheart$hoveredSlot();
            if (slot != null && slot.hasItem())
                return slot.getItem();
        }
        if (screen instanceof HoveredItem hovered && !hovered.hoveredItem().isEmpty())
            return hovered.hoveredItem();
        var window = minecraft.getWindow();
        return ReiFocus.focused(screen, (int) minecraft.mouseHandler.getScaledXPos(window), (int) minecraft.mouseHandler.getScaledYPos(window));
    }

    private static ItemStack blockInSight(Minecraft minecraft)
    {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return ItemStack.EMPTY;
        return minecraft.level.getBlockState(hit.getBlockPos()).getCloneItemStack(minecraft.level, hit.getBlockPos(), false);
    }

    /** The item's id if the key would read it, with its research leading somewhere. */
    static @Nullable Identifier readable(ItemStack stack)
    {
        if (stack.isEmpty())
            return null;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return ResearchScreen.destinationOf(id).leadsAnywhere() ? id : null;
    }

    // Drawing

    private static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        if (Minecraft.getInstance().gui.screen() == null)
            extractRing(graphics, graphics.guiWidth() / 2, graphics.guiHeight() / 2, RING_RADIUS, delta.getGameTimeDeltaPartialTick(false));
    }

    /**
     * Dots around the point, lit clockwise from the top as the key is held.
     */
    private static void extractRing(GuiGraphicsExtractor graphics, int x, int y, int radius, float partialTick)
    {
        float progress = progress(partialTick);
        if (progress <= 0)
            return;
        graphics.nextStratum();
        int lit = Mth.floor(progress * RING_SEGMENTS);
        for (int segment = 0; segment < RING_SEGMENTS; segment++)
        {
            double angle = Math.PI * 2 * segment / RING_SEGMENTS;
            int dotX = x + (int) Math.round(Math.sin(angle) * radius) - RING_DOT / 2;
            int dotY = y - (int) Math.round(Math.cos(angle) * radius) - RING_DOT / 2;
            graphics.fill(dotX, dotY, dotX + RING_DOT, dotY + RING_DOT, segment < lit ? FRONTIER_COLOR : RING_UNLIT);
        }
    }
}
