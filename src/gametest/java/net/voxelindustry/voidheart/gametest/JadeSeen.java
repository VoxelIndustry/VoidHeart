package net.voxelindustry.voidheart.gametest;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * The block Jade last drew a Glebe line for, and the forge it last drew from the server's data, filled by test mixins, so a test can wait for the tooltip
 * rather than a fixed number of ticks.
 */
public final class JadeSeen
{
    public static volatile @Nullable BlockPos shown;
    /** The server data a glebe cell's, trunk's or Trellis's tooltip was last drawn with. */
    public static volatile net.minecraft.nbt.@Nullable CompoundTag cellData;
    /** The Shatter Forge Jade last drew a tooltip for from the server's data, and the fault lines that tooltip told. */
    public static volatile @Nullable BlockPos forge;
    public static volatile java.util.List<String> forgeErrors = java.util.List.of();
    /** What the brewing athanor Jade last drew a tooltip for makes, or null once it last drew one at rest. */
    public static volatile net.minecraft.world.item.@Nullable ItemStack brew;
    /** The provider of the held items Jade last drew. */
    public static volatile net.minecraft.resources.@Nullable Identifier heldItems;
    /** What Jade last said of something of an overgrowth. */
    public static volatile java.util.List<String> overgrowth = java.util.List.of();

    private JadeSeen()
    {
    }
}
