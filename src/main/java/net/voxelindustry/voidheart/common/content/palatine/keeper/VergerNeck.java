package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * How the front of a Verger leaves the pier it is coiled on to reach for something, the rest of it staying where it lies. Everything between lying coiled
 * and reaching goes round the pier rather than through it. Pure and unit tested.
 */
public final class VergerNeck
{
    private static final int    PIECES = 32;
    private static final double PULL = 0.35;
    private static final double NEAREST = VergerBalance.COIL - 0.5;

    private VergerNeck()
    {
    }

    /**
     * How many joints must leave the pier for the first of them to come to a place, from the last joint still holding, which must lie on that side of the
     * pier, or 0 if none can.
     */
    public static int reach(double[][] joints, double x, double z, double[] goal, int most)
    {
        double toward = Math.atan2(goal[2] - z, goal[0] - x);
        for (int holding = 3; holding <= most; holding++)
        {
            var joint = joints[holding];
            if (Math.hypot(joint[0] - x, joint[2] - z) > VergerBalance.COIL + 0.5)
                continue;
            if (Math.abs(turn(Math.atan2(joint[2] - z, joint[0] - x), toward)) < Math.toRadians(75)
                    && reaches(joint, holding, goal))
                return holding;
        }
        return 0;
    }

    /** Whether the joints ahead of one still holding are long enough together to bring the first of them to a place. */
    static boolean reaches(double[] joint, int holding, double[] goal)
    {
        return PierCrossing.distance(joint, goal) < holding * VergerBalance.SPACING * 0.97;
    }

    /** The way the front of it lies once it has come to a place, from there back to the joint still holding. */
    public static double[][] curve(double[][] joints, int holding, double[] goal, double[] facing)
    {
        var from = joints[holding];
        var out = PierTrack.between(from, joints[holding - 1]);
        double span = PierCrossing.distance(from, goal), pull = span * PULL;
        var first = new double[3];
        var second = new double[3];
        for (int i = 0; i < 3; i++)
        {
            first[i] = from[i] + out[i] * pull;
            second[i] = goal[i] - facing[i] * pull;
        }
        var points = new double[PIECES + 1][];
        for (int i = 0; i <= PIECES; i++)
            points[i] = PierCrossing.bezier(goal, second, first, from, (double) i / PIECES);
        return points;
    }

    /**
     * Moves the joints ahead of the one still holding off the pier and onto the curve they reach along, the joints evenly spread over it.
     *
     * @param out how far they have come of the way, 0 still coiled to 1 there
     */
    public static void lay(double[][] joints, int holding, double x, double z, double[][] curve, double out)
    {
        if (out <= 0)
            return;
        var lengths = new double[curve.length];
        for (int i = 1; i < curve.length; i++)
            lengths[i] = lengths[i - 1] + PierCrossing.distance(curve[i - 1], curve[i]);
        double whole = lengths[lengths.length - 1];
        double held = angle(joints[holding], x, z), coiled = held, reaching = held;
        double lastCoiled = held, lastReaching = held;
        for (int i = holding - 1; i >= 0; i--)
        {
            var to = along(curve, lengths, whole * i / holding);
            // Each joint's bearing is followed on from the one behind it, so that a coil more than half way round unwinds the way it was wound
            coiled += turn(lastCoiled, angle(joints[i], x, z));
            reaching += turn(lastReaching, angle(to, x, z));
            lastCoiled = angle(joints[i], x, z);
            lastReaching = angle(to, x, z);
            double bearing = coiled + (reaching - coiled) * out;
            double lies = Math.hypot(joints[i][0] - x, joints[i][2] - z), goes = Math.hypot(to[0] - x, to[2] - z);
            // Where its way leaves the coil aslant it would cut the pier's corner
            double off = Math.max(NEAREST, lies + (goes - lies) * out);
            joints[i] = new double[] { x + Math.cos(bearing) * off, joints[i][1] + (to[1] - joints[i][1]) * out, z + Math.sin(bearing) * off };
        }
    }

    private static double[] along(double[][] curve, double[] lengths, double at)
    {
        for (int i = 1; i < curve.length; i++)
        {
            if (at <= lengths[i])
                return PierCrossing.lerp(curve[i - 1], curve[i], (at - lengths[i - 1]) / Math.max(1e-9, lengths[i] - lengths[i - 1]));
        }
        return curve[curve.length - 1];
    }

    private static double angle(double[] at, double x, double z)
    {
        return Math.atan2(at[2] - z, at[0] - x);
    }

    /** The turn from one bearing to another, the short way. */
    static double turn(double from, double to)
    {
        double turn = (to - from) % (Math.PI * 2);
        return turn > Math.PI ? turn - Math.PI * 2 : turn < -Math.PI ? turn + Math.PI * 2 : turn;
    }
}
