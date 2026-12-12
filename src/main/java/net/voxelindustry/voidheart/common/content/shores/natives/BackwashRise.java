package net.voxelindustry.voidheart.common.content.shores.natives;

import net.voxelindustry.voidheart.common.world.shores.ShoresTide;

import java.util.random.RandomGenerator;

/**
 * When and where a Backwash rises: only with the tide in, near someone who stands within a few blocks of its edge, in or out of it, out of the tide a few
 * blocks seaward of them, so it reaches for them from the open water. Pure, so it can be tested without a world.
 */
public final class BackwashRise
{
    /** How much of the tide zone the tide must cover. */
    public static final float  TIDE_IN  = 0.9F;
    /** How far inland of the tide's edge someone may stand and still be reached for. */
    public static final double SHORE    = 4;
    /** How far seaward of them it rises, at least and at most, and how far aside: mostly within its reach, so stepping back as it rises is what saves them. */
    public static final double LEAST    = 2, MOST = 3.5;
    public static final double ASIDE    = 1.5;
    /** How far inside the tide's edge, and inside the open sea's, it keeps. */
    public static final double INSIDE   = 1.5;

    private BackwashRise()
    {
    }

    /** Whether someone this far inland may be reached for with the tide at a time. */
    public static boolean reaches(double time, double inland)
    {
        float line = ShoresTide.line(time);
        return ShoresTide.reach(time) >= TIDE_IN && inland < line + SHORE && inland > -ShoresTide.SHORE_SLACK;
    }

    /**
     * Where one rises for someone at a place, as an x and how far inland, or null if the tide has no room seaward of them. Seaward is toward a smaller
     * inland.
     */
    public static double[] spot(double time, double x, double inland, RandomGenerator random)
    {
        float line = ShoresTide.line(time);
        double from = Math.min(inland, line) - LEAST;
        double at = from - random.nextDouble() * (MOST - LEAST);
        double highest = line - INSIDE, lowest = -ShoresTide.SHORE_SLACK + INSIDE;
        if (at > highest)
            at = highest;
        if (at < lowest)
            return null;
        return new double[] { x + (random.nextDouble() * 2 - 1) * ASIDE, at };
    }
}
