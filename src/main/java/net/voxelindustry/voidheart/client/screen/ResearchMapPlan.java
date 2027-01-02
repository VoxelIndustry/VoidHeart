package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Research;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where every research and every constellation's name falls on the map, worked out from the tree alone so that no research is ever placed by hand.
 * <p>
 * The tree is first fanned out around the eye, each research in the wedge of what it requires, which can never cross. It then settles, see
 * {@link ResearchMapSettle}: every branch pulls towards the same length and researches spread evenly, without any of them ever passing over a branch.
 * Last, each branch is drawn as one curve, see {@link ResearchMapRoutes}, and each name takes the free place nearest the middle of its constellation.
 * <p>
 * A research with many branches would fan them out wide enough to crowd its neighbours, so it hangs them as a bunch of grapes instead: some sit further
 * out, between the two nearer ones on either side, which takes about half the width. Those with more beyond them hang out, where that has room. A bunch
 * too large for that hangs further out, where more grapes fit.
 * <p>
 * Nothing here counts on how many researches or constellations there are, or on which, so a tree that grows or is added to by another mod is laid out the
 * same way. Everything is sorted by id and nothing is random, so the same tree always gives the same map.
 * <p>
 * The map is laid out in screen units around the eye at 0, 0 and never fitted to a screen: the spacing between researches is the same on every screen,
 * a small screen pans over it and a large one leaves dark around it.
 */
public final class ResearchMapPlan
{
    /** Kept clear between two nodes, and between a node and a name. */
    static final int    GAP         = 4;
    /** How long a branch is between two researches, middle to middle. */
    static final double REACH       = 42;
    static final int    LINK_PIECES = 20;

    /** Space left between the wedges of two researches growing from the eye, in researches. */
    private static final double SLICE_GAP   = 1;
    /** Where the first research growing from the eye is centred, pointing left. The rest follow anticlockwise. */
    private static final double FIRST_SLICE = Math.PI;
    /** How many ways round a map with names taller than a research is tried, to lie as flat as it can. */
    private static final int    SLICE_TURNS = 72;
    /**
     * Each ring of the fan is this much further out than the one inside it. Rings that grew by a share instead put a long line of researches so far out
     * that settling could not bring it back in.
     */
    private static final double RING_STEP   = REACH;
    private static final double WEDGE_SHARE = 0.95;
    private static final int    NAME_SEARCH = 240;
    private static final int    NAME_STEP   = 2;
    private static final double NAME_CLEAR  = 2;
    /** How much further a name taller than a research would rather sit aside than stick out over or under the researches, where a small screen cuts it off. */
    private static final int    TALL_ASIDE  = 8;
    /** How far over or under the eye's middle a window of the default size shows as the page opens, where such a name would rather end. */
    private static final int    TALL_SIGHT  = 84;
    /** A research with this many branches or more hangs them as a bunch of grapes. */
    private static final int    GRAPE_FAN   = 6;
    /** How far apart two grapes of a bunch sit, middle to middle: enough for the branch to an outer grape to pass between the two nearer ones. */
    private static final double GRAPE_GAP   = 40;
    /** The widest a bunch spreads around its research. A bunch with more grapes than fit at a branch's length hangs further out, where more fit. */
    private static final double GRAPE_ARC   = Math.toRadians(150);
    /** The share of its parent's wedge a grape takes, against a whole one for any other research leading nowhere. */
    private static final double GRAPE_SHARE = 0.5;

    /**
     * The sizes of what is placed, in screen units.
     *
     * @param eyeHalfWidth  half the width kept for the eye and the insights circling it
     * @param eyeHalfHeight likewise
     * @param nameWidths    how wide each constellation's name is, sigil included
     */
    public record Frame(double eyeHalfWidth, double eyeHalfHeight, int nodeSize, Map<Constellation, Integer> nameWidths, int nameHeight)
    {
    }

    /** What the map covers, eye, researches and names included, around the eye at 0, 0. */
    public record Bounds(int minX, int minY, int maxX, int maxY)
    {
        public int width()
        {
            return maxX - minX;
        }

        public int height()
        {
            return maxY - minY;
        }
    }

    /** A constellation's name, from its top left corner. */
    public record Name(int x, int y, int width, int height)
    {
    }

    public record Spot(int x, int y)
    {
    }

    /** A branch as drawn, one curve from its parent or from the eye's rim to its research. */
    public record Link(Identifier parent, Identifier child, float[] xs, float[] ys)
    {
    }

