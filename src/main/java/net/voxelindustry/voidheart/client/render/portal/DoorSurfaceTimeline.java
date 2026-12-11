package net.voxelindustry.voidheart.client.render.portal;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Look;
import net.voxelindustry.voidheart.client.render.portal.PortalSurfaceTimeline.Phase;

/**
 * A door's surface plays a portal's moments quicker, since a door is opened to be walked through at once: the rim runs up both jambs from the threshold,
 * the void rises from it, then the far side shows. Shut, the far side goes first and the void sinks back into the threshold. Torn, when the door is
 * gone, it falls apart as a portal does. Every value runs from 0 to 1 and each phase ends exactly at its length.
 */
public final class DoorSurfaceTimeline
{
    public static final float RIM_TICKS    = 8;
    /** The void starts rising once the rim is this far round. */
    public static final float SPREAD_FROM  = 0.4F;
    public static final float SPREAD_TICKS = 10;
    /** The far side starts showing once the void has risen this far. */
    public static final float SIGHT_FROM   = 0.5F;
    public static final float SIGHT_TICKS  = 8;

    public static final float SIGHT_OUT_TICKS = 3;
    public static final float DRAIN_FROM      = 2;
    public static final float DRAIN_TICKS     = 8;
    public static final float RIM_OUT_FROM    = DRAIN_FROM + DRAIN_TICKS * 0.75F;
    public static final float RIM_OUT_TICKS   = 5;

    private DoorSurfaceTimeline()
    {
    }

    public static float length(Phase phase)
    {
        return switch (phase)
        {
            case OPENING -> RIM_TICKS * SPREAD_FROM + SPREAD_TICKS * SIGHT_FROM + SIGHT_TICKS;
            case OPEN -> Float.POSITIVE_INFINITY;
            case DRAINING -> Math.max(RIM_OUT_FROM + RIM_OUT_TICKS, DRAIN_FROM + DRAIN_TICKS);
            case TEARING -> PortalSurfaceTimeline.length(Phase.TEARING);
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
            case TEARING -> PortalSurfaceTimeline.at(Phase.TEARING, ticks);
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
