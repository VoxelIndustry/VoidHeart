package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoublePredicate;

/**
 * The tracks a complex's edges run on, worked out once from the complex alone: straight runs meeting at right angles, never curves, and no more bends than
 * the faces they cross call for. Each straight run of an edge keeps one line along its faces: the run leaving a rune lines up with the middle of one of its
 * glyphs, the run reaching the next rune with the middle of one of that rune's, and a bend in a face's middle joins them, so an edge that turns once is a
 * single L from glyph to glyph. Edges that cross the same faces run side by side a lane apart, like train lines, until they part. Where no glyph lines up
 * with a free line, the edge takes the nearest free lane and steps across to a glyph at its end.
 */
public final class EdgeTracks
{
    /** The least distance between two tracks side by side: a slate cell, leaving a channel's width between them. */
    public static final double LANE = 0.25;
    /** Half the width of a track's channel, in blocks: four of the sixty-four pixels a rune is graved in. */
    public static final double CHANNEL_HALF = 4D / 64;
    /** Blocks onto the face beside a Lesser rune at which a track steps across from the glyph it leaves to its lane. */
    private static final double BESIDE_JOG = 0.25;
    /** The lines a track may keep across a face, from its middle outward, on the grid glyph middles lie on: half a slate cell. */
    private static final double[] LANES = { 0, 0.125, -0.125, 0.25, -0.25, 0.375, -0.375 };
    /** The farthest a track may run from a face's middle and stay on the face. */
    private static final double REACH = 0.5 - CHANNEL_HALF;
    private static final double EPSILON = 1e-6;
    /**
     * The least step across a track takes to reach a glyph's middle: a slate cell. A smaller one reads as the line being broken rather than turning, so the
     * track runs straight into the glyph's rim instead.
     */
    private static final double MIN_JOG = 0.25;

    /** A straight stretch of a track over one face: the way it runs and how far left of the face's middle. */
    private record Leg(Direction going, double offset)
    {
    }

    /** One side of a rune, where tracks cross into it from the faces beside it. */
    private record Side(int node, Direction outward)
    {
    }

    /** Where a track could leave or reach a rune: in line with a glyph's middle, so far to the left of the face beside it. */
    private record Aligned(double lateral, RimEntry.Hit hit)
    {
    }
    /** Cells a track steps back from a rim to go round to it when it doesn't meet it head on. */
    private static final double JOG = 2D / 16;

    private EdgeTracks()
    {
    }

    /**
     * @return for each line of the complex, its track from the rim of the rune it leaves to the rim of the rune it feeds, or null where its faces don't join up
     */
    public static List<@Nullable List<LinePath.Point>> of(LaidComplex complex)
    {
        int count = complex.lines().size();
        var crossings = new ArrayList<@Nullable List<LinePath.Crossing>>();
        for (var line : complex.lines())
            crossings.add(line.from() < 0 || line.to() < 0 ? null
                    : LinePath.of(complex.nodes().get(line.from()).faces(), line.faces(), complex.nodes().get(line.to()).faces()));

        var byFace = new HashMap<RuneFace, List<Integer>>();
        for (int i = 0; i < count; i++)
            if (crossings.get(i) != null)
                for (var crossing : crossings.get(i))
                    byFace.computeIfAbsent(crossing.face(), face -> new ArrayList<>()).add(i);

        var reversed = orient(crossings, byFace);

        var taken = new HashMap<RuneFace, List<Leg>>();
        var sides = new HashMap<Side, List<double[]>>();
        var tracks = new ArrayList<@Nullable List<LinePath.Point>>();
        for (int i = 0; i < count; i++)
        {
            var path = crossings.get(i);
            if (path == null)
            {
                tracks.add(null);
                continue;
            }
            var line = complex.lines().get(i);
            var from = complex.nodes().get(reversed[i] ? line.to() : line.from());
            var to = complex.nodes().get(reversed[i] ? line.from() : line.to());
            var steps = reversed[i] ? reverse(path) : path;
            var first = steps.getFirst();
            var last = steps.getLast();
            var fromLane = left(first.face().facing(), first.in().getOpposite(), 1);
            var toLane = left(last.face().facing(), last.out(), 1);

            int fromIndex = reversed[i] ? line.to() : line.from();
            int toIndex = reversed[i] ? line.from() : line.to();
            DoublePredicate leavesClear = offset -> clear(from, fromIndex, first.face(), first.in(), fromLane, offset, sides);
            DoublePredicate reachesClear = offset -> clear(to, toIndex, last.face(), last.out(), toLane, offset, sides);
            var offsets = offsets(steps, taken, laterals(from, first.face(), first.in(), fromLane), laterals(to, last.face(), last.out(), toLane),
                    leavesClear, reachesClear);

            var track = new ArrayList<LinePath.Point>();
            var middle = course(steps, offsets);
            var leaving = end(from, fromIndex, first.face(), first.in(), fromLane, offsets[0], taken, sides);
            Collections.reverse(leaving);
            track.addAll(leaving);
            track.addAll(middle.subList(1, middle.size() - 1));
            track.addAll(end(to, toIndex, last.face(), last.out(), toLane, offsets[offsets.length - 1], taken, sides));
            take(track, taken);
            if (reversed[i])
                Collections.reverse(track);
            tracks.add(track);
        }
        return tracks;
    }

