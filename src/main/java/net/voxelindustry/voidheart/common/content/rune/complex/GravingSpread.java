package net.voxelindustry.voidheart.common.content.rune.complex;

/**
 * How a rune just graved on the world spreads over its faces before it lights, as Wraith Ink spreads: from a few seeds in each rune, outward with a soft
 * front, one rune after another in the order they were laid, and the whole complex lighting once the last has spread. Pure, so the client draws it from the
 * ticks since it saw the complex appear.
 */
public final class GravingSpread
{
    /** Ticks each rune takes to spread over its faces, and how far behind the one before it each starts. */
    public static final float SPREAD_TICKS = 24;
    public static final float STAGGER_TICKS = 6;
    /** How many seeds a rune spreads from, and how wide the soft front is, in shares of the rune's width. */
    public static final int   SEEDS = 3;
    public static final float FRONT = 0.18F;
    /** How far the front must run, in shares of the rune's width, to reach every corner from the farthest seed. */
    private static final float REACH = 1.5F;

    private GravingSpread()
    {
    }

    /** How far a rune has spread, from 0 to 1, {@code age} ticks after its complex appeared. */
    public static float progress(int node, float age)
    {
        return clamp((age - node * STAGGER_TICKS) / SPREAD_TICKS);
    }

    /** Ticks until every rune of a complex this size has spread, when the complex lights. */
    public static float done(int nodes)
    {
        return Math.max(0, nodes - 1) * STAGGER_TICKS + SPREAD_TICKS;
    }

    /**
     * How inked a point of a rune is, from 0 to 1, as it spreads.
     *
     * @param x    across the rune, from 0 to 1
     * @param y    down the rune, from 0 to 1
     * @param seed tells one rune's seeds from another's
     */
    public static float inked(float x, float y, float progress, int seed)
    {
        if (progress >= 1)
            return 1;
        float reach = progress * (REACH + FRONT);
        float nearest = Float.MAX_VALUE;
        for (int s = 0; s < SEEDS; s++)
        {
            float sx = unit(seed, 2 * s), sy = unit(seed, 2 * s + 1);
            nearest = Math.min(nearest, (float) Math.hypot(x - sx, y - sy));
        }
        return clamp((reach - nearest) / FRONT);
    }

    /** How brightly the spreading front glows at a point that is this inked: most where it is half inked, none where it is bare or whole. */
    public static float front(float inked)
    {
        return inked <= 0 || inked >= 1 ? 0 : 1 - Math.abs(2 * inked - 1);
    }

    /** A seed's coordinate, kept off the very edge so a rune never starts from a corner alone. */
    private static float unit(int seed, int index)
    {
        int hash = seed * 0x9E3779B1 + index * 0x85EBCA77;
        hash ^= hash >>> 15;
        hash *= 0x2C1B3C6D;
        hash ^= hash >>> 12;
        return 0.15F + 0.7F * ((hash >>> 8) & 0xFFFF) / 65535F;
    }

    private static float clamp(float value)
    {
        return Math.max(0, Math.min(1, value));
    }
}
