package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.util.Mth;

import java.util.random.RandomGenerator;

/**
 * The Ferryman's hall's own tide of nothing. From its first broken rune the tide ebbs and floods in from both side walls of its hall on a short clock,
 * started afresh at low water by each rune it loses; each rune brings it further in and round faster, until from {@link #FULL_AT} runes high water
 * covers the whole open floor and only the raised slabs and the dais stay dry. Its front wanders along the hall so it never comes in as a ruled line.
 * Backwashes rise out of it near whoever stands at its edge, a little nearer the wall than them.
 * <p>
 * Distances are how far in from the nearer side wall's inner face. Pure, so it can be tested without a world.
 */
public final class FerrymanTide
{
    /** How many broken runes bring the tide over the whole floor at high water. */
    public static final int    FULL_AT    = 8;
    /** How far in from the walls high water reaches at the first rune. */
    public static final double FIRST_REACH = 3;
    /** How far in it reaches at its fullest: past the middle of the widest hall, its wander included. */
    public static final double FULLEST    = 14;
    /** How far in it reaches at the last rune short of {@link #FULL_AT}, leaving a dry aisle down the middle. */
    public static final double SHORT_OF_FULL = 9;
    /** How long a round of the tide takes at the first rune, how much quicker each rune after, and the quickest it gets. */
    public static final int    FIRST_PERIOD = 600;
    public static final int    PERIOD_STEP  = 45;
    public static final int    QUICKEST     = 240;
    /** The shares of a round it lies out, comes in, stands high and goes out, in that order. */
    public static final float  LOW_SHARE  = 0.3F;
    public static final float  RISE_SHARE = 0.2F;
    public static final float  HIGH_SHARE = 0.3F;
    /** How deep it lies over the floor: under a raised slab's top. */
    public static final double DEPTH      = 0.5;
    /** How far its front wanders either side along the hall, in blocks. */
    public static final double WANDER     = 1.2;
    /** How much of high water the tide must reach for Backwashes to rise, how near its edge someone must stand, and how far nearer the wall they rise. */
    public static final float  BACKWASH_IN = 0.7F;
    public static final double SHORE      = 3;
    public static final double LEAST      = 1.5, MOST = 3;
    public static final double ASIDE      = 1.5;
    /** How far from the wall they keep. */
    public static final double INSIDE     = 0.8;

    private FerrymanTide()
    {
    }

    /** Whether the tide runs at all with that many runes broken. */
    public static boolean runs(int broken)
    {
        return broken >= 1;
    }

    /** How long a round of the tide takes with that many runes broken. */
    public static int period(int broken)
    {
        return Math.max(QUICKEST, FIRST_PERIOD - PERIOD_STEP * Math.max(0, broken - 1));
    }

    /** How far in from the walls high water reaches with that many runes broken. */
    public static double reach(int broken)
    {
        if (broken >= FULL_AT)
            return FULLEST;
        return Mth.lerp((Math.max(1, broken) - 1) / (double) (FULL_AT - 2), FIRST_REACH, SHORT_OF_FULL);
    }

    /**
     * How much of high water stands so far into the tide's clock, 0 out to 1 high: it lies out, comes in, stands high and goes out, round and round.
     */
    public static float level(long age, int broken)
    {
        float into = into(age, broken);
        if (into < LOW_SHARE)
            return 0;
        into -= LOW_SHARE;
        if (into < RISE_SHARE)
            return smooth(into / RISE_SHARE);
        into -= RISE_SHARE;
        if (into < HIGH_SHARE)
            return 1;
        into -= HIGH_SHARE;
        return 1 - smooth(into / (1 - LOW_SHARE - RISE_SHARE - HIGH_SHARE));
    }

    /** Whether the tide is coming in at that moment of its clock, as opposed to standing or going out. */
    public static boolean rising(long age, int broken)
    {
        float into = into(age, broken);
        return into >= LOW_SHARE && into < LOW_SHARE + RISE_SHARE;
    }

    /** Whether the tide is going out at that moment of its clock. */
    public static boolean falling(long age, int broken)
    {
        return into(age, broken) >= LOW_SHARE + RISE_SHARE + HIGH_SHARE;
    }

    /** How far through its round the tide is, 0 to 1, or -1 if it doesn't run. */
    private static float into(long age, int broken)
    {
        if (!runs(broken) || age < 0)
            return -1;
        int period = period(broken);
        return (float) Math.floorMod(age, (long) period) / period;
    }