    /** The run each crossing's way in belongs to: a track's runs are counted from its start, a new one after each bend. */
    private static int[] runs(List<LinePath.Crossing> steps)
    {
        var runs = new int[steps.size()];
        int run = 0;
        for (int c = 0; c < steps.size(); c++)
        {
            runs[c] = run;
            if (steps.get(c).turns())
                run++;
        }
        return runs;
    }

    /**
     * The line each run keeps: the first in line with a glyph of the rune it leaves, the last with a glyph of the rune it feeds, both alike when the track
     * runs straight through, and the runs between on the middle lane free of other tracks.
     */
    private static double[] offsets(List<LinePath.Crossing> steps, Map<RuneFace, List<Leg>> taken, List<Double> leaving, List<Double> reaching,
                                    DoublePredicate leavesClear, DoublePredicate reachesClear)
    {
        var runs = runs(steps);
        int count = runs[runs.length - 1] + (steps.getLast().turns() ? 2 : 1);
        var offsets = new double[count];
        int last = count - 1;
        if (count == 1)
        {
            Double straight = null;
            for (double a : leaving)
                for (double b : reaching)
                    if (Math.abs(a - b) < EPSILON && free(steps, runs, 0, a, taken) && leavesClear.test(a) && reachesClear.test(a)
                            && (straight == null || Math.abs(a) < Math.abs(straight)))
                        straight = a;
            offsets[0] = straight != null ? straight
                    : choose(steps, runs, 0, taken, leaving.isEmpty() ? reaching : leaving, offset -> leavesClear.test(offset) && reachesClear.test(offset));
            return offsets;
        }
        offsets[0] = choose(steps, runs, 0, taken, leaving, leavesClear);
        offsets[last] = choose(steps, runs, last, taken, reaching, reachesClear);
        for (int run = 1; run < last; run++)
            offsets[run] = choose(steps, runs, run, taken, List.of(), offset -> true);
        return offsets;
    }

    /** The first free line among those offered, nearest the middle first, or else the free line nearest the middle. */
    private static double choose(List<LinePath.Crossing> steps, int[] runs, int run, Map<RuneFace, List<Leg>> taken, List<Double> offered,
                                 DoublePredicate clear)
    {
        var sorted = new ArrayList<>(offered);
        sorted.sort((a, b) -> Double.compare(Math.abs(a), Math.abs(b)));
        for (double offset : sorted)
            if (free(steps, runs, run, offset, taken) && clear.test(offset))
                return offset;
        for (double offset : LANES)
            if (free(steps, runs, run, offset, taken) && clear.test(offset))
                return offset;
        for (double offset : LANES)
            if (free(steps, runs, run, offset, taken))
                return offset;
        return 0;
    }

    /** Whether a track on this line where it meets a rune's side keeps a lane from what other tracks take along that side. */
    private static boolean clear(LaidComplex.Node node, int index, RuneFace beside, Direction toward, Vec3 lane, double offset, Map<Side, List<double[]>> sides)
    {
        Direction outward = null;
        for (var own : node.faces())
            if (own.toward(beside) != null)
                outward = own.toward(beside);
        if (outward == null)
            return true;
        var axis = new Vec3(Math.abs(lane.x), Math.abs(lane.y), Math.abs(lane.z));
        double at = LinePath.centre(beside).add(step(toward, 0.5)).add(lane.scale(offset)).dot(axis);
        return !crowded(sides.getOrDefault(new Side(index, outward), List.of()), at, at);
    }

