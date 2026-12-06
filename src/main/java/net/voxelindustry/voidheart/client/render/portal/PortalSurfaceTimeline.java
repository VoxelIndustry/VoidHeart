package net.voxelindustry.voidheart.client.render.portal;

import net.minecraft.util.Mth;

/**
 * How far along a portal's surface is at a moment of its opening, going dark or tearing: how much of the rim has traced round the frame from the core,
 * how far the void has spread from the core's eye, how much of the far side shows, and how far a torn surface has fallen apart. Every value runs from 0
 * to 1 and each phase ends exactly at its length.
 */
public final class PortalSurfaceTimeline
{
    public enum Phase
    {
        OPENING,
        OPEN,
        /** Out of power: the far side fades, the void drains into the eye, the rim goes out. */
        DRAINING,
        /** Cut or broken: the surface cracks and falls apart. */
        TEARING
    }

    public record Look(float rim, float spread, float sight, float tear)
    {
        public static final Look OPEN = new Look(1, 1, 1, 0);
    }

    public static final float RIM_TICKS     = 20;
    /** The void starts spreading once the rim is this far round. */
    public static final float SPREAD_FROM   = 0.6F;
    public static final float SPREAD_TICKS  = 25;
    /** The far side starts showing once the void has spread this far. */
    public static final float SIGHT_FROM    = 0.7F;
    public static final float SIGHT_TICKS   = 20;

    public static final float SIGHT_OUT_TICKS = 10;
    public static final float DRAIN_FROM      = 6;
    public static final float DRAIN_TICKS     = 20;
    public static final float RIM_OUT_FROM    = DRAIN_FROM + DRAIN_TICKS * 0.8F;
    public static final float RIM_OUT_TICKS   = 12;

    public static final float TEAR_TICKS       = 20;
    public static final float TEAR_SIGHT_TICKS = 3;

    private PortalSurfaceTimeline()
    {
    }

    public static float length(Phase phase)
    {
        return switch (phase)
        {
            case OPENING -> RIM_TICKS * SPREAD_FROM + SPREAD_TICKS * SIGHT_FROM + SIGHT_TICKS;
            case OPEN -> Float.POSITIVE_INFINITY;
            case DRAINING -> RIM_OUT_FROM + RIM_OUT_TICKS;
            case TEARING -> TEAR_TICKS;
        };
    }

    public static Look at(Phase phase, float ticks)
    {
        return switch (phase)
        {
            case OPEN -> Look.OPEN;
            case OPENING ->
            {
                float spreadFrom = RIM_TICKS * SPREAD_FROM;
                float sightFrom = spreadFrom + SPREAD_TICKS * SIGHT_FROM;
                yield new Look(ease(ticks / RIM_TICKS), ease((ticks - spreadFrom) / SPREAD_TICKS), ease((ticks - sightFrom) / SIGHT_TICKS), 0);
            }
            case DRAINING -> new Look(1 - ease((ticks - RIM_OUT_FROM) / RIM_OUT_TICKS), 1 - ease((ticks - DRAIN_FROM) / DRAIN_TICKS),
                    1 - ease(ticks / SIGHT_OUT_TICKS), 0);
            case TEARING -> new Look(1 - ease(ticks / TEAR_TICKS), 1, 1 - ease(ticks / TEAR_SIGHT_TICKS), ease(ticks / TEAR_TICKS));
        };
    }

    public static boolean over(Phase phase, float ticks)
    {
        return ticks >= length(phase);
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
