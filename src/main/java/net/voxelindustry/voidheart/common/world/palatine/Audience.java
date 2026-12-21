package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.ints.IntRBTreeSet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The tiers of an Audience, worked out before anything is laid. It is the largest single volume of the halls: its court lies on the abyss's top, its vault springs under the world's top, and nothing stands in it but the empty seat at its middle, turned the way the far Seat lies. Tiers ring its walls at every storey a lane opens on, and between them wherever two would stand more than three storeys apart, down to the court; a tier is cut where it would cross a taller mouth's opening above that mouth's own tier. Flights hang along the walls in front of the tiers, each from one tier to the next, drawn at random until every stretch of every tier is joined to the court, those before a mouth's opening last, then some more beside them.
 */
final class Audience
{
    /** Half the hall's clear width: its walls end short of the stair halls where the lanes climb between nodes. */
    static final int RADIUS = 108;
    /** How deep a tier reaches in from its wall. */
    static final int TIER = 12;
    static final int WALK_HALF = 2;
    /** The flats at each end of a flight. */
    static final int FLAT = 3;
    /** The court, on the abyss's top, the lowest anything walkable is laid. */
    static final int FLOOR = Palatine.ABYSS_TOP;
    /** Where the vault springs, as high as the world leaves room for its corbels, roof and crown. */
    static final int SPRING = Palatine.MAX_Y - 64;
    /** Blocks to a unit of the far Seat's shape, which the empty seat repeats in small. */
    static final double SEAT_SCALE = 0.4;
    /** How far a flight keeps from either end of its wall, clear of the tiers and flights along the walls across. */
    private static final int CORNER = TIER + 8;
    /** The most storeys two tiers stand apart, so a flight between them fits along a wall. */
    private static final int MOST_APART = 3;
    /** Between one candidate flight's foot and the next along a wall. */
    private static final int STEP = 4;
    /** Flights hung before a mouth's opening are drawn last, only where nothing else joins its tiers, since they stand in its view out. */
    private static final double BEFORE_MOUTH_WEIGHT = 4;
    private static final double EXTRA_SHARE = 0.6;
    private static final double EXTRA_CHANCE = 0.5;
    private static final int COURT = 0;

    /** A lane's mouth in one of the walls, the low one along its axis or the high one. */
    record Mouth(Lane lane, int side, int level)
    {
        Wall wall()
        {
            return new Wall(lane.axis(), side);
        }
    }

    /** One of the four walls, by the axis it faces along and its side: its tiers and flights run across that axis. */
    record Wall(Lane.Axis normal, int side)
    {
        Lane.Axis along()
        {
            return normal == Lane.Axis.X ? Lane.Axis.Z : Lane.Axis.X;
        }
    }

    /** A stretch of one tier along one wall between the cuts in it, from {@code u0} to {@code u1} along the wall. */
    record Stretch(int level, Wall wall, int u0, int u1)
    {
    }

    private record Candidate(CellPlanner.Walk walk, Wall wall, int va, int vb, boolean beforeMouth)
    {
    }

    private record Drawn(Candidate candidate, double weight)
    {
    }

    static final List<Wall> WALLS = List.of(new Wall(Lane.Axis.X, -1), new Wall(Lane.Axis.X, 1), new Wall(Lane.Axis.Z, -1), new Wall(Lane.Axis.Z, 1));

    final int centreX;
    final int centreZ;
    /** Feet height on each level, low to high, the court first. */
    final int[] levels;
    final int top;
    /** The top of the tallest gallery meeting the hall. */
    final int laneTop;
    final List<Mouth> mouths = new ArrayList<>();
    final List<CellPlanner.Walk> flights = new ArrayList<>();
    /** Every stretch of every tier but the court, with whether it was joined to the court. */
    final List<Stretch> stretches = new ArrayList<>();
    final boolean[] reached;
    /** The axis the seat's back turns toward along, and on which side, the way the far Seat lies on its bearing. */
    final Lane.Axis facing;
    final int facingSide;
    /** Whether every mouth was joined to the court. */
    boolean joined;

    private int[] parents;