    /** Whether a run could keep this line without running within a lane of another track going the same way over one of its faces. */
    private static boolean free(List<LinePath.Crossing> steps, int[] runs, int run, double offset, Map<RuneFace, List<Leg>> taken)
    {
        for (int c = 0; c < steps.size(); c++)
            for (var leg : legs(steps.get(c), runs[c], run, offset))
                for (var other : taken.getOrDefault(steps.get(c).face(), List.of()))
                {
                    if (other.going().getAxis() != leg.going().getAxis())
                        continue;
                    double theirs = other.going() == leg.going() ? other.offset() : -other.offset();
                    if (Math.abs(theirs - offset) < LANE - EPSILON)
                        return false;
                }
        return true;
    }

    /** The legs of a crossing that belong to a run, if it keeps this line. */
    private static List<Leg> legs(LinePath.Crossing crossing, int runIn, int run, double offset)
    {
        var legs = new ArrayList<Leg>(2);
        int runOut = crossing.turns() ? runIn + 1 : runIn;
        if (runIn == run)
            legs.add(new Leg(crossing.in().getOpposite(), offset));
        if (runOut == run && crossing.turns())
            legs.add(new Leg(crossing.out(), offset));
        return legs;
    }

    /**
     * Marks every straight piece of a finished track as taken on the face it crosses, its steps into glyphs included, so later tracks keep a lane from all
     * of it.
     */
    private static void take(List<LinePath.Point> track, Map<RuneFace, List<Leg>> taken)
    {
        for (int p = 1; p < track.size(); p++)
        {
            var a = track.get(p - 1);
            var b = track.get(p);
            var along = b.at().subtract(a.at());
            if (a.normal() != b.normal() || along.lengthSqr() < EPSILON)
                continue;
            var going = Direction.getApproximateNearest(along);
            var middle = a.at().add(b.at()).scale(0.5);
            var normal = step(b.normal(), 1);
            var block = BlockPos.containing(middle.subtract(normal.scale(0.5)));
            var face = new RuneFace(block, b.normal());
            double offset = middle.subtract(LinePath.centre(face)).dot(left(b.normal(), going, 1));
            taken.computeIfAbsent(face, key -> new ArrayList<>()).add(new Leg(going, offset));
        }
    }

    /**
     * Which edges are worked out from the rune they feed back to the one they leave, so that edges sharing faces mostly run the same way over them and
     * their lanes stay on the same side round bends.
     */
    private static boolean[] orient(List<@Nullable List<LinePath.Crossing>> crossings, Map<RuneFace, List<Integer>> byFace)
    {
        var reversed = new boolean[crossings.size()];
        for (int i = 0; i < crossings.size(); i++)
        {
            if (crossings.get(i) == null)
                continue;
            int same = 0;
            int opposite = 0;
            for (var crossing : crossings.get(i))
                for (int other : byFace.get(crossing.face()))
                {
                    if (other >= i)
                        continue;
                    var theirs = find(crossings.get(other), crossing.face());
                    var in = reversed[other] ? theirs.out() : theirs.in();
                    var out = reversed[other] ? theirs.in() : theirs.out();
                    if (crossing.in() == in || crossing.out() == out)
                        same++;
                    else if (crossing.in() == out || crossing.out() == in)
                        opposite++;
                }
            reversed[i] = opposite > same;
        }
        return reversed;
    }

    private static LinePath.Crossing find(List<LinePath.Crossing> crossings, RuneFace face)
    {
        for (var crossing : crossings)
            if (crossing.face().equals(face))
                return crossing;
        throw new IllegalStateException("No crossing of " + face);
    }

    private static List<LinePath.Crossing> reverse(List<LinePath.Crossing> crossings)
    {
        var reversed = new ArrayList<LinePath.Crossing>();
        for (int i = crossings.size() - 1; i >= 0; i--)
            reversed.add(new LinePath.Crossing(crossings.get(i).face(), crossings.get(i).out(), crossings.get(i).in()));
        return reversed;
    }

    /**
     * Over the faces between the runes, each run its own distance to the left of the way it runs: in from an edge, square round the face's middle if it
     * turns, out by the next edge.
     */
    private static List<LinePath.Point> course(List<LinePath.Crossing> crossings, double[] offsets)
    {
        var runs = runs(crossings);
        var points = new ArrayList<LinePath.Point>();
        for (int c = 0; c < crossings.size(); c++)
        {
            var crossing = crossings.get(c);
            var centre = LinePath.centre(crossing.face());
            var normal = crossing.face().facing();
            var going = crossing.in().getOpposite();
            var leaving = crossing.out();
            double in = offsets[runs[c]];
            double out = crossing.turns() ? offsets[runs[c] + 1] : in;
            points.add(new LinePath.Point(centre.add(step(crossing.in(), 0.5)).add(left(normal, going, in)), normal));
            if (crossing.turns())
                points.add(new LinePath.Point(centre.add(left(normal, going, in)).add(left(normal, leaving, out)), normal));
            points.add(new LinePath.Point(centre.add(step(leaving, 0.5)).add(left(normal, leaving, out)), normal));
        }
        return points;
    }

