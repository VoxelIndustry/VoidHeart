package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;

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
        WEDGED,
        OPENING,
        BEAM,
        RETURNING,
        /** Someone treads the star chart, so the hall sounds its alarm. */
        STIRRING,
        /** Its swords all the way round, with a party about it. Last, as an action is saved by its place here. */
        SPIN_CUT
    }

    /**
     * What it knows of its target and itself: {@code favourHammer} says which of its blades and its hammer it reaches for when both would do. Once
     * its core is bare the beam takes the arbalest's place, and while the core vents it neither beams nor leaps, nor under its gantry's beam.
     * {@code barred} says something built stands in its way that its weapons bring down, {@code shutIn} that it has long got nowhere for all its walking.
     */
    public record Situation(double distance, boolean targetOnFloor, int sinceLeap, int leapInterval, int outOfReachTicks, boolean twinCutReady, boolean hammerReady,
                            boolean loaded, boolean favourHammer, boolean coreOpen, boolean beamReady, boolean venting, boolean underGantry, boolean barred,
                            boolean shutIn)
    {
        public Situation(double distance, boolean targetOnFloor, int sinceLeap, int leapInterval, int outOfReachTicks, boolean twinCutReady, boolean hammerReady,
                         boolean loaded, boolean favourHammer, boolean coreOpen, boolean beamReady, boolean venting, boolean underGantry)
        {
            this(distance, targetOnFloor, sinceLeap, leapInterval, outOfReachTicks, twinCutReady, hammerReady, loaded, favourHammer, coreOpen, beamReady, venting,
                    underGantry, false, false);
        }

        public Situation(double distance, boolean targetOnFloor, int sinceLeap, int leapInterval, int outOfReachTicks, boolean twinCutReady, boolean hammerReady,
                         boolean loaded, boolean favourHammer, boolean coreOpen, boolean beamReady, boolean venting)
        {
            this(distance, targetOnFloor, sinceLeap, leapInterval, outOfReachTicks, twinCutReady, hammerReady, loaded, favourHammer, coreOpen, beamReady, venting, false);
        }

        public Situation(double distance, boolean targetOnFloor, int sinceLeap, int leapInterval, int outOfReachTicks, boolean twinCutReady, boolean hammerReady,
                         boolean loaded, boolean favourHammer)
        {
            this(distance, targetOnFloor, sinceLeap, leapInterval, outOfReachTicks, twinCutReady, hammerReady, loaded, favourHammer, false, false, false);
        }
    }

    private MessTactics()
    {
    }

    public static Action choose(Situation situation)
    {
        // Whatever its target does, it first cuts its way out of what is built round it, or leaps out of what it can't cut
        if (situation.barred() && situation.twinCutReady())
            return Action.TWIN_CUT;
        if (situation.barred() && situation.hammerReady())
            return Action.HAMMER;
        if (situation.shutIn() && !situation.barred() && !situation.venting())
            return Action.CROUCH;
        boolean leapDue = situation.sinceLeap() >= situation.leapInterval() || situation.outOfReachTicks() >= LEAP_OUT_OF_REACH;
        if (leapDue && situation.targetOnFloor() && !situation.venting())
            return situation.underGantry() ? Action.STALKING : Action.CROUCH;
        double distance = situation.distance();
        boolean beam = situation.beamReady() && !situation.venting() && distance <= VoidFireBeam.RANGE;
        if (!situation.targetOnFloor())
        {
            if (situation.coreOpen())
                return beam && distance >= ARBALEST_OFF_FLOOR_MIN ? Action.BEAM : Action.STALKING;
            return situation.loaded() && distance >= ARBALEST_OFF_FLOOR_MIN && distance <= ARBALEST_MAX ? Action.ARBALEST : Action.STALKING;
        }
        boolean cut = situation.twinCutReady() && distance <= TWIN_CUT_REACH;
        boolean hammer = situation.hammerReady() && distance >= HAMMER_MIN && distance <= HAMMER_MAX;
        if (cut && hammer)
            return situation.favourHammer() ? Action.HAMMER : Action.TWIN_CUT;
        if (cut)
            return Action.TWIN_CUT;
        if (hammer)
            return Action.HAMMER;
        if (situation.coreOpen())
            return beam && distance >= BEAM_MIN ? Action.BEAM : Action.STALKING;
        if (situation.loaded() && distance >= ARBALEST_MIN && distance <= ARBALEST_MAX)
            return Action.ARBALEST;
        return Action.STALKING;
    }

    /**
     * What follows a blow in its chain. It goes on while its target keeps near: mostly with another cut, with the hammer on every third blow and to
     * finish, never twice running, and with a spin instead once others are at its back, which always ends it.
     *
     * @param done     the blow just struck
     * @param link     its place in the chain, from 0
     * @param distance how far off its target is now
     * @return the next blow, or {@link Action#STALKING} if the chain is over
     */
    public static Action follow(Action done, int link, double distance, boolean targetOnFloor, boolean coreOpen, boolean surrounded)
    {
        int next = link + 1, most = coreOpen ? CHAIN_MOST_BARE : CHAIN_MOST;
        if (done != Action.TWIN_CUT && done != Action.HAMMER || next >= most || !targetOnFloor || distance > CHAIN_REACH)
            return Action.STALKING;
        if (surrounded)
            return Action.SPIN_CUT;
        boolean hammersNow = next == most - 1 || next % 3 == 2;
        if (hammersNow && done != Action.HAMMER && distance >= HAMMER_MIN && distance <= HAMMER_MAX)
            return Action.HAMMER;
        return Action.TWIN_CUT;
    }

    /** @return whether a cut in a chain is struck backhand, its swords crossing in from where the cut before left them spread */
    public static boolean isBackhand(int link)
    {
        return link % 2 == 1;
    }

    /** @return how long an action winds up before it strikes, or for a crouch before it leaps: shorter once its core is bare */
    public static int windup(Action action, boolean coreOpen)
    {
        return windup(action, coreOpen, false);
    }

    /** @param linked whether it follows another blow in a chain, which winds up far quicker than a first */
    public static int windup(Action action, boolean coreOpen, boolean linked)
    {
        int full = switch (action)
        {
            case TWIN_CUT -> linked ? TWIN_CUT_LINKED : TWIN_CUT_WINDUP;
            case SPIN_CUT -> linked ? SPIN_LINKED : SPIN_WINDUP;
            case HAMMER -> linked ? HAMMER_LINKED : HAMMER_WINDUP;
            case ARBALEST -> ARBALEST_AIM;
            case CROUCH -> LEAP_CROUCH;
            default -> 0;
        };
        return coreOpen ? Math.round(full * PHASE_TWO_WINDUP) : full;
    }

    /** @return how long an action holds it before it chooses again */
    public static int duration(Action action)
    {
        return duration(action, false);
    }

    public static int duration(Action action, boolean coreOpen)
    {
        return duration(action, coreOpen, false);
    }

    /** @return how long an action holds it if nothing follows it in a chain */
    public static int duration(Action action, boolean coreOpen, boolean linked)
    {
        return switch (action)
        {
            case WAKING -> WAKE_TICKS;
            case TWIN_CUT -> windup(action, coreOpen, linked) + TWIN_CUT_SECOND_BLADE + TWIN_CUT_RECOVER;
            case SPIN_CUT -> windup(action, coreOpen, linked) + SPIN_TICKS + SPIN_RECOVER;
            case HAMMER -> windup(action, coreOpen, linked) + HAMMER_RECOVER;
            case ARBALEST -> windup(action, coreOpen) + ARBALEST_RECOVER;
            case CROUCH -> windup(action, coreOpen);
            case LEAP -> LEAP_FLIGHT;
            case WEDGED -> WEDGED_TICKS;
            case OPENING -> OPENING_TICKS;
            case BEAM -> VoidFireBeam.CHARGE_TICKS + VoidFireBeam.FIRE_TICKS;
            default -> 0;
        };
    }

    /** @return how long into a blow the next of its chain may begin: a cut's once both blades are through, a hammer's once its ring has run out */
    public static int linksAt(Action action, boolean coreOpen, boolean linked)
    {
        return windup(action, coreOpen, linked) + (action == Action.TWIN_CUT ? TWIN_CUT_SECOND_BLADE + TWIN_CUT_GAP : HAMMER_RECOVER);
    }

    /**
     * @return whether its ribs and iris stand open on its core, its chest being open: as it kneels to open it, from a beam's charge to the end of
     * the venting after, and while it is wedged after a leap. The rest of the time they shut over it.
     */
    public static boolean baresCore(Action action, boolean venting)
    {
        return venting || action == Action.OPENING || action == Action.BEAM || action == Action.WEDGED;
    }

    /** @return how far open the iris is a tick later, from 0 shut to 1 open */
    public static float iris(float now, boolean bares)
    {
        return Math.clamp(now + (bares ? 1F : -1F) / IRIS_TICKS, 0, 1);
    }

    /** @return how far through opening its chest is, from 0 shut to 1 open, so many ticks into the opening */
    public static float chestOpen(float openingTicks)
    {
        return Math.clamp((openingTicks - CHEST_OPENS_FROM) / CHEST_OPEN_TICKS, 0, 1);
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

    /**
     * @return whether one of its two outstretched blades passes a point during a tick of its spin, counted from 1. They start straight out to its
     * right and left and turn clockwise as seen from above, so everything in reach is passed twice, half a turn apart.
     */
    public static boolean passedBySpin(double yawDegrees, double dx, double dz, int tick)
    {
        if (tick < 1 || tick > SPIN_TICKS || Math.hypot(dx, dz) > TWIN_CUT_REACH)
            return false;
        double step = 360.0 / SPIN_TICKS;
        double behindBlade = between(yawDegrees, dx, dz) - 90 - step * (tick - 1);
        return ((behindBlade % 180) + 180) % 180 < step;
    }

    /** @return whether its arbalest arm, its lower left, can turn to a point while the rest of it goes on facing where it does */
    public static boolean inArbalestArc(double yawDegrees, double dx, double dz)
    {
        double turn = between(yawDegrees, dx, dz);
        return turn >= -ASIDE_OUT && turn <= ASIDE_ACROSS;
    }

    /** @return how far a point lies round from where it faces, in degrees from -180 to 180, its right positive */
    private static double between(double yawDegrees, double dx, double dz)
    {
        double turn = (Math.toDegrees(Math.atan2(-dx, dz)) - yawDegrees) % 360;
        return turn > 180 ? turn - 360 : turn < -180 ? turn + 360 : turn;
    }

    /** @return how far the hammer's ring has rolled from where it struck, a number of ticks after */
    public static double ringRadius(int ticksSinceSlam)
    {
        return Math.min(SHOCKWAVE_RADIUS, ticksSinceSlam * SHOCKWAVE_SPEED);
    }

    /** @return whether a body on the ground this far from the strike is caught by the ring's front at that tick */
    public static boolean caughtByRing(double distance, int ticksSinceSlam)
    {
        return ticksSinceSlam > 0 && ringShows(ticksSinceSlam) && Math.abs(distance - ringRadius(ticksSinceSlam)) <= SHOCKWAVE_BAND;
    }

    /** @return whether the shockwave's ring is still running out, so drawn and able to catch anyone, that many ticks after the slam */
    public static boolean ringShows(int ticksSinceSlam)
    {
        return ticksSinceSlam * SHOCKWAVE_SPEED < SHOCKWAVE_RADIUS;
    }

    /** @return how high over the line between take-off and landing a leap is, a fraction {@code t} of the way through it */
    public static double leapHeight(double t)
    {
        return 4 * LEAP_APEX * t * (1 - t);
    }
}
