package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;

/**
 * Where the High Seneschal's staff points once it stands, at a tick of each thing it does with it: round from straight ahead, to its right above 0, and up from
 * level, in degrees. The same for the staff drawn and the one that strikes. Pure and unit tested.
 */
public final class StaffForms
{
    public record Aim(double round, double up)
    {
        private Aim toward(Aim to, double t)
        {
            return new Aim(round + (to.round - round) * t, up + (to.up - up) * t);
        }
    }

    /** Carried by its side, its foot to the floor. */
    public static final Aim CARRIED = new Aim(20, 90);
    private static final Aim DRAWN = new Aim(125, 4), SPENT = new Aim(-120, 4);
    private static final Aim OVERHEAD = new Aim(0, 148), STRUCK = new Aim(0, -16);
    /** How many ticks before its blow it stops drawing back. */
    private static final int STILL = 5;
    /** How far to either side of the staff it still tells. */
    private static final double WIDE = 9;

    private StaffForms()
    {
    }

    private static double ease(double t)
    {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Drawn back to its right, then swept round to its left. */
    public static Aim reap(double tick)
    {
        if (tick < REAP_WINDUP)
            return CARRIED.toward(DRAWN, ease(tick / (REAP_WINDUP - STILL)));
        if (tick < REAP_WINDUP + REAP_TICKS)
            return DRAWN.toward(SPENT, (tick - REAP_WINDUP) / REAP_TICKS);
        return SPENT.toward(CARRIED, ease((tick - REAP_WINDUP - REAP_TICKS) / REAP_REST));
    }

    /** Whether the staff goes over somebody that far round from ahead in the tick up to this one. */
    public static boolean reaps(int tick, double round)
    {
        return tick > REAP_WINDUP && tick <= REAP_WINDUP + REAP_TICKS && round <= reap(tick - 1).round() + WIDE && round >= DRAWN.toward(SPENT, (double) (tick - REAP_WINDUP) / REAP_TICKS).round() - WIDE;
    }

    /** Raised over its head, then brought down before it. */
    public static Aim line(double tick)
    {
        if (tick < LINE_WINDUP - 3)
            return CARRIED.toward(OVERHEAD, ease(tick / (LINE_WINDUP - 3 - STILL)));
        if (tick < LINE_WINDUP)
        {
            double t = (tick - LINE_WINDUP + 3) / 3;
            return OVERHEAD.toward(STRUCK, t * t);
        }
        return STRUCK.toward(CARRIED, ease((tick - LINE_WINDUP - LINE_TICKS) / LINE_REST));
    }
}
