package net.voxelindustry.voidheart.common.world.overworld;

import java.util.function.IntBinaryOperator;

/**
 * Whether the land round a ruin's start is level and dry enough to stand it on, so it never sits in a notch cut into a slope or in a
 * pond. Pure. A coarse grid over every footprint a turned ruin could cover turns most sites down cheaply, then every column of a site
 * that passed, out to a little past its edge, is checked, so a narrow pond or a cliff between samples is found too.
 */
public final class RuinGround
{
    /** A ruin's template turns round its start, so its blocks may fall this far from it on either side. */
    public static final int REACH = 10;
    /** How far past the footprint the land must stay level, so no wall rises right beside the ruin. */
    public static final int RIM = 2;
    public static final int STEP = 4;

    private RuinGround()
    {
    }

    /**
     * @param surface   the top of the land at a column, water included
     * @param floor     the top of the solid ground at a column, under any water
     * @param maxRelief how far the highest column may stand above the lowest
     */
    public static boolean accepts(int startX, int startZ, IntBinaryOperator surface, IntBinaryOperator floor, int maxRelief)
    {
        return accepts(startX, startZ, REACH, surface, floor, maxRelief);
    }

    /** @param reach how far the ruin's blocks may fall from its start on either side */
    public static boolean accepts(int startX, int startZ, int reach, IntBinaryOperator surface, IntBinaryOperator floor, int maxRelief)
    {
        return passes(startX, startZ, reach, STEP, surface, floor, maxRelief)
               && passes(startX, startZ, reach + RIM, 1, surface, floor, maxRelief);
    }

    private static boolean passes(int startX, int startZ, int reach, int step, IntBinaryOperator surface, IntBinaryOperator floor, int maxRelief)
    {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int dx = -reach; dx <= reach; dx += step)
        {
            for (int dz = -reach; dz <= reach; dz += step)
            {
                int x = startX + dx;
                int z = startZ + dz;
                int height = surface.applyAsInt(x, z);
                if (floor.applyAsInt(x, z) < height)
                    return false;
                lowest = Math.min(lowest, height);
                highest = Math.max(highest, height);
                if (highest - lowest > maxRelief)
                    return false;
            }
        }
        return true;
    }

    /** The samples the coarse pass takes along each side, for tests and cost estimates. */
    static int samplesPerSide()
    {
        return (2 * REACH) / STEP + 1;
    }
}