    /**
     * One end of a track, from the face beside the rune to the rim it meets, in that order. It lines up with the middle of one of the rune's glyphs, the
     * one nearest its lane among those it can run straight into, and steps across to its lane where there is room: in the margin round a Greater rune, or
     * on the face beside a Lesser one, which fills its face. Where no glyph's middle is open to it, it runs on into the first rim ahead.
     *
     * @param beside the face of the track next to the rune
     * @param toward the way from that face to the rune
     * @param lane   one block along the edge they share, the way the track's lane offset runs
     */
    private static List<LinePath.Point> end(LaidComplex.Node node, int index, RuneFace beside, Direction toward, Vec3 lane, double offset,
                                            Map<RuneFace, List<Leg>> taken, Map<Side, List<double[]>> sides)
    {
        var square = NodeSquare.of(node);
        Direction outward = null;
        for (var own : node.faces())
            if (own.toward(beside) != null)
                outward = own.toward(beside);
        var edge = LinePath.centre(beside).add(step(toward, 0.5));
        var onLane = edge.add(lane.scale(offset));
        var points = new ArrayList<LinePath.Point>();
        if (outward == null)
        {
            points.add(new LinePath.Point(onLane, beside.facing()));
            return points;
        }
        var inward = step(outward.getOpposite(), 1);
        double dx = Math.round(inward.dot(square.across()));
        double dy = Math.round(inward.dot(square.down()));
        var rims = PieceOutline.rims(node.rune());
        boolean margin = square.margin() >= 2 * CHANNEL_HALF;
        double reach = REACH;

        // The glyph whose middle lies nearest the track's line, among those it would meet head on without its step across running into another track
        // crossing into this side of the rune, or along the face beside it
        var axis = new Vec3(Math.abs(lane.x), Math.abs(lane.y), Math.abs(lane.z));
        var spans = sides.computeIfAbsent(new Side(index, outward), side -> new ArrayList<>());
        double entry = edge.add(lane.scale(offset)).dot(axis);
        double bestLateral = Double.NaN;
        RimEntry.Hit bestHit = null;
        for (var aligned : aligned(node, beside, toward, lane))
        {
            double lateral = aligned.lateral();
            double jog = Math.abs(lateral - offset);
            if (!margin && Math.abs(lateral) > reach || jog > EPSILON && jog < MIN_JOG - EPSILON)
                continue;
            double glyph = edge.add(lane.scale(lateral)).dot(axis);
            double low = Math.min(entry, glyph);
            double high = Math.max(entry, glyph);
            if (crowded(spans, low, high) || jog > EPSILON && !margin && crosses(beside, toward, axis, taken.getOrDefault(beside, List.of()), low, high))
                continue;
            if (Double.isNaN(bestLateral) || jog < Math.abs(bestLateral - offset) - EPSILON)
            {
                bestLateral = lateral;
                bestHit = aligned.hit();
            }
        }
        double reached = Double.isNaN(bestLateral) ? entry : edge.add(lane.scale(bestLateral)).dot(axis);
        spans.add(new double[] { Math.min(entry, reached), Math.max(entry, reached) });

        var away = step(toward.getOpposite(), 1);
        var nodeNormal = square.normal();
        if (bestHit == null)
        {
            points.add(new LinePath.Point(onLane, beside.facing()));
            points.add(new LinePath.Point(onLane, nodeNormal));
            for (var point : RimEntry.towards(rims, square.cells(onLane), dx, dy, JOG, CHANNEL_HALF / NodeSquare.CELL))
                points.add(new LinePath.Point(square.at(point.x(), point.y()), nodeNormal));
            return points;
        }
        var aligned = edge.add(lane.scale(bestLateral));
        var rim = square.cells(aligned);
        var rimPoint = square.at(rim.x() + dx * bestHit.depth(), rim.y() + dy * bestHit.depth());
        boolean jogs = Math.abs(bestLateral - offset) > 1e-6;
        if (!jogs)
        {
            points.add(new LinePath.Point(onLane, beside.facing()));
            points.add(new LinePath.Point(onLane, nodeNormal));
        }
        else if (margin)
        {
            var inside = step(outward.getOpposite(), square.margin() / 2);
            points.add(new LinePath.Point(onLane, beside.facing()));
            points.add(new LinePath.Point(onLane, nodeNormal));
            points.add(new LinePath.Point(onLane.add(inside), nodeNormal));
            points.add(new LinePath.Point(aligned.add(inside), nodeNormal));
        }
        else
        {
            points.add(new LinePath.Point(onLane.add(away.scale(BESIDE_JOG)), beside.facing()));
            points.add(new LinePath.Point(aligned.add(away.scale(BESIDE_JOG)), beside.facing()));
            points.add(new LinePath.Point(aligned, beside.facing()));
            points.add(new LinePath.Point(aligned, nodeNormal));
        }
        points.add(new LinePath.Point(rimPoint, nodeNormal));
        return points;
    }