    private final Map<Identifier, Spot>       nodes;
    private final Map<Constellation, Name>    names;
    private final Map<Identifier, Identifier> parents;
    private final Map<Identifier, Double>     reach;
    private final Map<Identifier, Double>     rest;
    private final List<Link>                  links;
    private final Bounds                      bounds;

    private ResearchMapPlan(Map<Identifier, Spot> nodes, Map<Constellation, Name> names, Map<Identifier, Identifier> parents, Map<Identifier, Double> reach,
                            Map<Identifier, Double> rest, List<Link> links, Bounds bounds)
    {
        this.rest = rest;
        this.nodes = nodes;
        this.names = names;
        this.parents = parents;
        this.reach = reach;
        this.links = links;
        this.bounds = bounds;
    }

    public Bounds bounds()
    {
        return bounds;
    }

    /** Every branch, one per requirement found in the tree and one from the eye for each research that requires nothing. */
    public List<Link> links()
    {
        return links;
    }

    public Map<Identifier, Spot> nodes()
    {
        return nodes;
    }

    public Map<Constellation, Name> names()
    {
        return names;
    }

    /** The branch a research hangs from, or null when it grows from the eye. */
    public Identifier parentOf(Identifier id)
    {
        return parents.get(id);
    }

    /** How far a research sits beyond the eye's rim. */
    public double reachOf(Identifier id)
    {
        return reach.get(id);
    }

    /** How long a research's branch is meant to be, longer for the outer grapes of a bunch. */
    public double restOf(Identifier id)
    {
        return rest.get(id);
    }

    public static Identifier parentOf(Research research, Map<Identifier, Research> tree)
    {
        return research.requires().stream().filter(tree::containsKey).findFirst().orElse(null);
    }

    public static ResearchMapPlan plan(Map<Identifier, Research> tree, Frame frame)
    {
        return new Planner(new TreeMap<>(tree), frame).plan();
    }

    /**
     * Where the eye may sit along one axis of the screen, so that the map can be panned until either edge shows, or stays put showing all of it when it
     * fits. Returns the lowest and highest screen position of the eye.
     *
     * @param mapMin  the map's lowest point around the eye
     * @param mapMax  the map's highest point
     * @param viewMin where the screen shows the map from
     * @param viewMax and up to
     * @param margin  dark kept beyond the map's edge when panned all the way
     */
    public static int[] eyeRange(int mapMin, int mapMax, int viewMin, int viewMax, int margin)
    {
        int first = viewMin + margin - mapMin;
        int second = viewMax - margin - mapMax;
        return new int[] { Math.min(first, second), Math.max(first, second) };
    }

    private static final class Planner
    {
        private final Map<Identifier, Research> tree;
        private final Frame                     frame;
        private final List<Identifier>          ids;
        private final Map<Identifier, Integer>  index = new HashMap<>();
        private final int                       count;
        private final int[]                     parent;
        private final int[][]                   children;
        private final double[]                  span;
        private final int[]                     bunch;
        private final double[]                  turn;
        private final double[]                  rest;
        private final boolean[]                 hungOut;
        private final int[]                     size;
        private final double                    half;

        Planner(TreeMap<Identifier, Research> tree, Frame frame)
        {
            this.tree = tree;
            this.frame = frame;
            this.ids = List.copyOf(tree.keySet());
            this.count = ids.size();
            this.half = frame.nodeSize() / 2D;
            for (int i = 0; i < count; i++)
                index.put(ids.get(i), i);

            parent = new int[count];
            var below = new ArrayList<List<Integer>>();
            for (int i = 0; i < count; i++)
                below.add(new ArrayList<>());
            for (int i = 0; i < count; i++)
            {
                var above = parentOf(tree.get(ids.get(i)), tree);
                parent[i] = above == null || leadsBack(above, ids.get(i)) ? -1 : index.get(above);
                if (parent[i] >= 0)
                    below.get(parent[i]).add(i);
            }

            // A research's own constellation comes first among its branches and the others after, so a constellation growing off several researches stays together
            children = new int[count][];
            for (int i = 0; i < count; i++)
            {
                var own = constellationOf(i);
                children[i] = below.get(i).stream()
                        .sorted(Comparator.<Integer, Boolean>comparing(child -> constellationOf(child) != own).thenComparing(this::constellationOf).thenComparing(ids::get))
                        .mapToInt(Integer::intValue).toArray();
            }
            bunch = new int[count];
            turn = new double[count];
            rest = new double[count];
            hungOut = new boolean[count];
            Arrays.fill(bunch, -1);
            Arrays.fill(rest, REACH);
            for (int i = 0; i < count; i++)
                bunch(i);
            span = new double[count];
            size = new int[count];
            for (int i = 0; i < count; i++)
            {
                if (parent[i] < 0)
                    measure(i);
            }
        }

