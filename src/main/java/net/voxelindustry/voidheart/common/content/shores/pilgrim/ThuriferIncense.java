package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;

/**
 * The incense the Thurifer's censer fills its hall with: a bank of smoke rolling out from its throne down the hall, a little round the dais as it wakes
 * and further at every rune, its front ragged and running on ahead along the side walls, so the clear floor left shrinks toward the way in. It stands
 * {@link #TOP} blocks deep over the hall's floor. Worked out from the hall's corners, the runes broken and the hall's own seed alone, so every client lays
 * the same bank.
 */
public final class ThuriferIncense
{
    /** How far from the throne the bank reaches as the Thurifer wakes, and how much further at each rune. */
    public static final double FIRST      = 6;
    public static final double PER_RUNE   = 3.5;
    /** How much further on the bank runs along the side walls, and over how far from them that lead falls away. */
    public static final double WALL_LEAD  = 6;
    public static final double WALL_REACH = 5;
    /** How far its front wanders either way, and how wide each of its tongues and bays is, in blocks. */
    public static final double RAGGED     = 2;
    public static final double TONGUE     = 4;
    /** How deep the bank stands over the hall's floor, in blocks. */
    public static final int    TOP        = 7;

    private ThuriferIncense()
    {
    }

    /** How far from the throne the bank reaches with that many runes broken, before its lead along the walls and its ragged front. */
    public static double reach(int broken)
    {
        return FIRST + PER_RUNE * broken;
    }

    /** Where the bank rolls out from: the throne's station, from the hall's corners, x and z. */
    public static double[] source(int x0, int z0, int x1)
    {
        return new double[] { (x0 + x1 + 1) / 2.0, z0 + ShoresCitadel.THRONE_IN + 0.5 };
    }

    /** How much further on the bank runs at a place for standing near a side wall of a hall running north and south, x0 to x1. */
    public static double lead(double x, int x0, int x1)
    {
        double wall = Math.min(x - x0, x1 + 1 - x);
        return WALL_LEAD * Math.clamp(1 - wall / WALL_REACH, 0, 1);
    }

    /**
     * How far inside the bank a place lies, in blocks, negative outside it: from the throne's station at the hall's north end, the bank reaching {@code
     * reach} on, further along the walls, its front wandering by the hall's seed.
     */
    public static double inside(double x, double z, int x0, int z0, int x1, double reach, long seed)
    {
        double[] from = source(x0, z0, x1);
        return reach + lead(x, x0, x1) + RAGGED * noise(x / TONGUE, z / TONGUE, seed) - Math.hypot(x - from[0], z - from[1]);
    }

    /** Smooth noise from -1 to 1, changing over about a unit. */
    static double noise(double x, double z, long seed)
    {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = smooth(x - ix), fz = smooth(z - iz);
        double top = lerp(fx, corner(ix, iz, seed), corner(ix + 1, iz, seed));
        double bottom = lerp(fx, corner(ix, iz + 1, seed), corner(ix + 1, iz + 1, seed));
        return lerp(fz, top, bottom);
    }

    private static double corner(int x, int z, long seed)
    {
        long hash = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        hash = (hash ^ hash >>> 31) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ hash >>> 29) * 0x94D049BB133111EBL;
        hash ^= hash >>> 32;
        return (hash & 0xFFFFFF) / (double) 0x7FFFFF - 1;
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b)
    {
        return a + (b - a) * t;
    }
}
