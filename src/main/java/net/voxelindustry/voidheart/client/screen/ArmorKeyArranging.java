package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.voxelindustry.voidheart.client.armor.ArmorKeyPlates;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.content.armor.ArmorKeys.Capability;
import net.voxelindustry.voidheart.common.content.armor.ArmorPayloads;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;

/**
 * Lets a Void Armor wearer set its keys in the order they like from any screen showing their hotbar row: the frame's capabilities show on the keys after
 * the racks', and a rack or a capability dragged onto another of its kind trades places with it. The racks trade what they hold, the capabilities their
 * keys, kept on the frame. Nothing else moves in or out of that row, as while the frame is worn.
 */
public final class ArmorKeyArranging
{
    private static final int SLOT        = 18;
    private static final int TARGET_RIM  = 0xFF7CE8D6;
    private static final int DRAG_SLACK  = 2;
    private static final int LIFTED_VEIL = 0xA00B0810;

    /** The hotbar slot the press still held began on, or -1. */
    private static int    pressed = -1;
    private static double pressX;
    private static double pressY;

    private ArmorKeyArranging()
    {
    }

    public static void register()
    {
        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) ->
        {
            // The base's own screen has its key row; the frame is never worn while docked anyway
            if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof VoidArmorScreen)
                return;
            pressed = -1;
            ScreenEvents.afterBackground(screen).register((shown, graphics, mouseX, mouseY, partialTick) -> extractKeys(container, graphics, mouseX, mouseY));
            ScreenEvents.afterExtract(screen).register((shown, graphics, mouseX, mouseY, partialTick) -> extractLifted(container, graphics, mouseX, mouseY));
            ScreenMouseEvents.allowMouseClick(screen).register((shown, event) -> !press(container, event.x(), event.y(), event.button()));
            ScreenMouseEvents.allowMouseRelease(screen).register((shown, event) -> !release(container, event.x(), event.y()));
        });
    }

    private static boolean wearing()
    {
        var player = Minecraft.getInstance().player;
        return player != null && ArmorWear.wearing(player);
    }

    private static List<Capability> capabilities()
    {
        var worn = ArmorWear.worn(Minecraft.getInstance().player);
        return worn == null ? List.of() : ArmorHotbar.capabilities(worn.frame());
    }

    private static int left(AbstractContainerScreen<?> screen)
    {
        return ((ContainerScreenHoveredSlotAccessor) screen).voidheart$leftPos();
    }

    private static int top(AbstractContainerScreen<?> screen)
    {
        return ((ContainerScreenHoveredSlotAccessor) screen).voidheart$topPos();
    }

    /**
     * The slot showing one of the wearer's own hotbar slots, or null when the screen shows none.
     */
    private static @Nullable Slot hotbarSlot(AbstractContainerScreen<?> screen, int index)
    {
        var player = Minecraft.getInstance().player;
        for (var slot : screen.getMenu().slots)
            if (slot.container instanceof Inventory inventory && inventory.player == player && slot.getContainerSlot() == index && slot.isActive())
                return slot;
        return null;
    }

    /**
     * The hotbar slot under the cursor, or -1.
     */
    private static int hotbarAt(AbstractContainerScreen<?> screen, double mouseX, double mouseY)
    {
        for (int index = 0; index < Inventory.getSelectionSize(); index++)
        {
            var slot = hotbarSlot(screen, index);
            if (slot == null)
                continue;
            int x = left(screen) + slot.x - 1;
            int y = top(screen) + slot.y - 1;
            if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT)
                return index;
        }
        return -1;
    }

    /**
     * Whether a hotbar slot holds something the wearer can move: any rack, or a key with a capability on it.
     */
    private static boolean movable(int index)
    {
        return index >= 0 && (index < ArmorHotbar.RACKS || index - ArmorHotbar.RACKS < capabilities().size());
    }

    private static boolean press(AbstractContainerScreen<?> screen, double mouseX, double mouseY, int button)
    {
        pressed = -1;
        if (!wearing())
            return false;
        int index = hotbarAt(screen, mouseX, mouseY);
        if (index < 0)
            return false;
        // The row is the frame's: nothing else is taken from it or put in it, so every press on it is taken here
        if (button == InputConstants.MOUSE_BUTTON_LEFT && movable(index) && screen.getMenu().getCarried().isEmpty())
        {
            pressed = index;
            pressX = mouseX;
            pressY = mouseY;
        }
        return true;
    }

    private static boolean release(AbstractContainerScreen<?> screen, double mouseX, double mouseY)
    {
        int from = pressed;
        pressed = -1;
        if (from < 0)
            return false;
        int to = hotbarAt(screen, mouseX, mouseY);
        if (to >= 0 && to != from && movable(to) && (from < ArmorHotbar.RACKS) == (to < ArmorHotbar.RACKS))
        {
            boolean racks = from < ArmorHotbar.RACKS;
            int offset = racks ? 0 : ArmorHotbar.RACKS;
            ClientPlayNetworking.send(new ArmorPayloads.Arrange(racks, from - offset, to - offset));
        }
        return true;
    }

    private static boolean dragging(double mouseX, double mouseY)
    {
        return pressed >= 0 && Math.abs(mouseX - pressX) + Math.abs(mouseY - pressY) > DRAG_SLACK;
    }

    private static void extractKeys(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (!wearing())
        {
            pressed = -1;
            return;
        }
        var capabilities = capabilities();
        for (int i = 0; i < capabilities.size(); i++)
        {
            var slot = hotbarSlot(screen, ArmorHotbar.RACKS + i);
            if (slot != null)
                ArmorKeyPlates.extract(graphics, capabilities.get(i), left(screen) + slot.x, top(screen) + slot.y);
        }

        int hovered = hotbarAt(screen, mouseX, mouseY);
        if (pressed < 0 && hovered >= ArmorHotbar.RACKS && movable(hovered))
        {
            var font = Minecraft.getInstance().font;
            var capability = capabilities.get(hovered - ArmorHotbar.RACKS);
            ResearchScreen.wrappedTooltip(graphics, font, List.of(ArmorKeyPlates.icon(capability).getHoverName(),
                    Component.translatable(MODID + ".void_armor.key_drag").withColor(MUTED_COLOR)), mouseX, mouseY);
        }
    }

    /**
     * What the press holds follows the cursor over everything, its key veiled where it was, and the key it would trade places with is rimmed.
     */
    private static void extractLifted(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (!wearing() || !dragging(mouseX, mouseY) || !movable(pressed))
            return;
        var from = hotbarSlot(screen, pressed);
        if (from == null)
            return;
        int fromX = left(screen) + from.x;
        int fromY = top(screen) + from.y;
        graphics.fill(fromX, fromY, fromX + 16, fromY + 16, LIFTED_VEIL);

        int to = hotbarAt(screen, mouseX, mouseY);
        var target = to >= 0 && to != pressed && movable(to) && (to < ArmorHotbar.RACKS) == (pressed < ArmorHotbar.RACKS) ? hotbarSlot(screen, to) : null;
        if (target != null)
            graphics.outline(left(screen) + target.x - 1, top(screen) + target.y - 1, SLOT, SLOT, TARGET_RIM);

        if (pressed < ArmorHotbar.RACKS)
            graphics.item(from.getItem(), mouseX - 8, mouseY - 8);
        else
            ArmorKeyPlates.extract(graphics, capabilities().get(pressed - ArmorHotbar.RACKS), mouseX - 8, mouseY - 8);
    }
}