        /** Whether following requirements up from one research comes round to another, as a broken data pack may have it. */
        private boolean leadsBack(Identifier from, Identifier to)
        {
            var seen = new HashSet<Identifier>();
            for (var at = from; at != null && seen.add(at); at = parentOf(tree.get(at), tree))
            {
                if (at.equals(to))
                    return true;
            }
            return false;
        }

        private Constellation constellationOf(int i)
        {
            return tree.get(ids.get(i)).constellation();
        }

        /**
         * Hangs a wide fan's branches as a bunch of grapes. Each grape hangs near or out: out when more grows beyond it, so that has room to, and near
         * otherwise, unless the grape before it is near already. Each keeps its own turn from the bunch's middle, in the order the fan lays them, each as
         * far round from the one before as keeps them {@link #GRAPE_GAP} apart and lets an outer grape's branch pass between the two nearer ones beside it.
         * Two outer grapes side by side need the most room, so the grapes leading on further are spread between those leading nowhere first.
         */
        private void bunch(int i)
        {
            int run = children[i].length;
            if (run < GRAPE_FAN)
                return;
            children[i] = interleave(children[i]);
            var near = new boolean[run];
            boolean nearBefore = false;
            for (int k = 0; k < run; k++)
            {
                near[k] = children[children[i][k]].length == 0 && !nearBefore;
                nearBefore = near[k];
            }

            // The bunch hangs as close in as it can while its grapes keep GRAPE_GAP apart within GRAPE_ARC, further out when they need more room
            double nearRest = REACH;
            double[] gaps = new double[run];
            while (true)
            {
                double farRest = farRest(nearRest);
                double arc = 0;
                for (int k = 1; k < run; k++)
                {
                    gaps[k] = grapeGap(near[k - 1] ? nearRest : farRest, near[k] ? nearRest : farRest, near[k - 1] || near[k] ? nearRest : 0);
                    arc += gaps[k];
                }
                if (arc <= GRAPE_ARC)
                {
                    // Settling draws the grapes round the mean of their headings, so the turns are counted from that mean rather than the arc's middle:
                    // with uneven gaps the two differ, and the bunch would turn a little further every round
                    var turns = new double[run];
                    double at = arc / 2;
                    double sin = 0;
                    double cos = 0;
                    for (int k = 0; k < run; k++)
                    {
                        at -= gaps[k];
                        turns[k] = at;
                        sin += Math.sin(at);
                        cos += Math.cos(at);
                    }
                    double middle = Math.atan2(sin, cos);
                    for (int k = 0; k < run; k++)
                    {
                        int grape = children[i][k];
                        bunch[grape] = children[i][0];
                        turn[grape] = turns[k] - middle;
                        rest[grape] = near[k] ? nearRest : farRest;
                        hungOut[grape] = !near[k];
                    }
                    return;
                }
                nearRest += 1;
            }
        }

        /** How far out the outer row of a bunch hangs: where a grape sits GRAPE_GAP from two inner grapes as close together as they may be. */
        private static double farRest(double nearRest)
        {
            return nearRest * Math.cos(Math.asin(GRAPE_GAP / 2 / nearRest)) + GRAPE_GAP * Math.sqrt(3) / 2;
        }

        /**
         * The least turn between two neighbouring grapes hung at these lengths: far enough apart for GRAPE_GAP between them, and when one is an inner grape,
         * far enough round for the outer one's branch to pass it with half of GRAPE_GAP to spare.
         */
        private static double grapeGap(double first, double second, double inner)
        {
            double apart = (first * first + second * second - GRAPE_GAP * GRAPE_GAP) / (2 * first * second);
            double gap = Math.acos(Math.clamp(apart, -1, 1));
            if (inner > 0 && first != second)
                gap = Math.max(gap, Math.asin(Math.min(1, GRAPE_GAP / 2 / inner)));
            return gap;
        }

