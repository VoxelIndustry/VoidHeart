package net.voxelindustry.voidheart.common.world.shores;

/**
 * When each column of a weeping stones' hollow fills with black blood once the Weeping falls on it: the middle ring first, each ring out
 * {@link #RING_TICKS} after the one inside it, the columns of a ring coming in one by one over its own span so the tarn creeps outward rather than
 * stepping. Counted in ticks of rain at full strength, so the fill slows while the rain eases in. Pure.
 */
public final class WeepingTarn
{
    /** How long each ring takes to fill, at full rain. */
    public static final int RING_TICKS = 15 * 20;
    /** How long the rain falls before the middle starts to fill. */
    public static final int FIRST      = 4 * 20;

    private WeepingTarn()
    {
    }

    /** How long a column of a ring waits under the rain before it fills. */
    public static int fillsAfter(int ring, int x, int z)
    {
        return FIRST + (int) Math.round((ring + share(x, z)) * RING_TICKS);
    }

    /** How long a tarn of so many rings takes to fill to its rim. */
    public static int full(int rings)
    {
        return FIRST + rings * RING_TICKS;
    }

    // Where in its ring's span a column comes in, the same every time
    private static double share(int x, int z)
    {
        long hash = x * 0x9E37_79B9_7F4A_7C15L ^ z * 0xC2B2_AE3D_27D4_EB4FL;
        hash = (hash ^ (hash >>> 31)) * 0xBF58_476D_1CE4_E5B9L;
        hash ^= hash >>> 29;
        return (hash >>> 11) / (double) (1L << 53) * 0.95;
    }
}
