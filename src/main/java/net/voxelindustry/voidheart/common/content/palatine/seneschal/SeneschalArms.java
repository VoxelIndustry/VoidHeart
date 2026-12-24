package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import net.voxelindustry.voidheart.common.content.palatine.keeper.LimbBend;

/**
 * Where the High Seneschal's arms are while it wears a statue: each one's shoulder, elbow and wrist at a tick of what it does, in the statue's own frame, so that
 * the arm drawn and the one that strikes agree. Sides are 1 and -1, the first toward the processional's high end. Pure and unit tested.
 */
public final class SeneschalArms
{
    /** What an arm does. Every one of those that end by themselves starts and ends as it rests. */
    public enum Act
    {
        REST(0),
        SLAM(SLAM_RISE + SLAM_FALL + SLAM_LIE + SLAM_BACK),
        SWEEP(SWEEP_SET + SWEEP_DRAW + SWEEP_BACK),
        CLAP(CLAP_SET + CLAP_SHUT + CLAP_HELD + CLAP_BACK),
        PLUCK(PLUCK_GO + PLUCK_GRIP + PLUCK_BACK),
        /** Its hand held up, palm out, until it is let down. */
        RAISE(0), LOWER(RAISE_TICKS),
        /** Laid down along the floor as a stair, there as blocks, and taken up again. */
        LAY(LAY_TICKS), LAID(0), LIFT(LAY_TICKS),
        /** Folded before the chest as a shelf, there as blocks, and unfolded. */
        FOLD(LAY_TICKS), SHELF(0), UNFOLD(LAY_TICKS),
        /** Fallen limp, for good. */
        LIMP(0);

        /** How long it takes, 0 for as long as it is held. */
        public final int ticks;

        Act(int ticks)
        {
            this.ticks = ticks;
        }
    }

    public static final int SLAM_RISE = 32, SLAM_FALL = 4, SLAM_LIE = 36, SLAM_BACK = 22;
    public static final int SWEEP_SET = 34, SWEEP_DRAW = 28, SWEEP_BACK = 26;
    public static final int CLAP_SET = 30, CLAP_SHUT = 6, CLAP_HELD = 14, CLAP_BACK = 24;
    public static final int PLUCK_GO = 30, PLUCK_GRIP = 8, PLUCK_BACK = 24;
    public static final int RAISE_TICKS = 18, LAY_TICKS = 28, LIMP_TICKS = 26;

    private static final double SHOULDER_U = 9.5, SHOULDER_C = 9.5, SHOULDER_Y = 70;
    private static final double UPPER = 36, FORE = 38;
    /** How high over the floor its wrist is with its hand laid flat. */
    public static final double FLAT = 1.7;
    private static final double RAISED = 46, HELD_UP = 72;

    /**
     * An arm: three joints, {u, c, y} each, and how far its hand is tipped up from level, in radians.
     */
    public record Pose(double[] shoulder, double[] elbow, double[] wrist, double tip)
    {
        /** The way its fingers point over the floor, {u, c}. */
        public double[] way()
        {
            double u = wrist[0] - elbow[0], c = wrist[1] - elbow[1];
            double far = Math.hypot(u, c);
            return far < 0.5 ? new double[] { 0, 1 } : new double[] { u / far, c / far };
        }
    }

    private SeneschalArms()
    {
    }

    private static double[] rest(int side)
    {
        return new double[] { side * 13, 21, 40 };
    }