        /**
         * Spreads the grapes that lead on further between those that lead nowhere, within each constellation, so that two outer grapes seldom hang side by
         * side, where they need the most room.
         */
        private int[] interleave(int[] grapes)
        {
            var sorted = new ArrayList<Integer>();
            int from = 0;
            while (from < grapes.length)
            {
                int to = from;
                while (to < grapes.length && constellationOf(grapes[to]) == constellationOf(grapes[from]))
                    to++;
                var leading = new ArrayList<Integer>();
                var leaves = new ArrayList<Integer>();
                for (int k = from; k < to; k++)
                    (children[grapes[k]].length > 0 ? leading : leaves).add(grapes[k]);
                // Each leading grape goes into its own slot between leaves, spread evenly, any left over at the end
                int slots = leaves.size() + 1;
                var into = new int[leading.size()];
                for (int m = 0; m < leading.size(); m++)
                    into[m] = leading.size() <= slots ? (int) ((m + 0.5) * slots / leading.size()) : Math.min(m, slots - 1);
                int next = 0;
                for (int slot = 0; slot < slots; slot++)
                {
                    while (next < into.length && into[next] == slot)
                        sorted.add(leading.get(next++));
                    if (slot < leaves.size())
                        sorted.add(leaves.get(slot));
                }
                from = to;
            }
            return sorted.stream().mapToInt(Integer::intValue).toArray();
        }

        private boolean outer(int i)
        {
            return hungOut[i];
        }

        private void measure(int i)
        {
            size[i] = 1;
            for (int child : children[i])
            {
                measure(child);
                span[i] += share(child);
                size[i] += size[child];
            }
            span[i] = Math.max(1, span[i]);
        }

        /** How much of its parent's wedge a research takes. */
        private double share(int i)
        {
            return bunch[i] >= 0 && children[i].length == 0 ? GRAPE_SHARE : span[i];
        }

        ResearchMapPlan plan()
        {
            var x = new double[count];
            var y = new double[count];
            fan(firstSlice(x, y), x, y);

            var constellations = new TreeMap<Constellation, List<Integer>>();
            for (int i = 0; i < count; i++)
                constellations.computeIfAbsent(constellationOf(i), key -> new ArrayList<>()).add(i);
            var named = List.copyOf(constellations.keySet());
            var members = new int[named.size()][];
            var nameHalfW = new double[named.size()];
            var nameHalfH = new double[named.size()];
            for (int name = 0; name < named.size(); name++)
            {
                members[name] = constellations.get(named.get(name)).stream().mapToInt(Integer::intValue).toArray();
                nameHalfW[name] = frame.nameWidths().getOrDefault(named.get(name), 40) / 2D;
                nameHalfH[name] = frame.nameHeight() / 2D;
            }

            // The branch a research carries straight on into is the one with the most beyond it
            var heir = new int[count];
            for (int i = 0; i < count; i++)
            {
                heir[i] = -1;
                for (int child : children[i])
                {
                    if (!outer(child) && (heir[i] < 0 || size[child] > size[heir[i]]))
                        heir[i] = child;
                }
            }

            var settle = new ResearchMapSettle(frame, parent, heir, new ResearchMapSettle.Grapes(rest, bunch, turn), x, y, members, nameHalfW, nameHalfH);
            settle.run();
            var plan = lay(settle, named, nameHalfW, nameHalfH);
            if (ThresholdPlace.hasRoom(plan, frame))
                return plan;
            // A map so close round the eye that no threshold fits over it parts there, and only there, for one. A branch may run over the spot it parted
            // from, so it tries along the rim too, and keeps the map that seats a threshold nearest the eye
            var best = plan;
            double nearest = Double.MAX_VALUE;
            for (int across : ThresholdPlace.partings(frame))
            {
                settle.clear(across, ThresholdPlace.overEye(frame));
                var parted = lay(settle, named, nameHalfW, nameHalfH);
                double away = ThresholdPlace.seatAway(parted, frame);
                if (away >= nearest)
                    continue;
                best = parted;
                nearest = away;
            }
            return best;
        }

