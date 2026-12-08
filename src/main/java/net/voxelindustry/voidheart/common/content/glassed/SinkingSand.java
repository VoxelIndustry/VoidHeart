package net.voxelindustry.voidheart.common.content.glassed;

/**
 * How deep something has sunk into a patch of sinking sand. The sand holds whatever stands in it on a floor that lowers a little every tick,
 * and a jump only lifts that floor by half a block, so getting out from deep in takes a few tries.
 */
public final class SinkingSand
{
    /** A block every three seconds. */
    public static final double SINK_PER_TICK = 1 / 60.0;
    public static final double JUMP_LIFT = 0.5;
    /** Upward speed a jump keeps in the sand after its first tick, which leaves a hop of about half a block. */
    public static final double JUMP_VELOCITY = 0.1;
    /** What is left of sideways speed each tick: about a third of a walk. */
    public static final double DRAG = 0.33;
    /** A tick without touching the sand lets go of it. */
    public static final int LET_GO_TICKS = 3;

    private SinkingSand()
    {
    }

    /**
     * @param patchDepth how many blocks of sinking sand lie under the surface, which is as far as anything can sink
     */
    public static double sink(double depth, double patchDepth)
    {
        return Math.min(patchDepth, depth + SINK_PER_TICK);
    }

    public static double jump(double depth)
    {
        return Math.max(0, depth - JUMP_LIFT);
    }

    /**
     * Where the floor stands within one block of the sand, from 0 to 1: the top of the sand lowered by the depth, never above the feet of what stands
     * on it, so a floor that rises after a jump only catches it on the way down.
     *
     * @param surface the top of the patch
     * @param blockY  the block's own height
     * @param feet    where the entity's feet are
     */
    public static double floorInBlock(double surface, double depth, int blockY, double feet)
    {
        double floor = Math.min(surface - depth, feet);
        return Math.clamp(floor - blockY, 0, 1);
    }

    public static boolean isHeld(long lastTouched, long gameTime)
    {
        return gameTime - lastTouched <= LET_GO_TICKS;
    }
}
