package net.voxelindustry.voidheart.gametest;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * The block Jade last drew a Glebe line for, filled by a test mixin, so a test can wait for the tooltip rather than a fixed number of ticks.
 */
public final class JadeSeen
{
    public static volatile @Nullable BlockPos shown;
    /** The server data a glebe cell's tooltip was last drawn with. */
    public static volatile net.minecraft.nbt.@Nullable CompoundTag cellData;

    private JadeSeen()
    {
    }
}
