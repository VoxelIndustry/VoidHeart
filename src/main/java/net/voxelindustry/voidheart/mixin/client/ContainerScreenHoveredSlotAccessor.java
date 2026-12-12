package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Lets the read key see which slot the cursor is over, a pinned page and a curse where the inventory starts, and a Ravenous tool's appetite how wide it is.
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

    @Accessor("imageWidth")
    int voidheart$imageWidth();
}