        /** The plan as the map has settled, on whole units, with its branches routed and its names placed. */
        private ResearchMapPlan lay(ResearchMapSettle settle, List<Constellation> named, double[] nameHalfW, double[] nameHalfH)
        {
            var x = new double[count];
            var y = new double[count];
            for (int i = 0; i < count; i++)
            {
                x[i] = Math.round(settle.x(i));
                y[i] = Math.round(settle.y(i));
            }

            var nodes = new TreeMap<Identifier, Spot>();
            var parents = new HashMap<Identifier, Identifier>();
            var reach = new HashMap<Identifier, Double>();
            var rests = new HashMap<Identifier, Double>();
            for (int i = 0; i < count; i++)
            {
                nodes.put(ids.get(i), new Spot((int) x[i], (int) y[i]));
                rests.put(ids.get(i), rest[i]);
                reach.put(ids.get(i), settle.reach(x[i], y[i]));
                if (parent[i] >= 0)
                    parents.put(ids.get(i), ids.get(parent[i]));
            }

            var routes = new ResearchMapRoutes(frame, parent, children, x, y);
            routes.route();
            var links = new ArrayList<Link>();
            for (int i = 0; i < count; i++)
            {
                var id = ids.get(i);
                var research = tree.get(id);
                if (parent[i] >= 0 || research.requires().isEmpty())
                    links.add(new Link(parent[i] < 0 ? null : ids.get(parent[i]), id, routes.xs(i), routes.ys(i)));
                for (var required : research.requires().stream().filter(tree::containsKey).sorted().toList())
                {
                    int from = index.get(required);
                    if (from == parent[i])
                        continue;
                    var xs = new float[LINK_PIECES + 1];
                    var ys = new float[LINK_PIECES + 1];
                    ResearchMapRoutes.extra(x[from], y[from], x[i], y[i], required.compareTo(id) < 0, xs, ys);
                    links.add(new Link(required, id, xs, ys));
                }
            }

            var names = new TreeMap<Constellation, Name>();
            for (int name = 0; name < named.size(); name++)
                names.put(named.get(name), place(settle.nameX[name], settle.nameY[name], nameHalfW[name], nameHalfH[name], x, y, links, List.copyOf(names.values())));

            int minX = (int) -Math.ceil(frame.eyeHalfWidth());
            int maxX = (int) Math.ceil(frame.eyeHalfWidth());
            int minY = (int) -Math.ceil(frame.eyeHalfHeight());
            int maxY = (int) Math.ceil(frame.eyeHalfHeight());
            for (var node : nodes.values())
            {
                minX = Math.min(minX, node.x() - frame.nodeSize() / 2);
                maxX = Math.max(maxX, node.x() + frame.nodeSize() / 2);
                minY = Math.min(minY, node.y() - frame.nodeSize() / 2);
                maxY = Math.max(maxY, node.y() + frame.nodeSize() / 2);
            }
            for (var name : names.values())
            {
                minX = Math.min(minX, name.x());
                maxX = Math.max(maxX, name.x() + name.width());
                minY = Math.min(minY, name.y());
                maxY = Math.max(maxY, name.y() + name.height());
            }
            return new ResearchMapPlan(nodes, names, parents, reach, rests, List.copyOf(links), new Bounds(minX, minY, maxX, maxY));
        }

        /**
         * Fans the tree out on rings around the eye. Each research growing from the eye gets a wedge sized by what grows beyond it, and each research's branches
         * share its wedge, narrowed to what it can see past its own ring, which is what keeps any two branches from crossing.
         */
        private void fan(double first, double[] x, double[] y)
        {
            var roots = new ArrayList<Integer>();
            for (int i = 0; i < count; i++)
            {
                if (parent[i] < 0)
                    roots.add(i);
            }
            roots.sort(Comparator.<Integer, Constellation>comparing(this::constellationOf).thenComparing(ids::get));
            double total = roots.stream().mapToDouble(root -> span[root] + SLICE_GAP).sum();
            double base = Math.max(frame.eyeHalfWidth(), frame.eyeHalfHeight()) + frame.nodeSize() + GAP;

            double high = Double.NaN;
            for (int root : roots)
            {
                double width = (span[root] + SLICE_GAP) / total * Math.PI * 2;
                if (Double.isNaN(high))
                    high = first + width / 2;
                double pad = width * SLICE_GAP / 2 / (span[root] + SLICE_GAP);
                fan(root, high - width + pad, high - pad, base, x, y);
                high -= width;
            }
        }

