package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets the read key see which slot the cursor is over, and a pinned page and a curse where the inventory starts.
 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenHoveredSlotAccessor
{
    @Accessor("hoveredSlot")
    @Nullable Slot voidheart$hoveredSlot();

    @Accessor("leftPos")
    int voidheart$leftPos();

    @Accessor("topPos")
    int voidheart$topPos();
}
