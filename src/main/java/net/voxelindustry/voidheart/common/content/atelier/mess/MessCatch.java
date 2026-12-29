package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;

/**
 * How the Kernacian Mess takes a Klein Star or a falling anvil out of the air: with which arm, when its hands are too busy for it, and where that arm
 * points as it reaches, winds back and throws. The arm works on its own while the rest of it goes on with what it does. Pure, so it can be tested
 * without a world, and the same on both sides.
 */
public final class MessCatch
{
    /** Its arms, in the order the model has them. */
    public enum Arm
    {
        UPPER_RIGHT, UPPER_LEFT, LOWER_RIGHT, LOWER_LEFT
    }

    public enum Phase
    {
        /** No arm is at it. */
        NONE,
        /** An arm is out toward what comes. */
        REACHING,
        /** Its hand is on it: the arm winds back, then swings at whom it is thrown at. */
        HOLDING,
        /** Thrown, the arm comes back in. */
        THROWN
    }

    /** How many ticks before it would come within reach an arm goes out for it, and how long it waits for it at most. */
    public static final int LEAD = 5, GIVE_UP = 20;
    /** How far from its shoulder a star may pass for it to go after it, in blocks. */
    public static final double GRASP = 4;
    /** How long it holds what it caught, how much of that the arm takes to wind back, and how much of the end of it to swing. */
    public static final int HOLD = 18, WIND = 8, SWING = 3;
    /** How long into the hold it settles on where to throw, from when whoever is there can run: a star's blast is wide, so sooner than an anvil's blow. */
    public static final int STAR_LOCK = 8, ANVIL_LOCK = 14;
    /** How long the arm takes to come back in after a throw, and to go out for a catch. */
    public static final int RECOVER = 8, RAISE = 4;

    /** From its shoulder to the middle of what its hand holds, with the arm straight. */
    public static final double REACH = 34 / 16.0;
    /** Where its shoulders are, in blocks from its feet: out to the side, up and ahead, for its upper and its lower arms. */
    private static final double[] UPPER = { 13 / 16.0, 3.96, 0.13 }, LOWER = { 10.5 / 16.0, 3.12, 0.05 };
    /** The way the arm winds back to: up, and away from whom it throws at. */
    private static final double BACK_UP = 0.85, BACK_AWAY = 0.55;

    private MessCatch()
    {
    }

    /** @return whether it can spare an arm: not asleep, in the air, wedged or spinning, nor worn out while its core beams or vents */
    public static boolean catches(Action action, boolean venting)
    {
        return !venting && switch (action)
        {
            case STALKING, TWIN_CUT, HAMMER, ARBALEST -> true;
            default -> false;
        };
    }

    /** @return the arm free to catch: its second sword's, unless both swords cut, then the arbalest's, unless that is out aside, then the hammer's */
    public static Arm arm(Action action, boolean aimsAside)
    {
        if (action != Action.TWIN_CUT)
            return Arm.UPPER_LEFT;
        return aimsAside ? Arm.LOWER_RIGHT : Arm.LOWER_LEFT;
    }

    /** @return where an arm's shoulder is from the feet of a Mess facing {@code yawDegrees} */
    public static Vec3 shoulder(double yawDegrees, Arm arm)
    {
        double yaw = Math.toRadians(yawDegrees);
        double[] at = arm == Arm.UPPER_RIGHT || arm == Arm.UPPER_LEFT ? UPPER : LOWER;
        double left = arm == Arm.UPPER_LEFT || arm == Arm.LOWER_LEFT ? at[0] : -at[0];
        return new Vec3(Math.cos(yaw) * left - Math.sin(yaw) * at[2], at[1], Math.sin(yaw) * left + Math.cos(yaw) * at[2]);
    }

    /**
     * @param ticks how long the phase has run
     * @param from  the way what it catches came from, one block long
     * @param to    the way to where it throws it, one block long
     * @return which way the arm points, one block long
     */
    public static Vec3 way(Phase phase, double ticks, Vec3 from, Vec3 to)
    {
        if (phase == Phase.THROWN)
            return to;
        if (phase != Phase.HOLDING)
            return from;
        double flat = to.horizontalDistance();
        var back = flat < 1.0E-4 ? new Vec3(0, 1, 0) : new Vec3(-to.x / flat * BACK_AWAY, BACK_UP, -to.z / flat * BACK_AWAY);
        return turn(turn(from, back.normalize(), eased(ticks / WIND)), to, eased((ticks - HOLD + SWING) / SWING));
    }

    /** @return how far the arm is out of its own pose, from 0 to 1 */
    public static double out(Phase phase, double sinceRaised, double ticks)
    {
        return switch (phase)
        {
            case NONE -> 0;
            case THROWN -> 1 - eased((ticks - 2) / (RECOVER - 2));
            default -> eased(sinceRaised / RAISE);
        };
    }

    private static Vec3 turn(Vec3 from, Vec3 to, double amount)
    {
        var between = from.lerp(to, amount);
        // Straight across from one another there is no way between them but over the top
        if (between.lengthSqr() < 1.0E-3)
            return new Vec3(0, 1, 0);
        return between.normalize();
    }

    private static double eased(double f)
    {
        f = Math.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
    }
}
