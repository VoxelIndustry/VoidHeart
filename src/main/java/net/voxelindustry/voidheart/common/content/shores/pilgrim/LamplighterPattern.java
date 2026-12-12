package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The Lamplighter's lamps by its broken runes: how far each lit one lights the floor round its stand, how brightly it burns, how soon its keeper snuffs
 * another, and which one it snuffs. Lamps are given as x and z of their stands' middles, with whether each is lit. Pure, for tests.
 */
public final class LamplighterPattern
{
    /** How far a lit lamp lights the floor round its stand, flat, whole and with its last rune but one broken. */
    public static final double RADIUS       = 5.5;
    public static final double RADIUS_LEAST = 3.5;
    /** A lamp's flame: out, guttering as it is about to be snuffed or kindling, then low, middling and full. */
    public static final int    OUT          = 0;
    public static final int    GUTTERING    = 1;
    public static final int    FULL         = 4;
    /** The light each flame gives. */
    private static final int[] LIGHT        = { 0, 7, 11, 13, 15 };
    /** Ticks between two of its snuffing moves, whole and at its last rune but one. */
    public static final int    SNUFF_GAP    = 200;
    public static final int    SNUFF_GAP_LEAST = 80;
    /** How long a player stands at a snuffed lamp to kindle it again, and how near its stand they must be, flat. */
    public static final int    KINDLE_TICKS = 60;
    public static final double KINDLE_REACH = 1.8;

    private LamplighterPattern()
    {
    }

    /** How far through its runes it is, 0 whole to 1 at its last rune but one. */
    private static double spent(int broken)
    {
        return Math.clamp(broken / (double) (PilgrimRunes.RUNES - 1), 0, 1);
    }

    /** How far a lit lamp lights the floor round it with so many runes broken. */
    public static double radius(int broken)
    {
        return RADIUS - (RADIUS - RADIUS_LEAST) * spent(broken);
    }

    /** The flame a lit lamp burns at with so many runes broken: full, then lower at each step its pattern grows. */
    public static int flame(int broken)
    {
        return Math.max(GUTTERING + 1, FULL - PilgrimRunes.step(broken));
    }

    /** The light a flame gives. */
    public static int light(int flame)
    {
        return LIGHT[Math.clamp(flame, OUT, FULL)];
    }

    /** Ticks between two of its snuffing moves with so many runes broken. */
    public static int snuffGap(int broken)
    {
        return (int) Math.round(SNUFF_GAP - (SNUFF_GAP - SNUFF_GAP_LEAST) * spent(broken));
    }

    /** How far a place lies beyond the light of the nearest lit lamp, flat: negative inside its light, infinite with none lit. */
    public static double beyond(double x, double z, double[][] lamps, boolean[] lit, int broken)
    {
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < lamps.length; i++)
        {
            if (!lit[i])
                continue;
            nearest = Math.min(nearest, Math.hypot(x - lamps[i][0], z - lamps[i][1]));
        }
        return nearest - radius(broken);
    }

    /** Whether a place lies in the light of a lit lamp. */
    public static boolean lit(double x, double z, double[][] lamps, boolean[] lit, int broken)
    {
        return beyond(x, z, lamps, lit, broken) <= 0;
    }

    /** The lit lamp nearest a place, the one whoever stands there stands by, or -1 with none lit. */
    public static int nearestLit(double x, double z, double[][] lamps, boolean[] lit)
    {
        int nearest = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < lamps.length; i++)
        {
            double distance = Math.hypot(x - lamps[i][0], z - lamps[i][1]);
            if (lit[i] && distance < best)
            {
                best = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * The lit lamp it snuffs as a rune breaks: the one lighting the most of its fighters, given as x and z, the nearest to any of them among equals, or -1
     * with none lit.
     */
    public static int mostStoodBy(double[][] fighters, double[][] lamps, boolean[] lit, int broken)
    {
        double radius = radius(broken);
        int best = -1, bestCount = -1;
        double bestNear = Double.POSITIVE_INFINITY;
        for (int i = 0; i < lamps.length; i++)
        {
            if (!lit[i])
                continue;
            int count = 0;
            double near = Double.POSITIVE_INFINITY;
            for (double[] fighter : fighters)
            {
                double distance = Math.hypot(fighter[0] - lamps[i][0], fighter[1] - lamps[i][1]);
                if (distance <= radius)
                    count++;
                near = Math.min(near, distance);
            }
            if (count > bestCount || count == bestCount && near < bestNear)
            {
                best = i;
                bestCount = count;
                bestNear = near;
            }
        }
        return best;
    }

    /** Whether someone stands near enough a lamp's stand to kindle it, flat. */
    public static boolean atStand(double x, double z, double[] lamp)
    {
        return Math.hypot(x - lamp[0], z - lamp[1]) <= KINDLE_REACH;
    }
}