    Audience(long seed, NodePos node, List<Lane> rows, List<Lane> columns, PalatineRandom random)
    {
        centreX = node.centreX();
        centreZ = node.centreZ();
        var storeys = new IntRBTreeSet();
        int tallest = Integer.MIN_VALUE;
        for (var lane : rows)
        {
            storeys.add(lane.storeyAt(seed, node.i()));
            tallest = Math.max(tallest, lane.floorAt(seed, node.i()) + lane.storeys() * Palatine.STOREY);
        }
        for (var lane : columns)
        {
            storeys.add(lane.storeyAt(seed, node.j()));
            tallest = Math.max(tallest, lane.floorAt(seed, node.j()) + lane.storeys() * Palatine.STOREY);
        }
        storeys.add(Math.floorDiv(FLOOR, Palatine.STOREY));
        int[] sorted = storeys.toIntArray();
        for (int index = 1; index < sorted.length; index++)
        {
            int gap = sorted[index] - sorted[index - 1];
            int pieces = Math.ceilDiv(gap, MOST_APART);
            for (int piece = 1; piece < pieces; piece++)
                storeys.add(sorted[index - 1] + Math.round((float) gap * piece / pieces));
        }
        levels = storeys.intStream().map(Palatine::floorY).toArray();
        top = levels.length - 1;
        laneTop = tallest;
        for (var lane : rows)
            mouthsOf(lane, lane.floorAt(seed, node.i()));
        for (var lane : columns)
            mouthsOf(lane, lane.floorAt(seed, node.j()));

        double bearing = PalatineSeat.bearing(seed);
        double aheadX = Math.sin(bearing);
        double aheadZ = -Math.cos(bearing);
        facing = Math.abs(aheadX) >= Math.abs(aheadZ) ? Lane.Axis.X : Lane.Axis.Z;
        facingSide = (facing == Lane.Axis.X ? aheadX : aheadZ) < 0 ? -1 : 1;

        stretches();
        reached = new boolean[stretches.size()];
        lay(random);
    }

    private void mouthsOf(Lane lane, int floor)
    {
        int level = java.util.Arrays.binarySearch(levels, floor);
        for (int side : new int[] { -1, 1 })
            mouths.add(new Mouth(lane, side, level));
    }

    /** The middle of the hall across a wall, along the way its tiers run. */
    int alongMiddle(Wall wall)
    {
        return wall.normal() == Lane.Axis.X ? centreZ : centreX;
    }

    /** The middle of the hall along a wall's normal. */
    int acrossMiddle(Wall wall)
    {
        return wall.normal() == Lane.Axis.X ? centreX : centreZ;
    }

    /** The first block of a wall, against its inner face. */
    int face(Wall wall)
    {
        return acrossMiddle(wall) + wall.side() * RADIUS;
    }

    /** A tier's innermost blocks along a wall. */
    int front(Wall wall)
    {
        return face(wall) - wall.side() * (TIER - 1);
    }

    /** Where a flight runs along a wall, its edge against the tiers' fronts. */
    int flightLine(Wall wall)
    {
        return front(wall) - wall.side() * (WALK_HALF + 1);
    }

    /** Whether the tier at a level is cut anywhere from {@code u0} to {@code u1} along a wall; the court never is. */
    boolean cutAt(int level, Wall wall, int u0, int u1)
    {
        if (level == COURT)
            return false;
        for (var mouth : mouths)
        {
            if (mouth.wall().equals(wall) && crosses(mouth, level) && u1 >= mouth.lane().outerMin() - 2 && u0 <= mouth.lane().outerMax() + 2)
                return true;
        }
        return false;
    }

    /** Whether a tier at this level would run across a mouth's opening, over the mouth's own floor. */
    private boolean crosses(Mouth mouth, int level)
    {
        int floor = levels[mouth.level()];
        int y = levels[level];
        return y > floor && y - Palatine.DECK <= floor + mouth.lane().clearHeight() - 1;
    }

    /** Each tier's stretches along each wall, between its cuts. */
    private void stretches()
    {
        for (int level = 1; level <= top; level++)
        {
            for (var wall : WALLS)
            {
                int min = alongMiddle(wall) - RADIUS;
                int max = alongMiddle(wall) + RADIUS;
                var cuts = new ArrayList<int[]>();
                for (var mouth : mouths)
                {
                    if (mouth.wall().equals(wall) && crosses(mouth, level))
                        cuts.add(new int[] { mouth.lane().outerMin() - 2, mouth.lane().outerMax() + 2 });
                }
                cuts.sort(Comparator.comparingInt(cut -> cut[0]));
                int start = min;
                for (int[] cut : cuts)
                {
                    if (cut[0] > start)
                        stretches.add(new Stretch(level, wall, start, cut[0] - 1));
                    start = Math.max(start, cut[1] + 1);
                }
                if (start <= max)
                    stretches.add(new Stretch(level, wall, start, max));
            }
        }
    }

    /** The stretch of a tier holding everything from {@code u0} to {@code u1} along a wall, as a vertex: the court for level 0, -1 for none. */
    private int vertex(int level, Wall wall, int u0, int u1)
    {
        if (level == COURT)
            return COURT;
        for (int index = 0; index < stretches.size(); index++)
        {
            var stretch = stretches.get(index);
            if (stretch.level() == level && stretch.wall().equals(wall) && stretch.u0() <= u0 && stretch.u1() >= u1)
                return index + 1;
        }
        return -1;
    }

