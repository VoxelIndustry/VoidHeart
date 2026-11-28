package net.voxelindustry.voidheart.common.content.atelier.mess;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/** What the Kernacian Mess does next, worked out from what it knows of its target: pure, so its choices can be tested without a world. */
public final class MessTactics
{
    public enum Action
    {
        DORMANT,
        WAKING,
        STALKING,
        TWIN_CUT,
        HAMMER,
        ARBALEST,
        CROUCH,
        LEAP,
        WEDGED
    }

    /** What it knows of its target and itself: {@code favourHammer} says which of its blades and its hammer it reaches for when both would do. */
    public record Situation(double distance, boolean targetOnFloor, int sinceLeap, int leapInterval, int outOfReachTicks, boolean twinCutReady, boolean hammerReady,
                            boolean loaded, boolean favourHammer)
    {
    }

    private MessTactics()
    {
    }

    public static Action choose(Situation situation)
    {
        boolean leapDue = situation.sinceLeap() >= situation.leapInterval() || situation.outOfReachTicks() >= LEAP_OUT_OF_REACH;
        if (leapDue && situation.targetOnFloor())
            return Action.CROUCH;
        double distance = situation.distance();
        if (!situation.targetOnFloor())
            return situation.loaded() && distance >= ARBALEST_OFF_FLOOR_MIN && distance <= ARBALEST_MAX ? Action.ARBALEST : Action.STALKING;
        boolean cut = situation.twinCutReady() && distance <= TWIN_CUT_REACH;
        boolean hammer = situation.hammerReady() && distance >= HAMMER_MIN && distance <= HAMMER_MAX;
        if (cut && hammer)
            return situation.favourHammer() ? Action.HAMMER : Action.TWIN_CUT;
        if (cut)
            return Action.TWIN_CUT;
        if (hammer)
            return Action.HAMMER;
        if (situation.loaded() && distance >= ARBALEST_MIN && distance <= ARBALEST_MAX)
            return Action.ARBALEST;
        return Action.STALKING;
    }

    /** @return how long an action holds it before it chooses again */
    public static int duration(Action action)
    {
        return switch (action)
        {
            case WAKING -> WAKE_TICKS;
            case TWIN_CUT -> TWIN_CUT_WINDUP + TWIN_CUT_SECOND_BLADE + TWIN_CUT_RECOVER;
            case HAMMER -> HAMMER_WINDUP + HAMMER_RECOVER;
            case ARBALEST -> ARBALEST_AIM + ARBALEST_RECOVER;
            case CROUCH -> LEAP_CROUCH;
            case LEAP -> LEAP_FLIGHT;
            case WEDGED -> WEDGED_TICKS;
            default -> 0;
        };
    }

    /** @return whether a point lies within its blades' sweep: in reach, and within half the arc either side of where it faces */
    public static boolean inCut(double yawDegrees, double dx, double dz)
    {
        double distance = Math.hypot(dx, dz);
        if (distance > TWIN_CUT_REACH)
            return false;
        if (distance < 0.5)
            return true;
        double facingX = -Math.sin(Math.toRadians(yawDegrees)), facingZ = Math.cos(Math.toRadians(yawDegrees));
        double cos = (dx * facingX + dz * facingZ) / distance;
        return cos >= Math.cos(Math.toRadians(TWIN_CUT_ARC / 2));
    }

    /** @return how far the hammer's ring has rolled from where it struck, a number of ticks after */
    public static double ringRadius(int ticksSinceSlam)
    {
        return Math.min(SHOCKWAVE_RADIUS, ticksSinceSlam * SHOCKWAVE_SPEED);
    }

    /** @return whether a body on the ground this far from the strike is caught by the ring's front at that tick */
    public static boolean caughtByRing(double distance, int ticksSinceSlam)
    {
        double radius = ringRadius(ticksSinceSlam);
        return ticksSinceSlam > 0 && radius < SHOCKWAVE_RADIUS + SHOCKWAVE_BAND && Math.abs(distance - radius) <= SHOCKWAVE_BAND;
    }

    /** @return how high over the line between take-off and landing a leap is, a fraction {@code t} of the way through it */
    public static double leapHeight(double t)
    {
        return 4 * LEAP_APEX * t * (1 - t);
    }
}
