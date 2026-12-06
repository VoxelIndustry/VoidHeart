package net.voxelindustry.voidheart.common.world.overworld;

import java.util.function.IntBinaryOperator;

/**
 * Whether the land round a ruin's start is level and dry enough to stand it on, so it never sits in a notch cut into a slope or in a
 * pond. Pure, sampling heights on a coarse grid over every footprint a turned ruin could cover.
 */
public final class RuinGround
{
    /** A ruin's template turns round its start, so its blocks may fall this far from it on either side. */
    public static final int REACH = 10;
    public static final int STEP = 4;

    private RuinGround()
    {
    }

    /**
     * @param surface   the top of the land at a column, water included
     * @param floor     the top of the solid ground at a column, under any water
     * @param maxRelief how far the highest sample may stand above the lowest
     */
    public static boolean accepts(int startX, int startZ, IntBinaryOperator surface, IntBinaryOperator floor, int maxRelief)
    {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int dx = -REACH; dx <= REACH; dx += STEP)
        {
            for (int dz = -REACH; dz <= REACH; dz += STEP)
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

    /** The samples taken along each side, for tests and cost estimates. */
    static int samplesPerSide()
    {
        return (2 * REACH) / STEP + 1;
    }
}
