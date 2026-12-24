package net.voxelindustry.voidheart.common.content.abysswell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The maze a well's mirror draws while it searches, the way a light takes through it and the astras it leaves on it: all from the search's seed alone,
 * so every client draws the same. Pure, so it is unit tested.
 * <p>
 * Cells and the walls between them lie on one grid of {@link #GRID} pixels a side, cells at odd places. The light sets out from the bottom edge and
 * comes out at the top. It walks the one way through, but at some forks takes the wrong one first, as far as its end or {@link #WRONG} pixels, and
 * starts again from the fork. Its pace stutters. Astras stand on the way through, the first where it starts and the last where it ends, far enough from
 * one another and joined by lines that never cross, so they read as a constellation.
 */
public final class WellMaze
{
    public static final int CELLS = 19;
    public static final int GRID  = 2 * CELLS + 1;
    /** The share of the search the walls take to grow, and the share the light then comes out at. */
    public static final float GROWN = 0.2F;
    public static final float DONE  = 0.985F;

    public static final int LEAST_ASTRAS = 7;
    public static final int MOST_ASTRAS  = 9;
    /** How near two astras may stand, in pixels, and how much of the search passes between two at least and at most. */
    static final int   ASTRA_APART = 8;
    static final float ASTRA_SOON  = 0.06F;
    static final float ASTRA_LATE  = 0.2F;
    /** How far the light goes the wrong way at most, in pixels, and how much of the forks it takes wrong. */
    private static final int   WRONG       = 14;
    private static final float WRONG_SHARE = 0.75F;
    private static final int   LEAST_WRONG = 3;
    /** The way through is this long at least, in pixels, so it winds. */
    private static final int   LEAST_WAY   = 110;
    /** How far across the mirror a constellation reaches at least, in pixels. */
    static final int           LEAST_SPAN  = 22;
    /** How many places the walls grow from. */
    private static final int   ROOTS       = 7;
    /** How much slower the light's slowest step is than its quickest. */
    private static final double STUTTER    = 3.5;
    private static final int   TRIES       = 4000;

    private static final int[] STEP_X = { 0, 1, 0, -1 };
    private static final int[] STEP_Y = { 1, 0, -1, 0 };

    /**
     * One step of the light.
     *
     * @param at    the pixel it stands on, {@code x + y * GRID}, y up from the bottom
     * @param when  the share of the search it comes there at
     * @param wrong whether it is a wrong turn, which dims once left
     * @param left  the share of the search it is given up at, for a wrong turn
     */
    public record Step(int at, float when, boolean wrong, float left)
    {
        public int x()
        {
            return at % GRID;
        }

        public int y()
        {
            return at / GRID;
        }
    }

    /** An astra on the way: its pixel and the share of the search it kindles at. */
    public record Astra(int x, int y, float when)
    {
    }

    /** Whether each pixel is open, by {@code x + y * GRID}. */
    private final boolean[] open = new boolean[GRID * GRID];
    /** The share of the search each wall pixel has grown at. */
    private final float[]   grown = new float[GRID * GRID];
    private final List<Step>  steps;
    private final List<Astra> astras;

    private WellMaze(SplittableRandom random, List<Step> steps, List<Astra> astras, boolean[] open)
    {
        System.arraycopy(open, 0, this.open, 0, open.length);
        this.steps = List.copyOf(steps);
        this.astras = List.copyOf(astras);
        grow(random);
    }

    /** The maze of a search. */
    public static WellMaze of(long seed)
    {
        var random = new SplittableRandom(seed);
        for (int attempt = 0; attempt < TRIES; attempt++)
        {
            var open = carve(random);
            int entry = 2 * (2 + random.nextInt(CELLS - 4)) + 1;
            int exit = 2 * (2 + random.nextInt(CELLS - 4)) + 1;
            open[entry] = true;
            open[exit + (GRID - 1) * GRID] = true;
            var way = way(open, entry, exit + (GRID - 1) * GRID);
            if (way.length < LEAST_WAY)
                continue;
            var steps = walk(random, open, way);
            if (steps.stream().filter(Step::wrong).mapToDouble(Step::left).distinct().count() < LEAST_WRONG)
                continue;
            var astras = astras(random, steps);
            if (astras != null && spans(astras))
                return new WellMaze(random, steps, astras, open);
        }
        throw new IllegalStateException("No maze with a constellation from " + seed);
    }

    /** A maze whose every cell is joined to every other one way, carved by a walk that turns back when stuck, so its ways wind. */
    private static boolean[] carve(SplittableRandom random)
    {
        var open = new boolean[GRID * GRID];
        var trail = new ArrayDeque<int[]>();
        int[] at = { random.nextInt(CELLS), random.nextInt(CELLS) };
        open[2 * at[0] + 1 + (2 * at[1] + 1) * GRID] = true;
        trail.push(at);
        while (!trail.isEmpty())
        {
            at = trail.peek();
            int from = random.nextInt(4);
            boolean moved = false;
            for (int turn = 0; turn < 4 && !moved; turn++)
            {
                int side = from + turn & 3;
                int x = at[0] + STEP_X[side];
                int y = at[1] + STEP_Y[side];
                if (x < 0 || y < 0 || x >= CELLS || y >= CELLS || open[2 * x + 1 + (2 * y + 1) * GRID])
                    continue;
                open[2 * x + 1 + (2 * y + 1) * GRID] = true;
                open[at[0] + x + 1 + (at[1] + y + 1) * GRID] = true;
                trail.push(new int[] { x, y });
                moved = true;
            }
            if (!moved)
                trail.pop();
        }
        return open;
    }

    /** Whether a constellation reaches across the mirror rather than keeping to one side of it. */
    private static boolean spans(List<Astra> astras)
    {
        int left = GRID, right = 0;
        for (var astra : astras)
        {
            left = Math.min(left, astra.x());
            right = Math.max(right, astra.x());
        }
        return right - left >= LEAST_SPAN;
    }

    private static int step(int at, int side)
    {
        int x = at % GRID + STEP_X[side];
        int y = at / GRID + STEP_Y[side];
        return x < 0 || y < 0 || x >= GRID || y >= GRID ? -1 : x + y * GRID;
    }

    /** The one way from a pixel to another. */
    private static int[] way(boolean[] open, int from, int to)
    {
        var before = new int[GRID * GRID];
        Arrays.fill(before, -1);
        before[to] = to;
        var queue = new ArrayDeque<Integer>();
        queue.add(to);
        while (!queue.isEmpty() && before[from] < 0)
        {
            int at = queue.poll();
            for (int side = 0; side < 4; side++)
            {
                int next = step(at, side);
                if (next < 0 || !open[next] || before[next] >= 0)
                    continue;
                before[next] = at;
                queue.add(next);
            }
        }
        var way = new ArrayList<Integer>();
        for (int at = from; ; at = before[at])
        {
            way.add(at);
            if (at == to)
                break;
        }
        return way.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Step> walk(SplittableRandom random, boolean[] open, int[] way)
    {
        var on = new boolean[GRID * GRID];
        for (int at : way)
            on[at] = true;
        // First where it goes, each wrong turn after the fork it is taken at, then when
        var places = new ArrayList<int[]>();
        int turns = 0;
        for (int at : way)
        {
            places.add(new int[] { at, 0 });
            for (int side = 0; side < 4; side++)
            {
                int next = step(at, side);
                if (next < 0 || !open[next] || on[next] || random.nextDouble() >= WRONG_SHARE)
                    continue;
                turns++;
                int was = at;
                for (int gone = 0; gone < WRONG && next >= 0; gone++)
                {
                    places.add(new int[] { next, turns });
                    int here = next;
                    next = -1;
                    int from = random.nextInt(4);
                    for (int turn = 0; turn < 4; turn++)
                    {
                        int further = step(here, from + turn & 3);
                        if (further >= 0 && further != was && open[further])
                        {
                            next = further;
                            break;
                        }
                    }
                    was = here;
                }
            }
        }
        // Its pace swells and slackens over a dozen steps or so rather than from one to the next
        var when = new double[places.size()];
        double total = 0;
        double pace = 1, wanted = 1;
        for (int index = 0; index < when.length; index++)
        {
            if (index % 9 == 0)
                wanted = 1 + random.nextDouble() * (STUTTER - 1);
            pace += (wanted - pace) * 0.3;
            when[index] = total;
            total += pace;
        }
        double last = when[when.length - 1];
        var left = new float[turns + 1];
        for (int index = 0; index < when.length; index++)
        {
            when[index] = GROWN + (DONE - GROWN) * when[index] / last;
            left[places.get(index)[1]] = (float) when[index];
        }
        var steps = new ArrayList<Step>();
        for (int index = 0; index < when.length; index++)
        {
            int turn = places.get(index)[1];
            steps.add(new Step(places.get(index)[0], (float) when[index], turn > 0, turn > 0 ? left[turn] : 1));
        }
        return steps;
    }

    /** Astras along the way through, or null if this one takes none well. */
    private static List<Astra> astras(SplittableRandom random, List<Step> steps)
    {
        var way = steps.stream().filter(step -> !step.wrong()).toList();
        var astras = new ArrayList<Astra>();
        astras.add(astra(way.getFirst()));
        int count = LEAST_ASTRAS + random.nextInt(MOST_ASTRAS - LEAST_ASTRAS + 1);
        var last = astra(way.getLast());
        for (int next = 1; next < count - 1; next++)
        {
            var before = astras.getLast();
            // Spread evenly over what is left, somewhat early or late
            double each = (last.when() - before.when()) / (count - next);
            double wanted = before.when() + each * (0.75 + 0.5 * random.nextDouble());
            Astra best = null;
            for (var step : way)
            {
                if (step.when() < before.when() + ASTRA_SOON || step.when() > last.when() - ASTRA_SOON * (count - 1 - next))
                    continue;
                var candidate = astra(step);
                if (fits(astras, candidate) && (best == null || Math.abs(candidate.when() - wanted) < Math.abs(best.when() - wanted)))
                    best = candidate;
            }
            if (best == null || best.when() - before.when() > ASTRA_LATE)
                return null;
            astras.add(best);
        }
        if (last.when() - astras.getLast().when() > ASTRA_LATE || !fits(astras, last))
            return null;
        astras.add(last);
        return astras;
    }

    /** An astra at a step, drawn in from the edge so its halo has room. */
    private static Astra astra(Step step)
    {
        return new Astra(step.x(), Math.clamp(step.y(), 2, GRID - 3), step.when());
    }

    private static boolean fits(List<Astra> astras, Astra next)
    {
        for (var other : astras)
        {
            if (Math.hypot(other.x() - next.x(), other.y() - next.y()) < ASTRA_APART)
                return false;
        }
        var from = astras.getLast();
        for (int index = 0; index + 1 < astras.size(); index++)
        {
            var a = astras.get(index);
            var b = astras.get(index + 1);
            if (b != from && crosses(a, b, from, next))
                return false;
            // Nor passing over another astra, nor laying the line over one
            if (near(from, next, a) || b != from && near(from, next, b) || near(a, b, next))
                return false;
        }
        return true;
    }

    static boolean crosses(Astra a, Astra b, Astra c, Astra d)
    {
        return side(a, b, c) * side(a, b, d) <= 0 && side(c, d, a) * side(c, d, b) <= 0;
    }

    private static int side(Astra a, Astra b, Astra p)
    {
        return Integer.signum((b.x() - a.x()) * (p.y() - a.y()) - (b.y() - a.y()) * (p.x() - a.x()));
    }

    /** Whether a line between two astras passes within three pixels of a third. */
    private static boolean near(Astra a, Astra b, Astra p)
    {
        return distance(a.x(), a.y(), b.x(), b.y(), p.x(), p.y()) < 3;
    }

    /** How far a point lies from a line between two others. */
    static double distance(double ax, double ay, double bx, double by, double px, double py)
    {
        double dx = bx - ax, dy = by - ay;
        double along = Math.clamp(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy), 0, 1);
        return Math.hypot(px - ax - along * dx, py - ay - along * dy);
    }

    /** The walls creep out from a few of their own pixels and meet, along the walls alone. */
    private void grow(SplittableRandom random)
    {
        var far = new double[GRID * GRID];
        Arrays.fill(far, -1);
        var queue = new java.util.PriorityQueue<double[]>((a, b) -> Double.compare(a[1], b[1]));
        while (queue.size() < ROOTS)
        {
            int at = random.nextInt(GRID * GRID);
            if (!open[at])
                queue.add(new double[] { at, random.nextDouble() * 12 });
        }
        double last = 1;
        // A wall no root reaches, cut off by the maze's two mouths, takes a root of its own
        for (int rest = 0; ; rest++)
        {
            while (!queue.isEmpty())
            {
                var next = queue.poll();
                int at = (int) next[0];
                if (far[at] >= 0)
                    continue;
                far[at] = next[1];
                last = Math.max(last, next[1]);
                for (int side = 0; side < 4; side++)
                {
                    int beside = step(at, side);
                    if (beside >= 0 && !open[beside] && far[beside] < 0)
                        queue.add(new double[] { beside, next[1] + 0.6 + random.nextDouble() * 1.4 });
                }
            }
            while (rest < far.length && (open[rest] || far[rest] >= 0))
                rest++;
            if (rest == far.length)
                break;
            queue.add(new double[] { rest, random.nextDouble() * last / 2 });
        }
        for (int at = 0; at < far.length; at++)
            grown[at] = open[at] ? 2 : (float) (GROWN * (0.05 + 0.95 * far[at] / last));
    }

    public boolean open(int x, int y)
    {
        return open[x + y * GRID];
    }

    /** The share of the search a wall pixel has grown at, over 1 for an open one. */
    public float grown(int x, int y)
    {
        return grown[x + y * GRID];
    }

    /** Every step of the light, in the order it takes them. */
    public List<Step> steps()
    {
        return steps;
    }

    /** The astras it leaves, in the order they kindle. */
    public List<Astra> astras()
    {
        return astras;
    }

    /** How many astras burn at a share of the search. */
    public int lit(float share)
    {
        int lit = 0;
        while (lit < astras.size() && astras.get(lit).when() <= share)
            lit++;
        return lit;
    }
}