    /** Whether a stretch along a rune's side comes within a lane of what other tracks already take there. */
    private static boolean crowded(List<double[]> spans, double low, double high)
    {
        for (var span : spans)
            if (low - LANE + EPSILON < span[1] && high + LANE - EPSILON > span[0])
                return true;
        return false;
    }

    /** Whether a step across the face beside a rune would come within a lane of another track running along that face toward or away from it. */
    private static boolean crosses(RuneFace beside, Direction toward, Vec3 axis, List<Leg> legs, double low, double high)
    {
        var centre = LinePath.centre(beside);
        for (var leg : legs)
        {
            if (leg.going().getAxis() != toward.getAxis())
                continue;
            double at = centre.add(left(beside.facing(), leg.going(), leg.offset())).dot(axis);
            if (low - LANE + EPSILON < at && high + LANE - EPSILON > at)
                return true;
        }
        return false;
    }

    /** The lines a run beside a rune could keep to meet one of its glyphs head on in its middle without leaving its faces. */
    private static List<Double> laterals(LaidComplex.Node node, RuneFace beside, Direction toward, Vec3 lane)
    {
        var laterals = new ArrayList<Double>();
        for (var aligned : aligned(node, beside, toward, lane))
            if (Math.abs(aligned.lateral()) <= REACH + EPSILON)
                laterals.add(aligned.lateral());
        return laterals;
    }

    /** Every glyph of a rune a track from the face beside it would meet head on in its middle, and how far left of that face's middle it would run. */
    private static List<Aligned> aligned(LaidComplex.Node node, RuneFace beside, Direction toward, Vec3 lane)
    {
        var found = new ArrayList<Aligned>();
        var square = NodeSquare.of(node);
        Direction outward = null;
        for (var own : node.faces())
            if (own.toward(beside) != null)
                outward = own.toward(beside);
        if (outward == null)
            return found;
        var edge = LinePath.centre(beside).add(step(toward, 0.5));
        var inward = step(outward.getOpposite(), 1);
        double dx = Math.round(inward.dot(square.across()));
        double dy = Math.round(inward.dot(square.down()));
        var rims = PieceOutline.rims(node.rune());
        var placements = node.rune().placements();
        for (int g = 0; g < placements.size(); g++)
        {
            var middle = middle(placements.get(g).cells());
            double lateral = square.at(middle.x(), middle.y()).subtract(edge).dot(lane);
            var hit = RimEntry.first(rims, square.cells(edge.add(lane.scale(lateral))), dx, dy);
            if (hit != null && hit.loop() == g)
                found.add(new Aligned(lateral, hit));
        }
        return found;
    }

    /**
     * The middle of a glyph, where its edges leave and arrive: the centre of its cell nearest the middle of all its cells, so it always lies on the glyph and on
     * the grid of cell centres lanes line up with.
     */
    public static PieceOutline.Point middle(Set<Cell> cells)
    {
        double cx = cells.stream().mapToDouble(cell -> cell.x() + 0.5).average().orElse(0);
        double cy = cells.stream().mapToDouble(cell -> cell.y() + 0.5).average().orElse(0);
        Cell best = null;
        for (var cell : cells)
            if (best == null || Math.hypot(cell.x() + 0.5 - cx, cell.y() + 0.5 - cy) < Math.hypot(best.x() + 0.5 - cx, best.y() + 0.5 - cy) - 1e-9)
                best = cell;
        return best == null ? new PieceOutline.Point(cx, cy) : new PieceOutline.Point(best.x() + 0.5, best.y() + 0.5);
    }

    /** {@code by} blocks to the left of going {@code way} over a face looking out along {@code normal}. */
    private static Vec3 left(Direction normal, Direction way, double by)
    {
        var n = step(normal, 1);
        var w = step(way, 1);
        return n.cross(w).scale(by);
    }

    private static Vec3 step(Direction direction, double by)
    {
        return new Vec3(direction.getStepX() * by, direction.getStepY() * by, direction.getStepZ() * by);
    }
}
