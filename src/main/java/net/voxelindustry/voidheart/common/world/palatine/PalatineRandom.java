package net.voxelindustry.voidheart.common.world.palatine;

/**
 * A SplitMix64 stream keyed by the seed and a position. Worlds depend on its exact results, so it must never change.
 */
public final class PalatineRandom
{
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;
    private static final long MIX_A = 0xBF58476D1CE4E5B9L;
    private static final long MIX_B = 0x94D049BB133111EBL;
    private static final double UNIT = 0x1.0p-53;

    private long state;

    public PalatineRandom(long seed, long... keys)
    {
        state = hash(seed, keys);
    }

    public static long mix(long value)
    {
        long mixed = value + GOLDEN;
        mixed = (mixed ^ (mixed >>> 30)) * MIX_A;
        mixed = (mixed ^ (mixed >>> 27)) * MIX_B;
        return mixed ^ (mixed >>> 31);
    }

    public static long hash(long seed, long... keys)
    {
        long hash = mix(seed);
        for (long key : keys)
            hash = mix(hash ^ key);
        return hash;
    }

    /** A value in [0, 1) from a hash alone. */
    public static double unit(long hash)
    {
        return (hash >>> 11) * UNIT;
    }

    public long nextLong()
    {
        state += GOLDEN;
        return mix(state);
    }

    public int nextInt(int bound)
    {
        return (int) Long.remainderUnsigned(nextLong(), bound);
    }

    /** A whole number from low to high, both included. */
    public int between(int low, int high)
    {
        return low + nextInt(high - low + 1);
    }

    public boolean chance(double odds)
    {
        return unit(nextLong()) < odds;
    }

    public <T> T pick(T[] values)
    {
        return values[nextInt(values.length)];
    }
}