    /**
     * How far into its new clock the tide starts when runes break from {@code was} to {@code now}, so its front stays where it stood: coming in still if it
     * was coming in or standing high, now toward the new rune's higher water, going out if it was going out, and at low water if it was out.
     */
    public static long restart(long age, int was, int now)
    {
        float level = level(age, was);
        if (!runs(now) || level <= 0)
            return 0;
        float stays = (float) Math.min(1, reach(was) * level / reach(now));
        int period = period(now);
        if (falling(age, was))
            return Math.round(period * (LOW_SHARE + RISE_SHARE + HIGH_SHARE + unsmooth(1 - stays) * (1 - LOW_SHARE - RISE_SHARE - HIGH_SHARE)));
        return Math.round(period * (LOW_SHARE + unsmooth(stays) * RISE_SHARE));
    }

    /** How far into its clock the middle of each part of its round lies: 0 out, 1 coming in, 2 high, 3 going out. */
    public static long midst(int part, int broken)
    {
        float[] starts = { 0, LOW_SHARE, LOW_SHARE + RISE_SHARE, LOW_SHARE + RISE_SHARE + HIGH_SHARE, 1 };
        int at = Mth.clamp(part, 0, 3);
        return (long) (period(broken) * (starts[at] + starts[at + 1]) / 2);
    }

    /**
     * How far in from a side wall the tide's front stands at a place along the hall, so far into its clock: high water's reach scaled by how high it
     * stands, wandering by a few waves of noise, and nothing while it is out.
     *
     * @param z    how far along the hall, in blocks
     * @param side -1 for the west wall, 1 for the east, so the two fronts wander apart
     */
    public static double front(long age, float partialTicks, int broken, double z, int side)
    {
        float level = level(age, broken);
        if (level <= 0)
            return 0;
        double time = age + partialTicks;
        double wander = Math.sin(z * 0.31 + time * 0.021 + side) * 0.55 + Math.sin(z * 0.12 - time * 0.033 + side * 2) * 0.45;
        return Math.max(0, reach(broken) * level + WANDER * wander * Math.min(1, level * 3));
    }

    /**
     * Whether the tide covers a place on the floor so far into its clock.
     *
     * @param west the hall's west inner face, its x
     * @param east the hall's east inner face, its x: one past its last column
     */
    public static boolean covers(long age, int broken, double x, double z, double west, double east)
    {
        double fromWest = x - west, fromEast = east - x;
        return fromWest < front(age, 0, broken, z, -1) || fromEast < front(age, 0, broken, z, 1);
    }

    /** Whether someone at a place stands near enough the tide's edge, in or out of it, for a Backwash to rise for them. */
    public static boolean reaches(long age, int broken, double x, double z, double west, double east)
    {
        if (level(age, broken) < BACKWASH_IN)
            return false;
        double fromWest = x - west, fromEast = east - x;
        int side = fromWest <= fromEast ? -1 : 1;
        double in = Math.min(fromWest, fromEast);
        double front = front(age, 0, broken, z, side);
        // With the whole floor under it, anyone on it is at its edge
        return in < front + SHORE && (front - in < SHORE || front >= (east - west) / 2);
    }

    /**
     * Where one rises for someone at a place, as x and z, or null if there is no room between them and the wall: a little nearer the wall than them,
     * inside the tide.
     */
    public static double[] spot(long age, int broken, double x, double z, double west, double east, RandomGenerator random)
    {
        double fromWest = x - west, fromEast = east - x;
        int side = fromWest <= fromEast ? -1 : 1;
        double in = Math.min(fromWest, fromEast);
        double front = front(age, 0, broken, z, side);
        double at = Math.min(in, front) - LEAST - random.nextDouble() * (MOST - LEAST);
        if (at < INSIDE)
            return null;
        double spotZ = z + (random.nextDouble() * 2 - 1) * ASIDE;
        return new double[] { side < 0 ? west + at : east - at, spotZ };
    }

    private static float smooth(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Where {@link #smooth} reaches a value, found by halving. */
    private static float unsmooth(float value)
    {
        float low = 0, high = 1;
        for (int i = 0; i < 24; i++)
        {
            float mid = (low + high) / 2;
            if (smooth(mid) < value)
                low = mid;
            else
                high = mid;
        }
        return (low + high) / 2;
    }
}
