package net.voxelindustry.voidheart.common.invasion.keep;

import java.util.List;
import java.util.SplittableRandom;

/**
 * When and where a keep plants its outposts: from its hangar on, one each {@link KeepBalance#OUTPOST_EVERY} minutes of its clock while fewer than
 * {@link KeepBalance#OUTPOST_MOST} stand, each a ring's walk out and well round from the others, its gate turned to face the keep. Pure, so it is unit
 * tested.
 */
public final class OutpostSites
{
    /** How many ways round a keep are tried for a new outpost. */
    static final int WAYS = 24;

    private OutpostSites()
    {
    }

    /** Whether a keep plants an outpost now. */
    public static boolean due(KeepStage stage, double progress, double next, int standing)
    {
        return stage.compareTo(KeepStage.HANGAR) >= 0 && standing < KeepBalance.OUTPOST_MOST && progress >= next;
    }

    /**
     * Where a keep plants its next outpost, from its tear: the first way round from a seeded start at least {@link KeepBalance#OUTPOST_APART} degrees from
     * every other standing, or failing any, the way furthest from them all.
     *
     * @param progress the keep's clock, so each planting tries from its own start
     * @param standing the offsets of the outposts it holds, {dx, dz}
     * @return the offset {dx, dz}
     */
    public static int[] site(long seed, double progress, List<int[]> standing)
    {
        var random = new SplittableRandom(seed ^ Double.doubleToLongBits(progress) * 0x9E3779B97F4A7C15L);
        double start = random.nextDouble() * Math.PI * 2;
        double apart = Math.toRadians(KeepBalance.OUTPOST_APART);
        double best = start;
        double bestGap = -1;
        for (int way = 0; way < WAYS; way++)
        {
            double angle = start + way * Math.PI * 2 / WAYS;
            double gap = Math.PI;
            for (int[] other : standing)
                gap = Math.min(gap, Math.abs(difference(angle, Math.atan2(other[1], other[0]))));
            if (gap >= apart)
            {
                best = angle;
                break;
            }
            if (gap > bestGap)
            {
                bestGap = gap;
                best = angle;
            }
        }
        int distance = KeepBalance.OUTPOST_NEAR + random.nextInt(KeepBalance.OUTPOST_FAR - KeepBalance.OUTPOST_NEAR + 1);
        return new int[] { (int) Math.round(Math.cos(best) * distance), (int) Math.round(Math.sin(best) * distance) };
    }

    /** How many quarters an outpost at an offset from its keep is turned, so its gate faces the keep: south, west, north or east. */
    public static int facing(int dx, int dz)
    {
        if (Math.abs(dx) >= Math.abs(dz))
            return dx > 0 ? 1 : 3;
        return dz > 0 ? 2 : 0;
    }

    /** The angle from one to another, from -pi to pi. */
    private static double difference(double from, double to)
    {
        return Math.IEEEremainder(to - from, Math.PI * 2);
    }
}