    private static double ease(double t)
    {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double[] lerp(double[] from, double[] to, double t)
    {
        return new double[] { from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t, from[2] + (to[2] - from[2]) * t };
    }

    /** Where its elbow lies for a wrist: bent up and outward, or straight, drawn out past its length, where that is too far off. */
    private static Pose bent(int side, double[] wrist, double tip)
    {
        double[] shoulder = { side * SHOULDER_U, SHOULDER_C, SHOULDER_Y };
        double u = wrist[0] - shoulder[0], c = wrist[1] - shoulder[1];
        double reach = Math.max(1e-4, Math.hypot(u, c)), drop = SHOULDER_Y - wrist[2];
        double far = Math.hypot(reach, drop);
        double stretch = Math.max(1, far / ((UPPER + FORE) * 0.985));
        var bend = LimbBend.of(reach, drop, UPPER * stretch, FORE * stretch);
        double[] elbow = { shoulder[0] + u / reach * bend.out(), shoulder[1] + c / reach * bend.out(), SHOULDER_Y + bend.up() };
        return new Pose(shoulder, elbow, wrist, tip);
    }

    private static Pose mix(Pose from, Pose to, double t)
    {
        return new Pose(from.shoulder(), lerp(from.elbow(), to.elbow(), t), lerp(from.wrist(), to.wrist(), t), from.tip() + (to.tip() - from.tip()) * t);
    }

    /** Where its elbow rests on the chest's side of the stair and the shelf, clear of whoever climbs them. */
    private static double[] propped(int side)
    {
        return new double[] { side * (ArmRamp.SHELF_HALF + 4), 15.5, ArmRamp.SHELF - 1.5 };
    }

    /** Laid down as a stair, its hand on the floor past the last tread. */
    private static Pose laid(int side)
    {
        double lane = ArmRamp.LANE + ArmRamp.WIDE / 2.0;
        return new Pose(new double[] { side * SHOULDER_U, SHOULDER_C, SHOULDER_Y }, propped(side),
                new double[] { side * (ArmRamp.FAR + 0.5), lane, FLAT }, 0);
    }

    /** Folded across the chest as a shelf. */
    private static Pose shelf(int side)
    {
        double out = (ArmRamp.SHELF_FROM + ArmRamp.LANE + ArmRamp.WIDE) / 2.0;
        return new Pose(new double[] { side * SHOULDER_U, SHOULDER_C, SHOULDER_Y }, propped(side),
                new double[] { -side * (ArmRamp.SHELF_HALF - 4), out, ArmRamp.SHELF - 1 }, 0);
    }

    /** An arm {@code tick} ticks into what it does at a place, {@code aim} as {u, c, y}. */
    public static Pose pose(Act act, int side, double[] aim, double tick)
    {
        double[] rest = rest(side);
        var resting = bent(side, rest, -0.5);
        return switch (act)
        {
            case REST -> resting;
            case SLAM ->
            {
                double[] over = { aim[0], aim[1], RAISED }, down = { aim[0], aim[1], aim[2] + FLAT };
                if (tick < SLAM_RISE)
                    yield bent(side, lerp(rest, over, ease(tick / (SLAM_RISE - 6))), 0.7 * ease(tick / 12) - 0.5 * (1 - ease(tick / 12)));
                double fall = Math.min(1, (tick - SLAM_RISE) / SLAM_FALL);
                if (tick < SLAM_RISE + SLAM_FALL + SLAM_LIE)
                    yield bent(side, lerp(over, down, fall * fall), 0.7 * (1 - fall));
                yield back(side, down, tick - SLAM_RISE - SLAM_FALL - SLAM_LIE, SLAM_BACK);
            }
            case SWEEP ->
            {
                double[] from = { side * SeneschalBalance.SWEEP_FAR, aim[1], aim[2] + FLAT }, to = { -side * SeneschalBalance.SWEEP_FAR, aim[1], aim[2] + FLAT };
                if (tick < SWEEP_SET)
                    yield bent(side, arc(rest, from, ease(tick / (SWEEP_SET - 10)), 14), -0.5 * (1 - ease(tick / 20)));
                if (tick < SWEEP_SET + SWEEP_DRAW)
                    yield bent(side, lerp(from, to, sweep(tick)), 0);
                yield back(side, to, tick - SWEEP_SET - SWEEP_DRAW, SWEEP_BACK);
            }
            case CLAP ->
            {
                double[] from = { aim[0] + side * SeneschalBalance.CLAP_FAR, aim[1], aim[2] + 3 }, to = { aim[0] + side * 1.6, aim[1], aim[2] + 3 };
                if (tick < CLAP_SET)
                    yield bent(side, arc(rest, from, ease(tick / (CLAP_SET - 8)), 14), 0.9 * ease(tick / 20));
                double shut = Math.min(1, (tick - CLAP_SET) / CLAP_SHUT);
                if (tick < CLAP_SET + CLAP_SHUT + CLAP_HELD)
                    yield bent(side, lerp(from, to, shut * shut), 0.9);
                yield back(side, to, tick - CLAP_SET - CLAP_SHUT - CLAP_HELD, CLAP_BACK);
            }
            case PLUCK ->
            {
                double[] at = { aim[0], aim[1], Math.max(aim[2], FLAT) };
                if (tick < PLUCK_GO + PLUCK_GRIP)
                    yield bent(side, lerp(rest, at, ease(tick / PLUCK_GO)), 0.8 * ease(tick / PLUCK_GO));
                yield back(side, at, tick - PLUCK_GO - PLUCK_GRIP, PLUCK_BACK);
            }
            case RAISE -> raised(side, resting, ease(tick / RAISE_TICKS));
            case LOWER -> raised(side, resting, 1 - ease(tick / RAISE_TICKS));
            case LAY -> mix(resting, laid(side), ease(tick / LAY_TICKS));
            case LAID -> laid(side);
            case LIFT -> mix(resting, laid(side), 1 - ease(tick / LAY_TICKS));
            case FOLD -> mix(resting, shelf(side), ease(tick / LAY_TICKS));
            case SHELF -> shelf(side);
            case UNFOLD -> mix(resting, shelf(side), 1 - ease(tick / LAY_TICKS));
            case LIMP ->
            {
                double fall = Math.min(1, tick / LIMP_TICKS);
                yield bent(side, arc(rest, new double[] { side * 17, 30, FLAT }, fall * fall, 6), -0.5 * (1 - fall));
            }
        };
    }

    private static Pose raised(int side, Pose resting, double t)
    {
        return mix(resting, bent(side, new double[] { side * 15, 27, HELD_UP }, 1.45), t);
    }

    private static Pose back(int side, double[] from, double tick, double ticks)
    {
        double t = ease(tick / ticks);
        return bent(side, arc(from, rest(side), t, 8), -0.5 * t);
    }

    /** From one place to another, lifted over what lies between them. */
    private static double[] arc(double[] from, double[] to, double t, double lift)
    {
        double[] at = lerp(from, to, t);
        at[2] += Math.sin(t * Math.PI) * lift;
        return at;
    }

    /** How far along its way across the floor a sweeping hand is, 0 to 1. */
    static double sweep(double tick)
    {
        double t = Math.clamp((tick - SWEEP_SET) / SWEEP_DRAW, 0, 1);
        // It gathers speed, then keeps it
        return t < 0.3 ? t * t / 0.51 : (t - 0.15) / 0.85;
    }

    /** Whether a hand lies on the floor, there to be struck. */
    public static boolean lies(Act act, double tick)
    {
        return act == Act.SLAM && tick >= SLAM_RISE + SLAM_FALL && tick < SLAM_RISE + SLAM_FALL + SLAM_LIE
                || act == Act.CLAP && tick >= CLAP_SET + CLAP_SHUT && tick < CLAP_SET + CLAP_SHUT + CLAP_HELD || act == Act.LAID;
    }
}
