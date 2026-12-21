package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.ints.IntRBTreeSet;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/**
 * The lattice of a Carceri, one vault of crossing stairs, worked out before anything is laid. Piers stand wherever two of its lines cross: the lines its lanes run on, so every mouth looks down a row of them, and lines between. Levels lie every half storey from the vault's floor to under its vault. Between neighbouring piers bridges and flights are flown at random, first enough to join every mouth and the floor, so the way between any two winds through the lattice, then as many again beside them, crossing the first above and below, joining it again or ending at a landing, or at a false door in a wall, that leads nowhere.
 */
final class Carceri
{
    /** Half the vault's clear width, so its walls end short of the bridges flown round the node. */
    static final int RADIUS = 100;
    /** Between one level and the next. */
    static final int LIFT = Palatine.STOREY / 2;
    static final int PIER_HALF = 6;
    /** How far a pier's ledge reaches out from its faces. */
    static final int LEDGE = 3;
    /** How far a mouth's balcony, or a false door's, reaches into the vault. */
    static final int BALCONY = 6;
    static final int WALK_HALF = 2;
    static final int SPUR_HALF = 4;
    /** A false door's height over its balcony. */
    static final int DOOR = 24;
    /** The deepest a ceiling beam's arch springs from under the vault. */
    static final int BEAM = 12;
    /** How far over the highest level the vault springs. */
    private static final int CEILING_CLEAR = 28;
    /** How close a pier's middle may stand to a wall. */
    private static final int EDGE = 26;
    private static final int SPACING = 52;
    /** The closest a line laid out toward a wall may stand to the one before it. */
    private static final int CLOSEST = 40;
    /** The closest two lines may stand and still fly a flight of one level between their piers' ledges. */
    private static final int TIGHTEST = LIFT + 2 + 2 * (PIER_HALF + LEDGE);
    /** Bridges are drawn less often than flights while the ways are first joined, so the vault is mostly stairs. */
    private static final double BRIDGE_WEIGHT = 1.6;
    private static final double EXTRA_SHARE = 0.6;
    private static final double EXTRA_CHANCE = 0.5;
    private static final double SPUR_CHANCE = 0.12;
    private static final double HIGHER_CHANCE = 0.5;
    private static final int ATTEMPTS = 8;
    /** Every pier's foot on the vault's floor is one place, the floor itself. */
    private static final int FLOOR = 0;

    /** A lane's mouth in one of the vault's walls, the low one along its axis or the high one. */
    record Mouth(Lane lane, int side, int level)
    {
    }

    /** A balcony against a wall at a line's end, before a false door. */
    record Spur(Lane.Axis axis, int side, int across, int y)
    {
    }

    /** A bridge or flight as it was flown, with the piers at its ends, -1 for a wall. */
    record Flown(CellPlanner.Walk walk, int pierAtFrom, int pierAtTo)
    {
    }

    /** A stretch of a line between two neighbouring piers, or between the outermost pier and a wall, where a walk may be flown. */
    private record Segment(Lane.Axis axis, int across, int from, int to, int a, int b)
    {
        int length()
        {
            return to - from + 1;
        }
    }

    private record Candidate(int segment, CellPlanner.Walk walk, int va, int vb, boolean joins)
    {
    }

    private record Drawn(Candidate candidate, double weight)
    {
    }

    final int centreX;
    final int centreZ;
    /** The x of each line running along z, low to high. */
    final int[] xs;
    /** The z of each line running along x, low to high. */
    final int[] zs;
    /** Feet height on the vault's floor, level 0. */
    final int floor;
    /** The highest level. */
    final int top;
    /** The top of the tallest gallery meeting the vault. */
    final int laneTop;
    /** Where the vault's ceiling springs, its corbels climbing from here. */
    final int spring;
    final List<Mouth> mouths = new ArrayList<>();
    final List<Flown> flown = new ArrayList<>();
    final List<Spur> spurs = new ArrayList<>();
    /** Which piers have a ledge at which level, by {@code pier * (top + 1) + level}. */
    final BitSet ledges = new BitSet();
    /** Whether every mouth and the floor were joined. */
    boolean joined;