        /**
         * Where the first wedge points. Names taller than a research have to stay in sight on a screen wider than it is high, so a map with such names is
         * turned until its longest lines of researches lie to the sides.
         */
        private double firstSlice(double[] x, double[] y)
        {
            if (frame.nameHeight() <= frame.nodeSize())
                return FIRST_SLICE;
            double flattest = Double.MAX_VALUE;
            double best = FIRST_SLICE;
            for (int turn = 0; turn < SLICE_TURNS; turn++)
            {
                double first = FIRST_SLICE + turn * Math.PI * 2 / SLICE_TURNS;
                fan(first, x, y);
                double high = Arrays.stream(y).max().orElse(0) - Arrays.stream(y).min().orElse(0);
                if (high < flattest - 0.01)
                {
                    flattest = high;
                    best = first;
                }
            }
            return best;
        }

        /** Places one research in the middle of its wedge on its ring, then shares out what it can see of the next ring among its branches. */
        private void fan(int i, double low, double high, double radius, double[] x, double[] y)
        {
            double angle = (low + high) / 2;
            x[i] = Math.cos(angle) * radius;
            y[i] = Math.sin(angle) * radius;

            double next = radius + RING_STEP;
            double sight = Math.acos(radius / next) * WEDGE_SHARE;
            double from = Math.min(high, angle + sight);
            double width = from - Math.max(low, angle - sight);
            for (int child : children[i])
            {
                double share = width * share(child) / span[i];
                fan(child, from - share, from, next, x, y);
                from -= share;
            }
        }

        /** The free place for a name nearest to where it settled: off every research, branch and other name, and off the eye. */
        private Name place(double middleX, double middleY, double halfW, double halfH, double[] x, double[] y, List<Link> links, List<Name> taken)
        {
            int width = (int) Math.round(halfW * 2);
            int height = (int) Math.round(halfH * 2);
            int left = (int) Math.round(middleX - halfW);
            int top = (int) Math.round(middleY - halfH);
            boolean tall = height > frame.nodeSize();
            int spanTop = (int) Math.floor(Math.max(-TALL_SIGHT, Math.min(-frame.eyeHalfHeight(), Arrays.stream(y).min().orElse(0) - half)));
            int spanBottom = (int) Math.ceil(Math.min(TALL_SIGHT, Math.max(frame.eyeHalfHeight(), Arrays.stream(y).max().orElse(0) + half)));
            Name best = null;
            int bestOff = Integer.MAX_VALUE;
            for (int ring = 0; ring <= NAME_SEARCH; ring += NAME_STEP)
            {
                // Any place on this ring or beyond is further than the best one is worth
                if (best != null && (!tall || ring * ring >= bestOff))
                    return best;
                for (int dx = -ring; dx <= ring; dx += NAME_STEP)
                {
                    for (int dy = -ring; dy <= ring; dy += Math.abs(dx) == ring ? NAME_STEP : Math.max(NAME_STEP, ring * 2))
                    {
                        int off = dx * dx + dy * dy;
                        if (tall)
                        {
                            int out = TALL_ASIDE * (Math.max(0, spanTop - (top + dy)) + Math.max(0, top + dy + height - spanBottom));
                            off += out * out;
                        }
                        if (off < bestOff && free(left + dx, top + dy, width, height, x, y, links, taken))
                        {
                            best = new Name(left + dx, top + dy, width, height);
                            bestOff = off;
                        }
                    }
                }
            }
            return best != null ? best : new Name(left, top, width, height);
        }

        private boolean free(int left, int top, int width, int height, double[] x, double[] y, List<Link> links, List<Name> taken)
        {
            double middleX = left + width / 2D;
            double middleY = top + height / 2D;
            if (ResearchMapSettle.touchesEye(frame, middleX, middleY, width / 2D, height / 2D))
                return false;
            for (int i = 0; i < count; i++)
            {
                if (Math.abs(x[i] - middleX) < width / 2D + half + NAME_CLEAR && Math.abs(y[i] - middleY) < height / 2D + half + NAME_CLEAR)
                    return false;
            }
            for (var name : taken)
            {
                if (left < name.x() + name.width() + NAME_CLEAR && name.x() < left + width + NAME_CLEAR
                        && top < name.y() + name.height() + NAME_CLEAR && name.y() < top + height + NAME_CLEAR)
                    return false;
            }
            for (var link : links)
            {
                for (int piece = 0; piece < link.xs().length; piece++)
                {
                    if (Math.abs(link.xs()[piece] - middleX) < width / 2D + NAME_CLEAR && Math.abs(link.ys()[piece] - middleY) < height / 2D + NAME_CLEAR)
                        return false;
                }
            }
            return true;
        }
    }
}
