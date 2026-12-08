package net.voxelindustry.voidheart.common.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Whether mobs may plan a walk through a block of VoidHeart's that doesn't decide for itself.
 * Vanilla only bars full cubes, so a post or a machine that fills part of its block reads as open ground, and mobs push against it forever.
 * Like vanilla's anvils, lanterns and slabs, anything solid that rises past what a mob can step onto bars the way.
 */
public final class PathBlocking
{
    /** The tallest collision a mob still walks onto, as a four-layer snow block does. */
    public static final double STEP_OVER = 0.375;

    private PathBlocking()
    {
    }

    public static boolean blocksWalking(VoxelShape collision)
    {
        return !collision.isEmpty() && collision.max(Direction.Axis.Y) > STEP_OVER;
    }
}