    private final List<Segment> segments = new ArrayList<>();
    private final List<List<CellPlanner.Walk>> placed = new ArrayList<>();
    private int lattice;
    private int[] parents;

    Carceri(long seed, NodePos node, List<Lane> rows, List<Lane> columns, PalatineRandom random)
    {
        centreX = node.centreX();
        centreZ = node.centreZ();
        xs = lines(columns, centreX);
        zs = lines(rows, centreZ);
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        int tallest = Integer.MIN_VALUE;
        for (var lane : rows)
        {
            int storey = lane.storeyAt(seed, node.i());
            lowest = Math.min(lowest, storey);
            highest = Math.max(highest, storey);
            tallest = Math.max(tallest, Palatine.floorY(storey) + lane.storeys() * Palatine.STOREY);
        }
        for (var lane : columns)
        {
            int storey = lane.storeyAt(seed, node.j());
            lowest = Math.min(lowest, storey);
            highest = Math.max(highest, storey);
            tallest = Math.max(tallest, Palatine.floorY(storey) + lane.storeys() * Palatine.STOREY);
        }
        floor = Palatine.floorY(lowest - 1);
        laneTop = tallest;
        int wanted = (Palatine.floorY(highest) - floor) / LIFT + 2 + (random.chance(HIGHER_CHANCE) ? 2 : 0);
        top = Math.max(wanted, (laneTop - floor) / LIFT - 1);
        spring = Math.max(levelY(top) + CEILING_CLEAR, laneTop + BEAM + 2);
        for (var lane : rows)
        {
            for (int side : new int[] { -1, 1 })
                mouths.add(new Mouth(lane, side, (lane.floorAt(seed, node.i()) - floor) / LIFT));
        }
        for (var lane : columns)
        {
            for (int side : new int[] { -1, 1 })
                mouths.add(new Mouth(lane, side, (lane.floorAt(seed, node.j()) - floor) / LIFT));
        }
        lay(random);
    }

    int levelY(int level)
    {
        return floor + level * LIFT;
    }

    int piers()
    {
        return xs.length * zs.length;
    }

    int pierX(int pier)
    {
        return xs[pier / zs.length];
    }

    int pierZ(int pier)
    {
        return zs[pier % zs.length];
    }

    boolean hasLedge(int pier, int level)
    {
        return ledges.get(pier * (top + 1) + level);
    }

    /**
     * The lines across the vault along one axis, as offsets from its middle: one through each lane's middle, others laid out toward the walls and between lines too far apart, or between the only two, none closer to a wall than {@link #EDGE}.
     */
    private static int[] lines(List<Lane> lanes, int centre)
    {
        var lines = new IntRBTreeSet();
        for (var lane : lanes)
            lines.add(lane.middle() - centre);
        int lowest = EDGE - RADIUS;
        int highest = RADIUS - EDGE;
        while (lines.firstInt() - lowest >= CLOSEST)
            lines.add(Math.max(lines.firstInt() - SPACING, lowest));
        while (highest - lines.lastInt() >= CLOSEST)
            lines.add(Math.min(lines.lastInt() + SPACING, highest));
        for (boolean split = true; split; )
        {
            split = false;
            int[] sorted = lines.toIntArray();
            for (int index = 1; index < sorted.length && !split; index++)
            {
                // Two lines alone are split whenever they can be, since a lattice that narrow fills its few stretches before its ways can climb
                int widest = sorted.length < 3 ? TIGHTEST * 2 : SPACING * 8 / 5 + 1;
                if (sorted[index] - sorted[index - 1] >= widest)
                {
                    lines.add(Math.floorDiv(sorted[index - 1] + sorted[index], 2));
                    split = true;
                }
            }
        }
        int[] absolute = lines.toIntArray();
        for (int index = 0; index < absolute.length; index++)
            absolute[index] += centre;
        return absolute;
    }

    private int pier(int ix, int iz)
    {
        return ix * zs.length + iz;
    }

    private int vertex(int pier, int level)
    {
        return level == 0 ? FLOOR : 1 + pier * top + level - 1;
    }

    private int mouthVertex(int mouth)
    {
        return 1 + piers() * top + mouth;
    }

