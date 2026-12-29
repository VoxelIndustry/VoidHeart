package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/** How a Suitor beats its wings: in bursts of its own, with a pause now and then where it hangs on them, and slowly while it hovers. Pure. */
final class WingBeat
{
    /** How far its wings fold back and come forward, in degrees, and how far they stand open as it hangs on them. */
    static final float BACK = 62, AHEAD = -22, OPEN = 4;
    /** How fast it beats, in radians a tick, hovering and in flight, and how much that varies. */
    private static final float HOVERS = 0.42F, FLIES = 0.95F, VARIES = 0.35F;
    /** How long a burst and the pause after it take together, in ticks, and how much of that it hangs. */
    private static final float BURST = 34, HANGS = 0.22F;
    /** How fast it comes to rest on them, a tick. */
    private static final float EASES = 0.3F;

    private float phase, hung, angle = OPEN, before = OPEN;

    WingBeat(int seed)
    {
        phase = Math.floorMod(seed, 63) / 10F;
        hung = Math.floorMod(seed / 7, (int) BURST);
    }

    /** @param pace how fast it flies, from 0 as it hovers to 1 */
    void tick(float pace)
    {
        before = angle;
        hung += 0.8F + 0.4F * Mth.sin(phase * 0.13F);
        if (hung > BURST)
            hung -= BURST;
        if (hung > BURST * (1 - HANGS) && pace > 0.3F)
        {
            angle = Mth.lerp(EASES, angle, OPEN);
            return;
        }
        phase += Mth.lerp(pace, HOVERS, FLIES) * (1 + VARIES * Mth.sin(phase * 0.31F + 1.7F * Mth.sin(phase * 0.17F)));
        float over = Mth.lerp(pace, 0.55F, 1), to = Mth.lerp(0.5F + 0.5F * Mth.sin(phase), Mth.lerp(over, OPEN, AHEAD), Mth.lerp(over, OPEN, BACK));
        angle = Mth.lerp(0.7F, angle, to);
    }

    /** How far its wings are folded back, in degrees. */
    float angle(float partialTicks)
    {
        return Mth.lerp(partialTicks, before, angle);
    }
}
