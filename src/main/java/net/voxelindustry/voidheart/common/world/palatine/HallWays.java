package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;

/**
 * The ways through a hall's interior, worked out before anything is laid. Along lines through the hall, each way runs from the edge of one floor to
 * the edge of another: a bridge over the gap between two floors at one level, or a flight climbing from one floor, coming out head on onto the edge
 * of a higher one or onto a landing that runs on to it. Ways grow out at random from the hall's own floor, each reaching a floor not yet joined,
 * ways leading only to waypoints no one needs are pruned away if asked, and then some more are drawn between floors already joined, so the ways
 * loop.
 */
final class HallWays
{
    static final int WIDTH = VolumePlan.FLIGHT_WIDTH;
    static final int HEADROOM = 3;
    private static final long EXTRA_SALT = 0x6578747261576179L;
    /** How many throws the ways are drawn from before the best is kept. */
    private static final int ATTEMPTS = 6;

    /** What a hall's interior offers its ways. */
    interface Floors
    {
        int levels();

        /** The feet height on a level. */
        int y(int level);

        /** The floor under every column of the strip at this level and place along a line, or -1. */
        int node(int level, int axis, int u, int strip);

        /** Whether nothing stands in the box: no solid, no other space, no cut, and no floor but those of the level ignored, -1 for none. */
        boolean clear(int x0, int y0, int z0, int x1, int y1, int z1, int ignored);
    }

    /** A line ways run along, across a strip from {@code strip}, from {@code u0} to {@code u1}. */
    record Line(int axis, int strip, int u0, int u1)
    {
    }

    /** How ways are drawn: the most a flight climbs and a deck spans, how deep the arch under a bridge hangs, and how often each is drawn. */
    record Rules(int maxRise, int maxSpan, int underBridge, double bridgeWeight, double extraShare, double extraChance, boolean prune)
    {
    }

    /**
     * A way along a line, from floor {@code a} at the step before {@code foot} to floor {@code b} at the step past its end, the way {@code sense}
     * says: {@code rise} treads climbing from {@code y0}, then a deck of {@code length} blocks at the top; a bridge is a deck alone, an arch
     * {@code under} it.
     */
    record Walk(int axis, int strip, int foot, int sense, int y0, int rise, int length, int a, int b, int under)
    {
        boolean bridge()
        {
            return rise == 0;
        }

        int steps()
        {
            return rise + length;
        }

        /** The last tread's place along the line. */
        int top()
        {
            return foot + sense * (rise - 1);
        }

        /** Where the deck past the treads starts and ends along the line. */
        int deck0()
        {
            return Math.min(foot + sense * rise, foot + sense * (steps() - 1));
        }

        int deck1()
        {
            return Math.max(foot + sense * rise, foot + sense * (steps() - 1));
        }

        int highY()
        {
            return y0 + rise;
        }

        /** The room step {@code t} takes, the step before its foot and the one past its end counted, from the deck under it to the headroom over it. */
        int[] step(int t)
        {
            int along = foot + sense * t;
            int bottom;
            int top;
            if (t < 0)
            {
                bottom = y0 - 1;
                top = y0 + HEADROOM;
            }
            else if (t < rise)
            {
                bottom = y0 + t - 1;
                top = y0 + t + HEADROOM;
            }
            else if (t < steps())
            {
                bottom = highY() - DECK - (bridge() ? under : 0);
                top = highY() + HEADROOM;
            }
            else
            {
                bottom = highY() - 1;
                top = highY() + HEADROOM;
            }
            return box(along, along, bottom, top);
        }

        private int[] box(int u0, int u1, int bottom, int top)
        {
            return axis == X ? new int[] { u0, bottom, strip, u1, top, strip + WIDTH - 1 } : new int[] { strip, bottom, u0, strip + WIDTH - 1, top, u1 };
        }

        int[] bounds()
        {
            int u0 = Math.min(foot - sense, foot + sense * steps());
            int u1 = Math.max(foot - sense, foot + sense * steps());
            int bottom = bridge() ? y0 - DECK - under : y0 - 1;
            return box(u0, u1, bottom, highY() + HEADROOM);
        }

        /** The room it takes, as boxes. */
        List<int[]> room()
        {
            var boxes = new ArrayList<int[]>();
            for (int t = -1; t <= steps(); t++)
                boxes.add(step(t));
            return boxes;
        }

        VolumePlan.Way way()
        {
            return new VolumePlan.Way(axis, strip, foot, sense);
        }
    }

    /** The ways kept, and the floors joined to the hall's own. */
    record Result(List<Walk> walks, BitSet joined)
    {
    }