    private void segments()
    {
        int reach = PIER_HALF + LEDGE;
        int nx = xs.length;
        int nz = zs.length;
        for (int iz = 0; iz < nz; iz++)
        {
            for (int ix = 0; ix + 1 < nx; ix++)
                segments.add(new Segment(Lane.Axis.X, zs[iz], xs[ix] + reach, xs[ix + 1] - reach - 1, pier(ix, iz), pier(ix + 1, iz)));
        }
        for (int ix = 0; ix < nx; ix++)
        {
            for (int iz = 0; iz + 1 < nz; iz++)
                segments.add(new Segment(Lane.Axis.Z, xs[ix], zs[iz] + reach, zs[iz + 1] - reach - 1, pier(ix, iz), pier(ix, iz + 1)));
        }
        lattice = segments.size();
        for (int iz = 0; iz < nz; iz++)
        {
            segments.add(new Segment(Lane.Axis.X, zs[iz], centreX - RADIUS + BALCONY, xs[0] - reach - 1, -1, pier(0, iz)));
            segments.add(new Segment(Lane.Axis.X, zs[iz], xs[nx - 1] + reach, centreX + RADIUS - BALCONY, pier(nx - 1, iz), -1));
        }
        for (int ix = 0; ix < nx; ix++)
        {
            segments.add(new Segment(Lane.Axis.Z, xs[ix], centreZ - RADIUS + BALCONY, zs[0] - reach - 1, -1, pier(ix, 0)));
            segments.add(new Segment(Lane.Axis.Z, xs[ix], zs[nz - 1] + reach, centreZ + RADIUS - BALCONY, pier(ix, nz - 1), -1));
        }
        for (int index = 0; index < segments.size(); index++)
            placed.add(new ArrayList<>());
    }

    /** The stretch from a wall to the outermost pier on the line through {@code across}, at the low wall or the high one. */
    private int wallSegment(Lane.Axis axis, int across, int side)
    {
        int[] lines = axis == Lane.Axis.X ? zs : xs;
        int index = java.util.Arrays.binarySearch(lines, across);
        int start = axis == Lane.Axis.X ? lattice : lattice + 2 * zs.length;
        return start + 2 * index + (side > 0 ? 1 : 0);
    }

    private CellPlanner.Walk walk(Segment segment, int low, int high, boolean lowAtFrom)
    {
        return new CellPlanner.Walk(segment.axis(), segment.from(), segment.to(), segment.across(), WALK_HALF, levelY(low), levelY(high), lowAtFrom);
    }

    private Candidate candidate(int index, int low, int high, boolean lowAtFrom, boolean joins)
    {
        var segment = segments.get(index);
        int atFrom = lowAtFrom ? low : high;
        int atTo = lowAtFrom ? high : low;
        return new Candidate(index, walk(segment, low, high, lowAtFrom), vertex(segment.a(), atFrom), vertex(segment.b(), atTo), joins);
    }

    private List<Candidate> candidates()
    {
        var candidates = new ArrayList<Candidate>();
        for (int index = 0; index < lattice; index++)
        {
            int length = segments.get(index).length();
            for (int level = 0; level <= top; level++)
            {
                if (level > 0)
                    candidates.add(candidate(index, level, level, true, true));
                for (int rise = 1; rise <= 2; rise++)
                {
                    if (level + rise > top || length < rise * LIFT + 2)
                        continue;
                    candidates.add(candidate(index, level, level + rise, true, rise == 1));
                    candidates.add(candidate(index, level, level + rise, false, rise == 1));
                }
            }
        }
        return candidates;
    }

