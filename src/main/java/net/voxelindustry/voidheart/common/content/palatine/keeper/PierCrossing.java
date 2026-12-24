package net.voxelindustry.voidheart.common.content.palatine.keeper;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * The way a Verger goes from one pier to the next: off the first's track where it already heads toward the second, through the open air in one bend, and
 * onto the second's where that goes the same way, low enough to bar whoever would pass between them. Pure and unit tested.
 */
public final class PierCrossing
{
    private static final double SEARCH_STEP = 3;
    private static final double PIECE = 0.5;
    /** How far to either side and up and down of its middle the body must have room. */
    private static final double GIRTH = 1.6;
    private static final int    TRIED = 64;
    /** It must still have hold of both piers once it is over. */
    private static final double LONGEST = VergerBalance.LENGTH - VergerBalance.BAR_WRAP;
    // What counts against a way: each block gone round the first pier before leaving it, each block off the height wanted, and turning
    private static final double WAIT_COST = 0.12, HEIGHT_COST = 0.8, LEAVE_COST = 0.4, TURN_COST = 30;
    /** How much of the way it comes down over, and goes up again over, to lie along the floor between. */
    private static final double SAG = 0.36;
    /** How much lower it lies there than it goes round a pier. */
    private static final double SETTLE = 0.6;
    private static final double SHARPEST = Math.cos(Math.toRadians(50));

    /** Where along the first pier's track it leaves, and along the second's it joins. */
    public final double leave, join;
    private final double[][] points;
    private final double[] lengths;

    private PierCrossing(double leave, double join, double[][] points)
    {
        this.leave = leave;
        this.join = join;
        this.points = points;
        lengths = new double[points.length];
        for (int i = 1; i < points.length; i++)
            lengths[i] = lengths[i - 1] + distance(points[i - 1], points[i]);
    }

    public double length()
    {
        return lengths[lengths.length - 1];
    }

    public double[] at(double along)
    {
        if (along <= 0)
            return points[0].clone();
        for (int i = 1; i < points.length; i++)
        {
            if (along > lengths[i])
                continue;
            double t = (along - lengths[i - 1]) / Math.max(1e-9, lengths[i] - lengths[i - 1]);
            return lerp(points[i - 1], points[i], t);
        }
        return points[points.length - 1].clone();
    }

    private record Way(double leave, double join, double cost)
    {
    }

    /**
     * The best way over with nothing standing in it, or null if there is none.
     *
     * @param along  how far along the first pier's track it already is, which it only leaves further on
     * @param height how high the middle of its body should come to the second pier
     */
    public static @Nullable PierCrossing find(HallGround ground, PierTrack from, double along, PierTrack to, double height)
    {
        double[] over = PierTrack.between(new double[] { from.x(), 0, from.z() }, new double[] { to.x(), 0, to.z() });
        var joins = new ArrayList<double[]>();
        for (double join = 0; join < to.length(); join += SEARCH_STEP)
        {
            if (dot(to.heading(join), over) > SHARPEST)
                joins.add(new double[] { join, Math.abs(to.at(join)[1] - height) * HEIGHT_COST });
        }
        var ways = new ArrayList<Way>();
        for (double wait = 0; wait < from.length(); wait += SEARCH_STEP)
        {
            double leave = along + wait;
            var out = from.heading(leave);
            if (dot(out, over) <= SHARPEST)
                continue;
            var start = from.at(leave);
            for (var join : joins)
            {
                var end = to.at(join[0]);
                var straight = PierTrack.between(start, end);
                double turning = 2 - dot(out, straight) - dot(to.heading(join[0]), straight);
                ways.add(new Way(leave, join[0], wait * WAIT_COST + Math.max(0, start[1] - height) * LEAVE_COST + join[1] + turning * TURN_COST));
            }
        }
        ways.sort(Comparator.comparingDouble(Way::cost));
        for (var way : ways.subList(0, Math.min(TRIED, ways.size())))
        {
            var bend = sag(bend(from.at(way.leave), from.heading(way.leave), to.at(way.join), to.heading(way.join)), from.low(), to.low());
            var crossing = new PierCrossing(way.leave, way.join, bend);
            if (crossing.length() <= LONGEST && clear(ground, bend))
                return crossing;
        }
        return null;
    }

    private static double[][] bend(double[] start, double[] out, double[] end, double[] in)
    {
        double span = distance(start, end), pull = span * 0.35;
        var first = new double[3];
        var second = new double[3];
        for (int i = 0; i < 3; i++)
        {
            first[i] = start[i] + out[i] * pull;
            second[i] = end[i] - in[i] * pull;
        }
        int pieces = Math.max(4, (int) Math.ceil(span / PIECE));
        var points = new double[pieces + 1][];
        for (int i = 0; i <= pieces; i++)
            points[i] = bezier(start, first, second, end, (double) i / pieces);
        return points;
    }

    /** Its own weight brings the middle of it down to the floor between the two. */
    private static double[][] sag(double[][] bend, double lowFrom, double lowTo)
    {
        for (int i = 0; i < bend.length; i++)
        {
            double t = (double) i / (bend.length - 1), down = Math.min(1, Math.min(t, 1 - t) / SAG);
            down = down * down * (3 - 2 * down);
            double low = Math.max(lowFrom, lowTo) - SETTLE;
            bend[i][1] += (Math.min(bend[i][1], low) - bend[i][1]) * down;
        }
        return bend;
    }

    static boolean clear(HallGround ground, double[][] bend)
    {
        for (int i = 0; i < bend.length; i++)
        {
            var at = bend[i];
            for (double up = -GIRTH; up <= GIRTH; up += GIRTH)
            {
                for (int side = 0; side < (up == 0 ? 5 : 1); side++)
                {
                    double x = at[0] + (side == 1 ? GIRTH : side == 2 ? -GIRTH : 0), z = at[2] + (side == 3 ? GIRTH : side == 4 ? -GIRTH : 0);
                    if (ground.solid((int) Math.floor(x), (int) Math.floor(at[1] + up), (int) Math.floor(z)))
                        return false;
                }
            }
        }
        return true;
    }

    static double[] bezier(double[] a, double[] b, double[] c, double[] d, double t)
    {
        double u = 1 - t;
        var at = new double[3];
        for (int i = 0; i < 3; i++)
            at[i] = u * u * u * a[i] + 3 * u * u * t * b[i] + 3 * u * t * t * c[i] + t * t * t * d[i];
        return at;
    }

    static double[] lerp(double[] from, double[] to, double t)
    {
        return new double[] { from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t, from[2] + (to[2] - from[2]) * t };
    }

    private static double dot(double[] a, double[] b)
    {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double distance(double[] a, double[] b)
    {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }
}