    private List<Candidate> candidates()
    {
        var candidates = new ArrayList<Candidate>();
        for (int level = 1; level <= top; level++)
        {
            int low = levels[level - 1];
            int high = levels[level];
            int length = high - low + 2 * FLAT;
            for (var wall : WALLS)
            {
                int min = alongMiddle(wall) - RADIUS + CORNER;
                int max = alongMiddle(wall) + RADIUS - CORNER;
                for (int u = min; u + length - 1 <= max; u += STEP)
                {
                    boolean beforeMouth = crossesMouth(wall, u, u + length - 1, low, high);
                    for (boolean lowAtFrom : new boolean[] { true, false })
                    {
                        int lowFlat = lowAtFrom ? u : u + length - FLAT;
                        int highFlat = lowAtFrom ? u + length - FLAT : u;
                        int va = vertex(level - 1, wall, lowFlat, lowFlat + FLAT - 1);
                        int vb = vertex(level, wall, highFlat, highFlat + FLAT - 1);
                        if (va < 0 || vb < 0)
                            continue;
                        var walk = new CellPlanner.Walk(wall.along(), u, u + length - 1, flightLine(wall), WALK_HALF, low, high, lowAtFrom);
                        candidates.add(new Candidate(walk, wall, va, vb, beforeMouth));
                    }
                }
            }
        }
        return candidates;
    }

    /** Whether a flight from {@code u0} to {@code u1} along a wall, between two heights, would pass before any mouth's opening in it. */
    private boolean crossesMouth(Wall wall, int u0, int u1, int low, int high)
    {
        for (var mouth : mouths)
        {
            if (!mouth.wall().equals(wall))
                continue;
            var lane = mouth.lane();
            int floor = levels[mouth.level()];
            if (u1 + 1 >= lane.outerMin() - 2 && u0 - 1 <= lane.outerMax() + 2 && high + 4 >= floor && low - Palatine.DECK - 2 <= floor + lane.clearHeight())
                return true;
        }
        return false;
    }

    private void lay(PalatineRandom random)
    {
        var candidates = candidates();
        int vertices = stretches.size() + 1;
        parents = new int[vertices];
        for (int vertex = 0; vertex < vertices; vertex++)
            parents[vertex] = vertex;
        // Corners join a tier's stretches along two walls, since no mouth opens near one
        for (int level = 1; level <= top; level++)
        {
            for (int sx : new int[] { -1, 1 })
            {
                for (int sz : new int[] { -1, 1 })
                {
                    var alongX = new Wall(Lane.Axis.X, sx);
                    var alongZ = new Wall(Lane.Axis.Z, sz);
                    int z = centreZ + sz * RADIUS;
                    int x = centreX + sx * RADIUS;
                    int a = vertex(level, alongX, z, z);
                    int b = vertex(level, alongZ, x, x);
                    if (a > 0 && b > 0)
                        union(a, b);
                }
            }
        }
        var order = new ArrayList<Drawn>();
        for (var candidate : candidates)
        {
            double weight = PalatineRandom.unit(random.nextLong());
            order.add(new Drawn(candidate, candidate.beforeMouth() ? weight * BEFORE_MOUTH_WEIGHT : weight));
        }
        order.sort(Comparator.comparingDouble(Drawn::weight));
        int chosen = 0;
        for (var drawn : order)
        {
            var candidate = drawn.candidate();
            if (find(candidate.va()) == find(candidate.vb()) || !fits(candidate))
                continue;
            flights.add(candidate.walk());
            union(candidate.va(), candidate.vb());
            chosen++;
        }
        int root = find(COURT);
        int budget = (int) Math.round(chosen * EXTRA_SHARE);
        for (var drawn : order)
        {
            if (budget <= 0)
                break;
            var candidate = drawn.candidate();
            if (find(candidate.va()) != root || candidate.beforeMouth() || !random.chance(EXTRA_CHANCE) || !fits(candidate))
                continue;
            flights.add(candidate.walk());
            budget--;
        }
        for (int index = 0; index < stretches.size(); index++)
            reached[index] = find(index + 1) == root;
        joined = true;
        for (var mouth : mouths)
        {
            int middle = mouth.lane().middle();
            int vertex = vertex(mouth.level(), mouth.wall(), middle, middle);
            joined &= vertex >= 0 && find(vertex) == root;
        }
    }

    /** Whether a flight keeps clear of those already hung along its wall. */
    private boolean fits(Candidate candidate)
    {
        var walk = candidate.walk();
        for (var other : flights)
        {
            if (other.axis() == walk.axis() && other.across() == walk.across() && Carceri.clashes(walk, other))
                return false;
        }
        return true;
    }

    /** Whether a flight lands on a tier at this level within {@code u0} to {@code u1} along a wall: no column may stand before it there. */
    boolean landsAt(int level, Wall wall, int u0, int u1)
    {
        int y = levels[level];
        for (var walk : flights)
        {
            if (walk.axis() != wall.along() || walk.across() != flightLine(wall))
                continue;
            int lowFlat = walk.lowAtFrom() ? walk.from() : walk.to() - FLAT + 1;
            int highFlat = walk.lowAtFrom() ? walk.to() - FLAT + 1 : walk.from();
            if (walk.low() == y && u1 >= lowFlat && u0 <= lowFlat + FLAT - 1)
                return true;
            if (walk.high() == y && u1 >= highFlat && u0 <= highFlat + FLAT - 1)
                return true;
        }
        return false;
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