    private void lay(PalatineRandom random)
    {
        segments();
        var candidates = candidates();
        int vertices = mouthVertex(mouths.size());
        var chosen = new ArrayList<Candidate>();
        for (int attempt = 0; attempt < ATTEMPTS && !joined; attempt++)
        {
            chosen.clear();
            for (var list : placed)
                list.clear();
            parents = new int[vertices];
            for (int vertex = 0; vertex < vertices; vertex++)
                parents[vertex] = vertex;
            for (int index = 0; index < mouths.size(); index++)
            {
                var mouth = mouths.get(index);
                int wall = wallSegment(mouth.lane().axis(), mouth.lane().middle(), mouth.side());
                var segment = segments.get(wall);
                int pier = mouth.side() < 0 ? segment.b() : segment.a();
                var candidate = new Candidate(wall, walk(segment, mouth.level(), mouth.level(), true), mouthVertex(index), vertex(pier, mouth.level()), true);
                placed.get(wall).add(candidate.walk());
                chosen.add(candidate);
                union(candidate.va(), candidate.vb());
            }
            var order = new ArrayList<Drawn>();
            for (var candidate : candidates)
            {
                if (!candidate.joins())
                    continue;
                double weight = PalatineRandom.unit(random.nextLong());
                order.add(new Drawn(candidate, candidate.walk().low() == candidate.walk().high() ? weight * BRIDGE_WEIGHT : weight));
            }
            order.sort(Comparator.comparingDouble(Drawn::weight));
            // The ways grow only out of what a mouth or the floor already reaches, so no walk is spent joining piers to each other far from any way, which in a lattice of few piers fills its stretches before the mouths meet
            var live = new boolean[vertices];
            live[FLOOR] = true;
            for (int index = 0; index < mouths.size(); index++)
                live[find(mouthVertex(index))] = true;
            var waiting = new ArrayList<>(order);
            for (boolean grew = true; grew && !joined; )
            {
                grew = false;
                for (var iterator = waiting.iterator(); iterator.hasNext() && !joined; )
                {
                    var candidate = iterator.next().candidate();
                    int a = find(candidate.va());
                    int b = find(candidate.vb());
                    if (a == b)
                    {
                        iterator.remove();
                        continue;
                    }
                    if (!live[a] && !live[b])
                        continue;
                    iterator.remove();
                    if (!fits(candidate.segment(), candidate.walk()))
                        continue;
                    placed.get(candidate.segment()).add(candidate.walk());
                    chosen.add(candidate);
                    union(a, b);
                    live[find(a)] = true;
                    grew = true;
                    joined = allJoined();
                }
            }
        }

        var kept = prune(chosen, vertices);
        for (var list : placed)
            list.clear();
        for (var candidate : kept)
            placed.get(candidate.segment()).add(candidate.walk());
        var reached = new boolean[vertices];
        for (var candidate : kept)
        {
            reached[candidate.va()] = true;
            reached[candidate.vb()] = true;
        }
        extras(random, candidates, kept, reached);
        spurs(random, reached);
        for (int index = 0; index < segments.size(); index++)
        {
            var segment = segments.get(index);
            for (var walk : placed.get(index))
            {
                flown.add(new Flown(walk, segment.a(), segment.b()));
                ledge(segment.a(), walk.feetAt(walk.from()));
                ledge(segment.b(), walk.feetAt(walk.to()));
            }
        }
    }

    private void ledge(int pier, int feet)
    {
        int level = (feet - floor) / LIFT;
        if (pier >= 0 && level > 0)
            ledges.set(pier * (top + 1) + level);
    }

    /** What was chosen that joins the floor, less every branch reaching no mouth. */
    private List<Candidate> prune(List<Candidate> chosen, int vertices)
    {
        int root = find(FLOOR);
        var kept = new ArrayList<Candidate>();
        for (var candidate : chosen)
        {
            if (find(candidate.va()) == root)
                kept.add(candidate);
        }
        var degree = new int[vertices];
        for (var candidate : kept)
        {
            degree[candidate.va()]++;
            degree[candidate.vb()]++;
        }
        int firstMouth = mouthVertex(0);
        for (boolean pruned = true; pruned; )
        {
            pruned = false;
            for (var iterator = kept.iterator(); iterator.hasNext(); )
            {
                var candidate = iterator.next();
                boolean leafA = candidate.va() != FLOOR && candidate.va() < firstMouth && degree[candidate.va()] == 1;
                boolean leafB = candidate.vb() != FLOOR && candidate.vb() < firstMouth && degree[candidate.vb()] == 1;
                if (!leafA && !leafB)
                    continue;
                iterator.remove();
                degree[candidate.va()]--;
                degree[candidate.vb()]--;
                pruned = true;
            }
        }
        return kept;
    }