    private record Drawn(Walk walk, double weight)
    {
    }

    private HallWays()
    {
    }

    /**
     * Draws the ways a few times over, each time from another throw, and keeps the first that joins every floor needed, or failing that the one joining
     * most of the vital floors, then most of those needed.
     */
    static Result plan(Floors floors, List<Line> lines, int nodes, int floorNode, BitSet required, BitSet vital, long salt, Rules rules)
    {
        var drawn = new ArrayList<Drawn>();
        for (var line : lines)
            candidates(floors, line, rules, drawn);
        Result best = null;
        int bestVital = -1;
        int bestRequired = -1;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++)
        {
            var result = attempt(drawn, nodes, floorNode, required, PalatineRandom.hash(salt, attempt), rules);
            int v = joinedOf(result.joined(), vital);
            int r = joinedOf(result.joined(), required);
            if (v > bestVital || v == bestVital && r > bestRequired)
            {
                best = result;
                bestVital = v;
                bestRequired = r;
            }
            if (v == vital.cardinality() && r == required.cardinality())
                break;
        }
        return best;
    }

    private static int joinedOf(BitSet joined, BitSet wanted)
    {
        var both = (BitSet) joined.clone();
        both.and(wanted);
        return both.cardinality();
    }

    /**
     * One throw: the ways grow out from the hall's floor, the cheapest way reaching a floor not yet joined taken each time unless it runs into one
     * taken before, then waypoints nobody needs are pruned if asked, and some more ways are drawn between floors already joined.
     */
    private static Result attempt(List<Drawn> drawn, int nodes, int floorNode, BitSet required, long salt, Rules rules)
    {
        var order = new ArrayList<Drawn>(drawn.size());
        for (var d : drawn)
            order.add(new Drawn(d.walk(), PalatineRandom.unit(PalatineRandom.hash(salt, walkHash(d.walk()))) * d.weight()));
        order.sort(Comparator.comparingDouble(Drawn::weight));

        var joined = new BitSet(nodes);
        joined.set(floorNode);
        var kept = new ArrayList<Walk>();
        for (boolean grew = true; grew; )
        {
            grew = false;
            for (var d : order)
            {
                var walk = d.walk();
                if (joined.get(walk.a()) == joined.get(walk.b()) || collides(walk, kept))
                    continue;
                kept.add(walk);
                joined.set(walk.a());
                joined.set(walk.b());
                grew = true;
                break;
            }
        }
        if (rules.prune())
        {
            prune(kept, nodes, floorNode, required);
            joined.clear();
            joined.set(floorNode);
            for (var walk : kept)
            {
                joined.set(walk.a());
                joined.set(walk.b());
            }
        }
        int budget = (int) Math.round(kept.size() * rules.extraShare());
        for (var d : order)
        {
            if (budget <= 0)
                break;
            var walk = d.walk();
            if (!joined.get(walk.a()) || !joined.get(walk.b()) || kept.contains(walk)
                    || PalatineRandom.unit(PalatineRandom.hash(salt, EXTRA_SALT, walkHash(walk))) >= rules.extraChance() || collides(walk, kept))
                continue;
            kept.add(walk);
            budget--;
        }
        return new Result(List.copyOf(kept), joined);
    }

    /** Takes away every way leading only to a floor nobody needs, until none is left. */
    private static void prune(List<Walk> kept, int nodes, int floorNode, BitSet required)
    {
        for (boolean changed = true; changed; )
        {
            changed = false;
            int[] degree = new int[nodes];
            for (var walk : kept)
            {
                degree[walk.a()]++;
                degree[walk.b()]++;
            }
            for (int i = kept.size() - 1; i >= 0; i--)
            {
                var walk = kept.get(i);
                for (int end : new int[] { walk.a(), walk.b() })
                {
                    if (end != floorNode && !required.get(end) && degree[end] == 1)
                    {
                        kept.remove(i);
                        degree[walk.a()]--;
                        degree[walk.b()]--;
                        changed = true;
                        break;
                    }
                }
            }
        }
    }

    private static void candidates(Floors floors, Line line, Rules rules, List<Drawn> out)
    {
        int levels = floors.levels();
        var runs = new ArrayList<List<int[]>>();
        for (int level = 0; level < levels; level++)
            runs.add(runs(floors, line, level));
        // Bridges over the gaps between two floors at one level
        for (int level = 1; level < levels; level++)
        {
            var at = runs.get(level);
            for (int k = 1; k < at.size(); k++)
            {
                int[] before = at.get(k - 1);
                int[] after = at.get(k);
                int gap = after[0] - before[1] - 1;
                if (before[2] == after[2] || gap < 1 || gap > rules.maxSpan())
                    continue;
                offer(floors, new Walk(line.axis(), line.strip(), before[1] + 1, 1, floors.y(level), 0, gap, before[2], after[2], rules.underBridge()), -1,
                        rules.bridgeWeight(), out);
            }
        }
        for (int high = 1; high < levels; high++)
        {
            for (int low = 0; low < high; low++)
            {
                int rise = floors.y(high) - floors.y(low);
                if (rise > rules.maxRise())
                    continue;
                // Head on: the step past the top on the edge of a higher floor
                for (int[] run : runs.get(high))
                {
                    for (int sense : new int[] { 1, -1 })
                    {
                        int land = sense > 0 ? run[0] : run[1];
                        int foot = land - sense * rise;
                        int before = foot - sense;
                        if (Math.min(before, land) < line.u0() || Math.max(before, land) > line.u1())
                            continue;
                        int a = floors.node(low, line.axis(), before, line.strip());
                        if (a >= 0 && a != run[2])
                            offer(floors, new Walk(line.axis(), line.strip(), foot, sense, floors.y(low), rise, 0, a, run[2], 0), low, 1, out);
                    }
                }
                // From the edge of a lower floor, onto a landing that runs on to the next floor up
                for (int[] run : runs.get(low))
                {
                    for (int sense : new int[] { 1, -1 })
                    {
                        int before = sense > 0 ? run[1] : run[0];
                        int foot = before + sense;
                        int top = foot + sense * (rise - 1);
                        int[] next = nextRun(runs.get(high), top, sense);
                        if (next == null || next[2] == run[2])
                            continue;
                        int land = sense > 0 ? next[0] : next[1];
                        int length = (land - top) * sense - 1;
                        if (length < 1 || length > rules.maxSpan() || Math.min(before, land) < line.u0() || Math.max(before, land) > line.u1())
                            continue;
                        offer(floors, new Walk(line.axis(), line.strip(), foot, sense, floors.y(low), rise, length, run[2], next[2], 0), low, 1, out);
                    }
                }
            }
        }
    }

    /** The first run past {@code from} the way {@code sense} says. */
    private static int[] nextRun(List<int[]> runs, int from, int sense)
    {
        int[] found = null;
        for (int[] run : runs)
        {
            if (sense > 0 ? run[0] > from && (found == null || run[0] < found[0]) : run[1] < from && (found == null || run[1] > found[1]))
                found = run;
        }
        return found;
    }

    /** Offers a way if nothing stands in its room, weighed by how often it should be drawn. */
    private static void offer(Floors floors, Walk walk, int ignored, double weight, List<Drawn> out)
    {
        for (int t = 0; t < walk.steps(); t++)
        {
            int[] b = walk.step(t);
            // The landing deck lies at the higher level, which nothing may share
            if (!floors.clear(b[0], b[1], b[2], b[3], b[4], b[5], t < walk.rise() ? ignored : -1))
                return;
        }
        out.add(new Drawn(walk, weight));
    }

    /** The floors along a line at one level, as runs of {from, to, node}. */
    private static List<int[]> runs(Floors floors, Line line, int level)
    {
        var runs = new ArrayList<int[]>();
        int[] open = null;
        for (int u = line.u0(); u <= line.u1(); u++)
        {
            int node = floors.node(level, line.axis(), u, line.strip());
            if (open != null && node == open[2] && open[1] == u - 1)
            {
                open[1] = u;
                continue;
            }
            if (node >= 0)
            {
                open = new int[] { u, u, node };
                runs.add(open);
            }
        }
        return runs;
    }

    static boolean collides(Walk walk, List<Walk> others)
    {
        int[] w = walk.bounds();
        for (var other : others)
        {
            if (!meets(w, other.bounds()))
                continue;
            for (int t = -1; t <= walk.steps(); t++)
            {
                int[] a = walk.step(t);
                for (int u = -1; u <= other.steps(); u++)
                {
                    if (meets(a, other.step(u)))
                        return true;
                }
            }
        }
        return false;
    }

    static boolean meets(int[] a, int[] b)
    {
        return a[0] <= b[3] && b[0] <= a[3] && a[1] <= b[4] && b[1] <= a[4] && a[2] <= b[5] && b[2] <= a[5];
    }

    private static long walkHash(Walk walk)
    {
        return PalatineRandom.hash(walk.axis(), walk.strip(), walk.foot(), walk.sense(), walk.y0(), walk.rise(), walk.length());
    }

    private static int find(int[] parent, int i)
    {
        while (parent[i] != i)
        {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }
}
