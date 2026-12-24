package net.voxelindustry.voidheart.common.content.palatine.quickening;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each of its moves is at each tick, the same for what is drawn and for what lands. Places are flat, from its middle; bearings are in degrees to the
 * right of where it faces.
 */
public final class QuickeningForms
{
    /** When the splinters' marks appear, and when the hands' do. */
    private static final int[] SPLINTERS = { 6, 22, 38 }, HANDS = { 6, 18, 30, 42 };
    /** How long after a mark what it foretells is there. */
    public static final int MARK_TICKS = 18;
    public static final double SPLINTER_RADIUS = 1.8, HAND_RADIUS = 1.6;

    // The claw
    public static final int    AIMED = 8, SLAM = 24, LIFT = 40, RAKE_FROM = 42, RAKE_TO = 54;
    public static final double SLAM_RADIUS = 3.4, RAKE_ARC = 38, RAKE_HALF = 2.6, CLAW_LEAST = 7, CLAW_MOST = 34;

    // The gale: when it blows, and how near the edge it dies away
    public static final int    GALE_FROM = 36, GALE_SOFT = 66, GALE_HARD = 80;
    private static final double GALE_WHOLE = 48, GALE_ENDS = 70;

    // The coil
    public static final int    COIL_FROM = 24, COIL_NEXT = 26;
    public static final double COIL_FAR = 40, COIL_NEAR = 4, COIL_PACE = 0.55;

    // The blade
    public static final int    SWEEP_FROM = 28, SWEEP_TICKS = 40;
    public static final double SWEEP_NEAR = 3, SWEEP_FAR = 30;

    private QuickeningForms()
    {
    }

    /** Whether marks appear at a tick of a move. */
    public static boolean marks(QuickeningMove move, int tick, boolean hard)
    {
        int[] at = move == QuickeningMove.SPLINTERS ? SPLINTERS : move == QuickeningMove.HANDS ? HANDS : new int[0];
        int count = move == QuickeningMove.HANDS && !hard ? at.length - 1 : at.length;
        for (int n = 0; n < count; n++)
        {
            if (at[n] == tick)
                return true;
        }
        return false;
    }

    /** How far the claw may reach for somebody so far off. */
    public static double reach(double far)
    {
        return Math.clamp(far, CLAW_LEAST, CLAW_MOST);
    }

    /** How far round from its mark the claw has raked, in degrees. */
    public static double raked(double tick)
    {
        double into = Math.clamp((tick - LIFT) / (RAKE_FROM - LIFT), 0, 1);
        double across = Math.clamp((tick - RAKE_FROM) / (RAKE_TO - RAKE_FROM), 0, 1);
        return -RAKE_ARC * into + 2 * RAKE_ARC * across;
    }

    public static boolean rakes(int tick)
    {
        return tick > RAKE_FROM && tick <= RAKE_TO;
    }

    /** Whether the claw goes over a bearing, measured from its mark, during a tick of its rake. */
    public static boolean rakesOver(int tick, double bearing)
    {
        return rakes(tick) && bearing > raked(tick - 1) - 4 && bearing <= raked(tick) + 4;
    }

    /** How hard the gale blows at a tick so far from its middle, 0 to 1: it comes on and dies away, and spares whoever nears the edge. */
    public static double gale(int tick, boolean hard, double far)
    {
        int until = hard ? GALE_HARD : GALE_SOFT;
        double on = Math.clamp((tick - GALE_FROM) / 6.0, 0, 1) * Math.clamp((until - tick) / 6.0, 0, 1);
        return on * Math.clamp((GALE_ENDS - far) / (GALE_ENDS - GALE_WHOLE), 0, 1);
    }

    /** How far out each ring of the coil lies at a tick, none once it has closed. */
    public static List<Double> coils(double tick, boolean hard)
    {
        var rings = new ArrayList<Double>();
        for (int n = 0; n < (hard ? 2 : 1); n++)
        {
            double far = COIL_FAR - (tick - COIL_FROM - n * COIL_NEXT) * COIL_PACE;
            if (far <= COIL_FAR && far > COIL_NEAR)
                rings.add(far);
        }
        return rings;
    }

    /** Whether a ring passes a distance during a tick. */
    public static boolean coils(int tick, boolean hard, double far)
    {
        for (double ring : coils(tick, hard))
        {
            if (far >= ring - 0.35 && far < ring + COIL_PACE + 0.35)
                return true;
        }
        return false;
    }

    /** How far round the blade has gone, in degrees. */
    public static double swept(double tick)
    {
        return 360 * Math.clamp((tick - SWEEP_FROM) / SWEEP_TICKS, 0, 1);
    }

    /** Whether a blade goes over a bearing, measured from where the first starts, during a tick. */
    public static boolean sweeps(int tick, boolean hard, double bearing)
    {
        if (tick <= SWEEP_FROM || tick > SWEEP_FROM + SWEEP_TICKS)
            return false;
        double from = swept(tick - 1), to = swept(tick);
        for (int blade = 0; blade < (hard ? 2 : 1); blade++)
        {
            double at = ((bearing - blade * 180) % 360 + 360) % 360;
            // Swept once round, so the last of the turn ends where it began
            if (at >= from && at < to)
                return true;
        }
        return false;
    }

    /** Where marks fall round somebody: offsets from where they stand, the first on them. */
    public static List<double[]> scatter(long seed, int count, double spread)
    {
        var random = new java.util.Random(seed);
        var marks = new ArrayList<double[]>();
        marks.add(new double[] { 0, 0 });
        double turn = random.nextDouble() * Math.PI * 2;
        for (int n = 1; n < count; n++)
        {
            double angle = turn + Math.PI * 2 * n / (count - 1), out = spread * (0.8 + random.nextDouble() * 0.5);
            marks.add(new double[] { Math.cos(angle) * out, Math.sin(angle) * out });
        }
        return marks;
    }

    /** The move after another: never the same twice over, crystal again every third, else one of what its limbs give it. */
    public static QuickeningMove next(QuickeningGrowth growth, QuickeningMove last, int done, java.util.random.RandomGenerator random)
    {
        var able = new ArrayList<QuickeningMove>();
        for (var part : QuickPart.values())
        {
            if (growth.state(part) != QuickPart.State.ABSENT && part.move() != last)
                able.add(part.move());
        }
        if (able.isEmpty() || done % 3 == 0 && last != QuickeningMove.SPLINTERS)
            return QuickeningMove.SPLINTERS;
        return able.get(random.nextInt(able.size()));
    }
}