    /** More walks beside the ways first laid, each from somewhere already reached, crossing them, joining them again or leading on to nowhere. */
    private void extras(PalatineRandom random, List<Candidate> candidates, List<Candidate> kept, boolean[] reached)
    {
        int budget = (int) Math.round(kept.size() * EXTRA_SHARE);
        var order = new ArrayList<Drawn>();
        for (var candidate : candidates)
            order.add(new Drawn(candidate, PalatineRandom.unit(random.nextLong())));
        order.sort(Comparator.comparingDouble(Drawn::weight));
        for (var drawn : order)
        {
            var candidate = drawn.candidate();
            if (budget <= 0)
                break;
            if (!reached[candidate.va()] && !reached[candidate.vb()])
                continue;
            if (!fits(candidate.segment(), candidate.walk()))
                continue;
            if (!random.chance(EXTRA_CHANCE))
                continue;
            placed.get(candidate.segment()).add(candidate.walk());
            reached[candidate.va()] = true;
            reached[candidate.vb()] = true;
            budget--;
        }
    }

    /** Now and then a bridge from an outermost pier's ledge to a balcony against the wall, before a door carved blind. */
    private void spurs(PalatineRandom random, boolean[] reached)
    {
        int highest = spring - BEAM - DOOR - 4;
        for (int index = lattice; index < segments.size(); index++)
        {
            var segment = segments.get(index);
            int side = segment.a() < 0 ? -1 : 1;
            int pier = side < 0 ? segment.b() : segment.a();
            for (int level = 2; level <= top; level++)
            {
                if (!random.chance(SPUR_CHANCE) || !reached[vertex(pier, level)])
                    continue;
                int y = levelY(level);
                if (y > highest || inMouth(segment.axis(), side, segment.across(), y) || nearSpur(segment.axis(), side, segment.across(), y))
                    continue;
                var walk = walk(segment, level, level, true);
                if (!fits(index, walk))
                    continue;
                placed.get(index).add(walk);
                spurs.add(new Spur(segment.axis(), side, segment.across(), y));
            }
        }
    }

    /** Whether a false door's balcony and carving here would fall in a mouth's opening. */
    private boolean inMouth(Lane.Axis axis, int side, int across, int y)
    {
        for (var mouth : mouths)
        {
            var lane = mouth.lane();
            if (lane.axis() != axis || mouth.side() != side)
                continue;
            if (lane.outerMax() + 2 < across - SPUR_HALF - 4 || lane.outerMin() - 2 > across + SPUR_HALF + 4)
                continue;
            int bottom = levelY(mouth.level()) - Palatine.DECK - 2;
            int top = levelY(mouth.level()) + lane.storeys() * Palatine.STOREY + 2;
            if (y + DOOR + 2 >= bottom && y - Palatine.DECK - 2 <= top)
                return true;
        }
        return false;
    }

    private boolean nearSpur(Lane.Axis axis, int side, int across, int y)
    {
        for (var spur : spurs)
        {
            if (spur.axis() == axis && spur.side() == side && spur.across() == across && Math.abs(spur.y() - y) < DOOR + 8)
                return true;
        }
        return false;
    }

    private boolean fits(int segment, CellPlanner.Walk walk)
    {
        for (var other : placed.get(segment))
        {
            if (clashes(walk, other))
                return false;
        }
        return true;
    }

    /** Whether two walks along one stretch come within a slab and headroom of each other anywhere along it. */
    static boolean clashes(CellPlanner.Walk a, CellPlanner.Walk b)
    {
        for (int u = Math.max(a.from(), b.from()); u <= Math.min(a.to(), b.to()); u++)
        {
            if (Math.abs(a.feetAt(u) - b.feetAt(u)) <= Palatine.DECK + 3)
                return true;
        }
        return false;
    }

    private boolean allJoined()
    {
        int root = find(FLOOR);
        for (int index = 0; index < mouths.size(); index++)
        {
            if (find(mouthVertex(index)) != root)
                return false;
        }
        return true;
    }

    private int find(int vertex)
    {
        while (parents[vertex] != vertex)
        {
            parents[vertex] = parents[parents[vertex]];
            vertex = parents[vertex];
        }
        return vertex;
    }

    private void union(int a, int b)
    {
        parents[find(a)] = find(b);
    }
}
