package net.voxelindustry.voidheart.common.world.shores;

/**
 * Value noise for the coast's dunes, cliffs and edges: steady lattice values blended with a smoothstep, the same everywhere for one seed.
 */
public final class ShoresNoise
{
    private static final float UNIT = 1F / (1 << 24);

    private ShoresNoise()
    {
    }

    /** A value in [0, 1) for one lattice point. */
    public static float hash(int x, int z, long seed)
    {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return (h >>> 40) * UNIT;
    }

    /** Smooth noise in [0, 1] over a plane, one lattice cell per unit. */
    public static float smooth(float x, float z, long seed)
    {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        float fx = fade(x - x0);
        float fz = fade(z - z0);
        float north = lerp(fx, hash(x0, z0, seed), hash(x0 + 1, z0, seed));
        float south = lerp(fx, hash(x0, z0 + 1, seed), hash(x0 + 1, z0 + 1, seed));
        return lerp(fz, north, south);
    }

    /** Smooth noise in [0, 1] along a line, one lattice cell per unit. */
    static float smooth(float x, long seed)
    {
        int x0 = (int) Math.floor(x);
        return lerp(fade(x - x0), hash(x0, 0, seed), hash(x0 + 1, 0, seed));
    }

    /** 0 below {@code from}, 1 past {@code to}, eased between. */
    static float ramp(float from, float to, float value)
    {
        return fade(Math.clamp((value - from) / (to - from), 0F, 1F));
    }

    private static float fade(float t)
    {
        return t * t * (3 - 2 * t);
    }

    private static float lerp(float t, float a, float b)
    {
        return a + (b - a) * t;
    }
}
