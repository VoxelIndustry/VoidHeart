package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * The way a runner goes over the land from its mother's foot, seen from above: nearly straight, in hops of {@link #HOP} blocks touching the ground between
 * them, {@link #STRETCH} hops to each piece of it that stands in the world. Pure.
 *
 * @param dx how far off it is thrown, in blocks
 */
public record RunnerWay(int seed, int dx, int dz)
{
    /** How long a hop is, in blocks, and how many go to a piece. */
    public static final int    HOP = 4, STRETCH = 4;
    /** How far short of where it goes it ends, in blocks, at the edge of what comes up there. */
    private static final float SHORT = 1.4F;
    /** How far to one side it strays, in blocks, and how far along it does so again, in radians a block. */
    private static final float STRAYS = 5, WINDS = 0.055F;

    /** How many hops it is in all. */
    public int hops()
    {
        return Math.max(1, Math.round((float) Math.hypot(dx, dz) / HOP));
    }

    public int stretches()
    {
        return Mth.positiveCeilDiv(hops(), STRETCH);
    }

    /** How many hops one of its pieces has. */
    public int hops(int stretch)
    {
        return Math.min(STRETCH, hops() - stretch * STRETCH);
    }

    /** How far it has to grow, in blocks. */
    public float length()
    {
        return hops() * HOP;
    }

    /** How far off its foot it is along X, so far along. */
    public double x(float along)
    {
        double share = share(along);
        return dx * share - dz / Math.hypot(dx, dz) * strays(along);
    }

    public double z(float along)
    {
        double share = share(along);
        return dz * share + dx / Math.hypot(dx, dz) * strays(along);
    }

    private double share(float along)
    {
        return along / length() * (1 - SHORT / Math.hypot(dx, dz));
    }

    private double strays(float along)
    {
        return Math.sin(Math.floorMod(seed, 628) / 100F + along * WINDS) * Math.sin(Math.PI * along / length()) * STRAYS;
    }
}
