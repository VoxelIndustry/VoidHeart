package net.voxelindustry.voidheart.common.invasion;

/**
 * How thick a gathering breach's overcast hangs over someone: whole within its radius less a fade, thinning to nothing past it, with no hard edge; and
 * how fast it closes in on someone coming under it and clears from someone leaving. Pure, so it is unit tested.
 */
public final class OvercastReach
{
    // How far either side of the radius it thins over, in blocks
    public static final double FADE        = 32;
    // Ticks it takes to close in fully, and to clear
    public static final int    CLOSE_TICKS = 60 * 20;
    public static final int    CLEAR_TICKS = 30 * 20;

    private OvercastReach()
    {
    }

    /**
     * How thick it hangs at a distance from its breach, from 0 to 1.
     */
    public static float at(double distance)
    {
        if (!(distance >= 0))
            return 0;
        double inner = InvasionBalance.OVERCAST_RADIUS - FADE, outer = InvasionBalance.OVERCAST_RADIUS + FADE;
        if (distance <= inner)
            return 1;
        if (distance >= outer)
            return 0;
        double t = (outer - distance) / (outer - inner);
        return (float) (t * t * (3 - 2 * t));
    }

    /**
     * A tick on from how thick it hung toward how thick it should: slowly closing in, a little faster clearing.
     */
    public static float approach(float current, float target)
    {
        if (current < target)
            return Math.min(target, current + 1F / CLOSE_TICKS);
        if (current > target)
            return Math.max(target, current - 1F / CLEAR_TICKS);
        return current;
    }
}
