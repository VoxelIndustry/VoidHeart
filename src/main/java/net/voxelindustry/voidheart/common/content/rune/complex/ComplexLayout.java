package net.voxelindustry.voidheart.common.content.rune.complex;

import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lays a complex over block faces from the one face the player chose. Node 0 covers that face, and every other node is laid in turn beside the nodes it is
 * joined to, keeping to the starting plane while there is room and folding onto walls at inner corners after. Each node keeps one free face around it so its
 * lines always have a way out, and each edge becomes a line of faces between its two nodes. Lines may cross and share faces; nodes never do. Pure, so the
 * ghost, the placement and the tests all see the same layout.
 *
 * @param nodes   the faces each node covers, in rows along {@link RuneFace#down()}, or null for the nodes it never reached
 * @param lines   for each edge of the graph, the faces its line crosses between its nodes, empty where the nodes sit side by side or it never got that far
 * @param refusal why it stopped, or null when everything was laid
 * @param stuck   the node or edge it stopped at, or -1
 */
public record ComplexLayout(List<@Nullable List<RuneFace>> nodes, List<List<RuneFace>> lines, @Nullable Refusal refusal, int stuck)
{
    public enum Refusal
    {
        /** The chosen face can't hold the first node. */
        START,
        /** A node found no room within reach. */
        ROOM,
        /** Everything fit, but an edge's two nodes were walled off from each other. */
        CUT
    }

    /**
     * How far a complex may spread: the most inner corners between the chosen face and any node, and the most faces walked from it.
     */
    public record Reach(int folds, int steps)
    {
        public static final Reach DEFAULT = new Reach(2, 16);
    }

    private static final int CANDIDATES_TRIED = 48;

    public boolean complete()
    {
        return refusal == null;
    }

    /**
     * Every face the layout covers, nodes and lines.
     */
    public Set<RuneFace> covered()
    {
        var all = new HashSet<RuneFace>();
        for (var node : nodes)
            if (node != null)
                all.addAll(node);
        for (var line : lines)
            all.addAll(line);
        return all;
    }

    public static ComplexLayout solve(ComplexGraph graph, FaceSurface surface, RuneFace start)
    {
        return solve(graph, surface, start, Reach.DEFAULT);
    }

    public static ComplexLayout solve(ComplexGraph graph, FaceSurface surface, RuneFace start, Reach reach)
    {
        return solve(graph, surface, start, reach, Map.of());
    }

    /**
     * Lays the complex with some nodes pinned where the player chose: each such node covers its pinned face, and is laid right after node 0, before the
     * nodes left to the layout. A pin out of reach, or with no free square around it, refuses the layout as a node with no room does.
     *
     * @param pins the face each pinned node must cover, by node
     */
    public static ComplexLayout solve(ComplexGraph graph, FaceSurface surface, RuneFace start, Reach reach, Map<Integer, RuneFace> pins)
    {
        return new Solver(graph, surface, start, reach, pins).run();
    }

    private static final class Solver
    {
        private final ComplexGraph           graph;
        private final FaceSurface            surface;
        private final RuneFace               start;
        private final Reach                  reach;
        private final Map<RuneFace, Integer> folds = new HashMap<>();
        private final Map<RuneFace, Integer> steps = new HashMap<>();
        private final List<List<RuneFace>>   placed;
        private final Map<RuneFace, Integer> owner = new HashMap<>();
        private final Map<Integer, RuneFace> pins;

        Solver(ComplexGraph graph, FaceSurface surface, RuneFace start, Reach reach, Map<Integer, RuneFace> pins)
        {
            this.graph = graph;
            this.surface = surface;
            this.start = start;
            this.reach = reach;
            this.pins = pins;
            placed = new ArrayList<>(Collections.nCopies(graph.nodes().size(), null));
        }

        ComplexLayout run()
        {
            if (!surface.has(start))
                return stop(Refusal.START, 0);
            measure();

            var first = rootCandidates();
            if (first.isEmpty())
                return stop(Refusal.START, 0);
            lay(0, first.getFirst());

            // Pinned nodes first, so the free ring around those the layout places can't take a face the player chose
            var order = new ArrayList<Integer>();
            pins.keySet().stream().filter(node -> node > 0 && node < graph.nodes().size()).sorted().forEach(order::add);
            for (int node : order())
                if (!order.contains(node))
                    order.add(node);
            for (int node : order)
            {
                if (node == 0)
                    continue;
                var footprint = choose(node);
                if (footprint == null)
                    return stop(Refusal.ROOM, node);
                lay(node, footprint);
            }

            var lines = new ArrayList<List<RuneFace>>();
            for (int edge = 0; edge < graph.edges().size(); edge++)
            {
                var line = route(graph.edges().get(edge));
                if (line == null)
                    return stop(Refusal.CUT, edge);
                lines.add(line);
            }
            return new ComplexLayout(snapshot(), lines, null, -1);
        }

        private ComplexLayout stop(Refusal refusal, int stuck)
        {
            return new ComplexLayout(snapshot(), List.of(), refusal, stuck);
        }

        private List<@Nullable List<RuneFace>> snapshot()
        {
            return Collections.unmodifiableList(new ArrayList<>(placed));
        }

        /** Folds as the fewest inner corners from the start, steps as the fewest faces walked, both within reach. */
        private void measure()
        {
            var queue = new ArrayDeque<RuneFace>();
            folds.put(start, 0);
            queue.add(start);
            while (!queue.isEmpty())
            {
                var face = queue.pollFirst();
                int here = folds.get(face);
                for (var step : surface.steps(face))
                {
                    int there = here + (step.fold() ? 1 : 0);
                    if (there > reach.folds() || there >= folds.getOrDefault(step.face(), Integer.MAX_VALUE))
                        continue;
                    folds.put(step.face(), there);
                    if (step.fold())
                        queue.addLast(step.face());
                    else
                        queue.addFirst(step.face());
                }
            }

            steps.put(start, 0);
            queue.add(start);
            while (!queue.isEmpty())
            {
                var face = queue.poll();
                int here = steps.get(face);
                if (here >= reach.steps())
                    continue;
                for (var step : surface.steps(face))
                    if (folds.containsKey(step.face()) && !steps.containsKey(step.face()))
                    {
                        steps.put(step.face(), here + 1);
                        queue.add(step.face());
                    }
            }
            folds.keySet().retainAll(steps.keySet());
        }

        /** Breadth first from node 0 over the graph, ignoring direction, then any nodes not joined to it. */
        private List<Integer> order()
        {
            var seen = new LinkedHashSet<Integer>();
            for (int root = 0; root < graph.nodes().size(); root++)
            {
                if (!seen.add(root))
                    continue;
                var queue = new ArrayDeque<Integer>();
                queue.add(root);
                while (!queue.isEmpty())
                    for (int next : graph.neighbours(queue.poll()))
                        if (seen.add(next))
                            queue.add(next);
            }
            return List.copyOf(seen);
        }

        private List<List<RuneFace>> rootCandidates()
        {
            int span = graph.span(0);
            var found = new ArrayList<List<RuneFace>>();
            for (int row = 0; row < span; row++)
                for (int column = 0; column < span; column++)
                {
                    var footprint = footprint(start.shifted(-column, -row), span);
                    if (footprint != null)
                        found.add(footprint);
                }
            found.sort(Comparator.comparingInt(this::spread));
            return found;
        }

        private @Nullable List<RuneFace> choose(int node)
        {
            int span = graph.span(node);
            var joined = graph.neighbours(node).stream().filter(other -> placed.get(other) != null).toList();
            var fields = joined.stream().map(other -> distances(placed.get(other))).toList();

            record Candidate(List<RuneFace> footprint, int folds, int length, int spread)
            {
            }
            var candidates = new ArrayList<Candidate>();
            var pin = pins.get(node);
            for (var anchor : pin == null ? steps.keySet() : anchorsCovering(pin, span))
            {
                var footprint = footprint(anchor, span);
                if (footprint == null || !clear(footprint))
                    continue;
                int length = 0;
                for (var field : fields)
                {
                    int best = footprint.stream().mapToInt(face -> field.getOrDefault(face, Integer.MAX_VALUE)).min().orElseThrow();
                    if (best == Integer.MAX_VALUE)
                    {
                        length = -1;
                        break;
                    }
                    length += best;
                }
                if (length < 0)
                    continue;
                int fold = footprint.stream().mapToInt(folds::get).max().orElseThrow();
                candidates.add(new Candidate(footprint, fold, length, spread(footprint)));
            }
            candidates.sort(Comparator.comparingInt(Candidate::folds)
                    .thenComparingInt(Candidate::length)
                    .thenComparingInt(Candidate::spread)
                    .thenComparing(candidate -> candidate.footprint().getFirst(), RuneFace.ORDER));

            for (int i = 0; i < Math.min(CANDIDATES_TRIED, candidates.size()); i++)
            {
                var footprint = candidates.get(i).footprint();
                lay(node, footprint);
                if (stillJoined())
                    return footprint;
                lift(node);
            }
            return null;
        }

        /** The anchors of every square of this span that covers a face. */
        private static List<RuneFace> anchorsCovering(RuneFace face, int span)
        {
            var anchors = new ArrayList<RuneFace>(span * span);
            for (int row = 0; row < span; row++)
                for (int column = 0; column < span; column++)
                    anchors.add(face.shifted(-column, -row));
            return anchors;
        }

        /** The square of faces from {@code anchor}, if every one is in reach. */
        private @Nullable List<RuneFace> footprint(RuneFace anchor, int span)
        {
            var faces = new ArrayList<RuneFace>(span * span);
            for (int row = 0; row < span; row++)
                for (int column = 0; column < span; column++)
                {
                    var face = anchor.shifted(column, row);
                    if (!steps.containsKey(face))
                        return null;
                    faces.add(face);
                }
            return faces;
        }

        /** Free of other nodes, with a free face all around it. */
        private boolean clear(List<RuneFace> footprint)
        {
            for (var face : footprint)
            {
                if (owner.containsKey(face))
                    return false;
                for (var step : surface.steps(face))
                    if (owner.containsKey(step.face()))
                        return false;
            }
            return true;
        }

        private int spread(List<RuneFace> footprint)
        {
            return footprint.stream().mapToInt(steps::get).sum();
        }

        private void lay(int node, List<RuneFace> footprint)
        {
            placed.set(node, footprint);
            for (var face : footprint)
                owner.put(face, node);
        }

        private void lift(int node)
        {
            for (var face : placed.get(node))
                owner.remove(face);
            placed.set(node, null);
        }

        /** Whether every edge between laid nodes can still be drawn. */
        private boolean stillJoined()
        {
            for (var edge : graph.edges())
                if (placed.get(edge.from()) != null && placed.get(edge.to()) != null && route(edge) == null)
                    return false;
            return true;
        }

        /** Faces walked from the footprint over free faces, 1 for those right beside it. */
        private Map<RuneFace, Integer> distances(List<RuneFace> footprint)
        {
            var found = new HashMap<RuneFace, Integer>();
            var queue = new ArrayDeque<RuneFace>();
            for (var face : footprint)
            {
                found.put(face, 0);
                queue.add(face);
            }
            while (!queue.isEmpty())
            {
                var face = queue.poll();
                int here = found.get(face);
                for (var step : surface.steps(face))
                    if (steps.containsKey(step.face()) && !owner.containsKey(step.face()) && !found.containsKey(step.face()))
                    {
                        found.put(step.face(), here + 1);
                        queue.add(step.face());
                    }
            }
            return found;
        }

        /** The shortest run of free faces from one node to the other, or null if there is none. */
        private @Nullable List<RuneFace> route(ComplexGraph.Edge edge)
        {
            var from = placed.get(edge.from());
            var to = new HashSet<>(placed.get(edge.to()));
            var cameFrom = new HashMap<RuneFace, RuneFace>();
            var queue = new ArrayDeque<RuneFace>();
            for (var face : from)
            {
                cameFrom.put(face, face);
                queue.add(face);
            }
            while (!queue.isEmpty())
            {
                var face = queue.poll();
                var next = new ArrayList<>(surface.steps(face));
                next.sort(Comparator.comparing(ComplexLayout.Solver::stepFace, RuneFace.ORDER));
                for (var step : next)
                {
                    var there = step.face();
                    if (cameFrom.containsKey(there) || !steps.containsKey(there))
                        continue;
                    if (to.contains(there))
                    {
                        var line = new ArrayList<RuneFace>();
                        for (var back = face; !from.contains(back); back = cameFrom.get(back))
                            line.add(back);
                        Collections.reverse(line);
                        return line;
                    }
                    if (owner.containsKey(there))
                        continue;
                    cameFrom.put(there, face);
                    queue.add(there);
                }
            }
            return null;
        }

        private static RuneFace stepFace(FaceSurface.Step step)
        {
            return step.face();
        }
    }
}
