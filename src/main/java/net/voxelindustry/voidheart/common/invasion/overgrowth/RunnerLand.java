package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * How one piece of a runner lies on the land under it: how high the ground is where each of its hops touches it, for the first, and how high each hop
 * springs, for what stands under it. Pure.
 *
 * @param nodes in blocks
 * @param rises in halves of a block
 */
public record RunnerLand(int[] nodes, int[] rises)
{
    /** How high a hop springs over open ground, how high at most, and how far clear of what is under it, in blocks. */
    static final float  RISES = 1.5F;
    private static final float MOST = 14, CLEAR = 0.4F;

    /** How high the ground is at a place, its own top. */
    @FunctionalInterface
    public interface Ground
    {
        int at(int x, int z);
    }

    /**
     * @param x where its mother's foot is
     */
    static RunnerLand of(RunnerWay way, int stretch, double x, double z, Ground ground)
    {
        int hops = way.hops(stretch), first = stretch * RunnerWay.STRETCH;
        var tops = new int[hops + 1];
        for (int i = 0; i <= hops; i++)
            tops[i] = top(way, (first + i) * RunnerWay.HOP, x, z, ground);
        var rises = new int[hops];
        for (int i = 0; i < hops; i++)
        {
            float rise = RISES;
            for (int step = 1; step < RunnerWay.HOP * 2; step++)
            {
                float share = step / (RunnerWay.HOP * 2F);
                int under = top(way, (first + i + share) * RunnerWay.HOP, x, z, ground);
                rise = Math.max(rise, (under + CLEAR - Mth.lerp(share, tops[i], tops[i + 1])) / arch(share));
            }
            rises[i] = Mth.ceil(Math.min(MOST, rise) * 2);
        }
        int from = tops[0];
        for (int i = 0; i <= hops; i++)
            tops[i] = Math.clamp(tops[i] - from, Byte.MIN_VALUE, Byte.MAX_VALUE);
        return new RunnerLand(tops, rises);
    }

    private static int top(RunnerWay way, float along, double x, double z, Ground ground)
    {
        return ground.at(Mth.floor(x + way.x(along)), Mth.floor(z + way.z(along)));
    }

    private static float arch(float share)
    {
        return 4 * share * (1 - share);
    }

    /** How high it is over its first touch of the ground, so far along, in blocks. */
    public float up(float along)
    {
        int hop = Math.clamp((int) (along / RunnerWay.HOP), 0, rises.length - 1);
        float share = Math.clamp(along / RunnerWay.HOP - hop, 0, 1);
        return Mth.lerp(share, nodes[hop], nodes[hop + 1]) + rises[hop] / 2F * arch(share);
    }

    /** How long this piece is, in blocks. */
    public float length()
    {
        return rises.length * RunnerWay.HOP;
    }

    /** Both as one number for clients, a byte for each node and a byte for each hop, and back. */
    long packedNodes()
    {
        long packed = 0;
        for (int i = 0; i < nodes.length; i++)
            packed |= (nodes[i] & 0xFFL) << i * 8;
        return packed;
    }

    int packedRises()
    {
        int packed = 0;
        for (int i = 0; i < rises.length; i++)
            packed |= (rises[i] & 0xFF) << i * 8;
        return packed;
    }

    static RunnerLand unpacked(long nodes, int rises)
    {
        int hops = 0;
        while (hops < RunnerWay.STRETCH && (rises >> hops * 8 & 0xFF) != 0)
            hops++;
        hops = Math.max(1, hops);
        var tops = new int[hops + 1];
        for (int i = 0; i <= hops; i++)
            tops[i] = (byte) (nodes >> i * 8);
        var springs = new int[hops];
        for (int i = 0; i < hops; i++)
            springs[i] = rises >> i * 8 & 0xFF;
        return new RunnerLand(tops, springs);
    }
}
