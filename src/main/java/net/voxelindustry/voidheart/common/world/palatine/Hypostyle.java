package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.ints.IntRBTreeSet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/**
 * The decks of a Hypostyle, worked out before anything is laid. The hall is cut into square cells, a column standing in the middle of each. Its levels lie at the storeys the lanes open on and between them, never more than two storeys apart, a storey under the lowest mouth and over the highest, over the floor two storeys under the lowest. Each cell holds one deck, on a field drawn between the mouths' levels, each mouth's own nearest it, and stirred, so the decks step from one level to the next across the hall as terraces hung between the columns, open to the floor under them; over some cells a second deck lies higher. Flights climb along the lines between the cells from one level to the next, or past one to the level over it, cutting their way up through any deck over them, drawn at random until every deck, mouth and the floor are joined, then as many again in part, so the ways loop.
 */
final class Hypostyle
{
    /** Half the hall's clear width, as the Carceri's, so its walls end short of the bridges flown round the node. */
    static final int RADIUS = 100;
    static final int CELL = 20;
    static final int CELLS = 2 * RADIUS / CELL;
    /** The radius of a column's shaft. */
    static final int COLUMN = 3;
    static final int WALK_HALF = 2;
    /** The flats at each end of a flight. */
    private static final int FLAT = 3;
    /** The most a flight climbs past a level between, so a level no deck lies on is climbed past. */
    private static final int MAX_RISE = 3 * Palatine.STOREY;
    /** Between one candidate flight's foot and the next along a line. */
    private static final int STEP = 4;
    /** Flights cutting up through a deck are drawn less often than those climbing in the open. */
    private static final double THROUGH_WEIGHT = 1.6;
    private static final double EXTRA_SHARE = 0.5;
    private static final double EXTRA_CHANCE = 0.5;
    /** Points per side of the coarse grids the decks' heights are stirred by. */
    private static final int LATTICE = 4;
    /** How many levels the field may be stirred up or down. */
    private static final double STIR = 1.4;
    /** How fast a mouth's pull on the field falls off with distance, in cells. */
    private static final double FALLOFF = 3;
    /** Over how many cells, of a hundred, a second deck lies higher, and how many levels higher. */
    private static final double SECOND_SHARE = 0.3;
    private static final int SECOND_LIFT = 2;
    /** How many cells in from a wall a mouth's deck reaches at first, its porch the first. Each time the hall is left unjoined every apron reaches a cell further and stacks decks from its mouth's level to the field's, under or over it, climbed inside. */
    private static final int APRON = 2;
    private static final int ATTEMPTS = 4;

    /** A lane's mouth in one of the hall's walls, the low one along its axis or the high one, and the cells along that wall it opens over. */
    record Mouth(Lane lane, int side, int level, int[] cells)
    {
    }

    private record Candidate(CellPlanner.Walk walk, int va, int vb, boolean through)
    {
    }

    private record Drawn(Candidate candidate, double weight)
    {
    }

    final int centreX;
    final int centreZ;
    /** The first block of the hall along each axis, the low wall's inner face. */
    final int minX;
    final int minZ;
    /** Feet height on each level, low to high, the floor first. */
    final int[] levels;
    final int top;
    /** The top of the tallest gallery meeting the hall. */
    final int laneTop;
    /** Where the ceiling's beams spring. */
    final int spring;
    final List<Mouth> mouths = new ArrayList<>();
    final List<CellPlanner.Walk> flights = new ArrayList<>();
    /** Whether every mouth and the floor were joined. */
    boolean joined;

    /** Each cell's deck, by level, and the level of its second deck or -1. */
    private final int[] first = new int[CELLS * CELLS];
    private final int[] second = new int[CELLS * CELLS];
    /** The levels a mouth's stacked apron holds decks between over a cell, or an empty range. */
    private final int[] stackLow = new int[CELLS * CELLS];
    private final int[] stackHigh = new int[CELLS * CELLS];
    /** The cells before a mouth, where no column stands, by the axes of the lanes they open: no flight is laid across one, nor along the lines through one's middle. */
    private final int[] porch = new int[CELLS * CELLS];
    /** Decks taken out, by {@code cell * levels + level}: over a porch, or never joined. */
    private final BitSet cut = new BitSet();
    /** Decks a mouth opens onto, kept whatever is cut. */
    private final BitSet kept = new BitSet();
    private int[][] component;
    private int components;
    private int[] parents;

    Hypostyle(long seed, NodePos node, List<Lane> rows, List<Lane> columns, PalatineRandom random)
    {
        centreX = node.centreX();
        centreZ = node.centreZ();
        minX = centreX - RADIUS;
        minZ = centreZ - RADIUS;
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
        int lowest = storeys.firstInt();
        int highest = storeys.lastInt();
        storeys.add(lowest - 1);
        storeys.add(lowest - 2);
        if (highest + 1 <= Palatine.MAX_STOREY)
            storeys.add(highest + 1);
        int[] sorted = storeys.toIntArray();
        for (int index = 1; index < sorted.length; index++)
        {
            for (int storey = sorted[index - 1] + 2; storey < sorted[index]; storey += 2)
                storeys.add(storey);
        }
        levels = storeys.intStream().map(Palatine::floorY).toArray();
        top = levels.length - 1;
        laneTop = tallest;
        spring = Math.max(levels[top] + 2 * Palatine.STOREY, laneTop + 12);

        for (var lane : rows)
            mouthsOf(lane, lane.floorAt(seed, node.i()));
        for (var lane : columns)
            mouthsOf(lane, lane.floorAt(seed, node.j()));
        var grid = new double[LATTICE * LATTICE];
        var upper = new double[LATTICE * LATTICE];
        for (int index = 0; index < grid.length; index++)
        {
            grid[index] = PalatineRandom.unit(random.nextLong());
            upper[index] = PalatineRandom.unit(random.nextLong());
        }
        var aprons = new int[mouths.size()];
        Arrays.fill(aprons, APRON);
        var stacked = new boolean[mouths.size()];
        for (int attempt = 0; attempt < ATTEMPTS; attempt++)
        {
            Arrays.fill(porch, 0);
            cut.clear();
            kept.clear();
            flights.clear();
            decks(grid, upper, aprons, stacked);
            porches();
            lay(random);
            if (joined)
                break;
            for (int mouth = 0; mouth < mouths.size(); mouth++)
            {
                aprons[mouth]++;
                stacked[mouth] = true;
            }
        }
    }

    int cell(int a, int b)
    {
        return a * CELLS + b;
    }

    /** The first block of cell column {@code a}, along x, or row {@code b}, along z, from the hall's low wall; the last cell takes the odd block before the far wall. */
    int cellStart(int index)
    {
        return index * CELL;
    }

    int cellEnd(int index)
    {
        return index == CELLS - 1 ? 2 * RADIUS : index * CELL + CELL - 1;
    }

    int columnX(int a)
    {
        return minX + a * CELL + CELL / 2;
    }

    int columnZ(int b)
    {
        return minZ + b * CELL + CELL / 2;
    }

    /** The x of the line between cell columns {@code line - 1} and {@code line}, along z; or the z of the line between rows, along x. */
    int lineAt(int line, Lane.Axis across)
    {
        return (across == Lane.Axis.X ? minX : minZ) + line * CELL;
    }

    boolean hasColumn(int cell)
    {
        return porch[cell] == 0;
    }

    boolean porch(int cell)
    {
        return porch[cell] != 0;
    }

    /** Whether a deck lies over this cell at this level; the floor lies under all of them. */
    boolean deck(int cell, int level)
    {
        if (level == 0)
            return true;
        int index = cell * levels.length + level;
        if (kept.get(index))
            return true;
        return (level == first[cell] || level == second[cell] || level >= stackLow[cell] && level <= stackHigh[cell]) && !cut.get(index);
    }

    /** The level a mouth opens on, from its floor. */
    private int levelOf(int floor)
    {
        return Arrays.binarySearch(levels, floor);
    }

    private static int indexOf(int offset)
    {
        return Math.clamp(Math.floorDiv(offset, CELL), 0, CELLS - 1);
    }

    private void mouthsOf(Lane lane, int floor)
    {
        int level = levelOf(floor);
        var axis = lane.axis();
        int min = axis == Lane.Axis.X ? minZ : minX;
        int first = indexOf(lane.innerMin() - min);
        int last = indexOf(lane.innerMax() - min);
        for (int side : new int[] { -1, 1 })
        {
            int wall = side < 0 ? 0 : CELLS - 1;
            var cells = new int[last - first + 1];
            for (int across = first; across <= last; across++)
                cells[across - first] = axis == Lane.Axis.X ? cell(wall, across) : cell(across, wall);
            mouths.add(new Mouth(lane, side, level, cells));
        }
    }

    /** The cells a mouth's deck must reach, its porch and the apron behind it. */
    private List<Integer> apron(Mouth mouth, int depths)
    {
        var axis = mouth.lane().axis();
        var cells = new ArrayList<Integer>();
        for (int cell : mouth.cells())
        {
            int a = cell / CELLS;
            int b = cell % CELLS;
            for (int depth = 0; depth < Math.min(depths, CELLS); depth++)
            {
                int step = -mouth.side() * depth;
                cells.add(axis == Lane.Axis.X ? cell(a + step, b) : cell(a, b + step));
            }
        }
        return cells;
    }

    /**
     * Each cell's deck: on the mean of the mouths' levels, each weighted by how near it opens, stirred up or down by a coarse grid of noise, held within a level of each mouth's more one for every cell from it, then lowered wherever it stands more than a level over a neighbour, so the decks step a level at a time; on a second grid a second deck some levels higher over a share of the cells. Every mouth's apron holds the deck it opens onto.
     */
    private void decks(double[] grid, double[] upper, int[] aprons, boolean[] stacked)
    {
        Arrays.fill(stackLow, Integer.MAX_VALUE);
        Arrays.fill(stackHigh, -1);
        var field = new int[CELLS * CELLS];
        for (int a = 0; a < CELLS; a++)
        {
            for (int b = 0; b < CELLS; b++)
            {
                double sum = 0;
                double weights = 0;
                int floor = Integer.MIN_VALUE;
                int ceiling = Integer.MAX_VALUE;
                for (var mouth : mouths)
                {
                    double nearest = Double.MAX_VALUE;
                    int steps = Integer.MAX_VALUE;
                    for (int cell : mouth.cells())
                    {
                        nearest = Math.min(nearest, Math.hypot(cell / CELLS - a, cell % CELLS - b));
                        steps = Math.min(steps, Math.abs(cell / CELLS - a) + Math.abs(cell % CELLS - b));
                    }
                    double weight = Math.pow(1 + nearest, -FALLOFF);
                    sum += weight * mouth.level();
                    weights += weight;
                    floor = Math.max(floor, mouth.level() - 1 - steps);
                    ceiling = Math.min(ceiling, mouth.level() + 1 + steps);
                }
                double u = a * (LATTICE - 1) / (double) (CELLS - 1);
                double v = b * (LATTICE - 1) / (double) (CELLS - 1);
                double stir = (sample(grid, u, v) * 2 - 1) * STIR;
                long level = Math.round(sum / weights + stir);
                level = floor <= ceiling ? Math.clamp(level, floor, ceiling) : (floor + ceiling) / 2;
                int cell = cell(a, b);
                field[cell] = (int) Math.clamp(level, 1, top);
                second[cell] = sample(upper, u, v) > 1 - SECOND_SHARE ? 0 : -1;
            }
        }
        for (boolean changed = true; changed; )
        {
            changed = false;
            for (int a = 0; a < CELLS; a++)
            {
                for (int b = 0; b < CELLS; b++)
                {
                    int cell = cell(a, b);
                    for (int[] step : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } })
                    {
                        int na = a + step[0];
                        int nb = b + step[1];
                        if (na >= 0 && nb >= 0 && na < CELLS && nb < CELLS && field[cell] > field[cell(na, nb)] + 1)
                        {
                            field[cell] = field[cell(na, nb)] + 1;
                            changed = true;
                        }
                    }
                }
            }
        }
        for (int cell = 0; cell < field.length; cell++)
        {
            first[cell] = field[cell];
            int lifted = field[cell] + SECOND_LIFT;
            second[cell] = second[cell] == 0 && lifted <= top ? lifted : -1;
        }
        for (int index = 0; index < mouths.size(); index++)
        {
            var mouth = mouths.get(index);
            for (int cell : apron(mouth, aprons[index]))
            {
                kept.set(cell * levels.length + mouth.level());
                if (!stacked[index])
                    continue;
                stackLow[cell] = Math.min(stackLow[cell], Math.min(first[cell], mouth.level()));
                stackHigh[cell] = Math.max(stackHigh[cell], Math.max(first[cell], mouth.level()));
            }
        }
    }

    private static double sample(double[] grid, double u, double v)
    {
        int u0 = Math.min((int) Math.floor(u), LATTICE - 2);
        int v0 = Math.min((int) Math.floor(v), LATTICE - 2);
        double fu = smooth(u - u0);
        double fv = smooth(v - v0);
        double a = grid[u0 * LATTICE + v0] * (1 - fv) + grid[u0 * LATTICE + v0 + 1] * fv;
        double b = grid[(u0 + 1) * LATTICE + v0] * (1 - fv) + grid[(u0 + 1) * LATTICE + v0 + 1] * fv;
        return a * (1 - fu) + b * fu;
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    /** Over every mouth's porch the decks that would cross its opening are taken out, so a gallery opens into the hall its full height. */
    private void porches()
    {
        for (var mouth : mouths)
        {
            int floor = levels[mouth.level()];
            int opening = floor + mouth.lane().storeys() * Palatine.STOREY + 2;
            for (int cell : mouth.cells())
            {
                porch[cell] |= 1 << mouth.lane().axis().ordinal();
                for (int level = mouth.level() + 1; level <= top; level++)
                {
                    if (levels[level] - Palatine.DECK < opening)
                        cut.set(cell * levels.length + level);
                }
            }
        }
    }

    private void components()
    {
        component = new int[levels.length][CELLS * CELLS];
        components = 0;
        var queue = new int[CELLS * CELLS];
        for (int level = 0; level <= top; level++)
        {
            Arrays.fill(component[level], -1);
            for (int start = 0; start < CELLS * CELLS; start++)
            {
                if (component[level][start] >= 0 || !deck(start, level))
                    continue;
                int id = components++;
                int head = 0;
                int tail = 0;
                queue[tail++] = start;
                component[level][start] = id;
                while (head < tail)
                {
                    int cell = queue[head++];
                    int a = cell / CELLS;
                    int b = cell % CELLS;
                    for (int[] step : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } })
                    {
                        int na = a + step[0];
                        int nb = b + step[1];
                        if (na < 0 || nb < 0 || na >= CELLS || nb >= CELLS)
                            continue;
                        int next = cell(na, nb);
                        if (component[level][next] < 0 && deck(next, level))
                        {
                            component[level][next] = id;
                            queue[tail++] = next;
                        }
                    }
                }
            }
        }
    }

    /** The component of the deck beside a line at this point along it, on either side, or -1 if neither cell holds one. */
    private int beside(Lane.Axis axis, int line, int u, int level)
    {
        int along = indexOf(u - (axis == Lane.Axis.X ? minX : minZ));
        for (int across = line - 1; across <= line; across++)
        {
            int cell = axis == Lane.Axis.X ? cell(along, across) : cell(across, along);
            if (deck(cell, level))
                return component[level][cell];
        }
        return -1;
    }

    /** Whether a stretch of a line runs across before a mouth or through the middle of its porch, and whether it runs under any deck at this level on either side. */
    private boolean[] runsBeside(Lane.Axis axis, int line, int u0, int u1, int level)
    {
        boolean blocked = false;
        boolean under = false;
        int min = axis == Lane.Axis.X ? minX : minZ;
        int along = 1 << axis.ordinal();
        for (int index = indexOf(u0 - min); index <= indexOf(u1 - min); index++)
        {
            int[] sides = new int[2];
            for (int across = line - 1; across <= line; across++)
            {
                int cell = axis == Lane.Axis.X ? cell(index, across) : cell(across, index);
                sides[across - line + 1] = porch[cell];
                blocked |= (porch[cell] & ~along) != 0;
                under |= deck(cell, level);
            }
            blocked |= (sides[0] & sides[1] & along) != 0;
        }
        return new boolean[] { blocked, under };
    }

    private List<Candidate> candidates()
    {
        var candidates = new ArrayList<Candidate>();
        for (var axis : Lane.Axis.values())
        {
            var across = axis == Lane.Axis.X ? Lane.Axis.Z : Lane.Axis.X;
            int min = axis == Lane.Axis.X ? minX : minZ;
            for (int line = 1; line < CELLS; line++)
            {
                int v = lineAt(line, across);
                for (int level = 0; level < top; level++)
                {
                    for (int upper = level + 1; upper <= Math.min(level + 2, top); upper++)
                    {
                        int rise = levels[upper] - levels[level];
                        if (upper > level + 1 && rise > MAX_RISE)
                            continue;
                        int run = rise + 2 * FLAT;
                        for (int from = min + 1; from + run - 1 <= min + 2 * RADIUS - 1; from += STEP)
                        {
                            int to = from + run - 1;
                            var beside = runsBeside(axis, line, from, to, upper);
                            if (beside[0])
                                continue;
                            for (boolean lowAtFrom : new boolean[] { true, false })
                            {
                                int va = beside(axis, line, lowAtFrom ? from : to, level);
                                int vb = beside(axis, line, lowAtFrom ? to : from, upper);
                                if (va < 0 || vb < 0)
                                    continue;
                                var walk = new CellPlanner.Walk(axis, from, to, v, WALK_HALF, levels[level], levels[upper], lowAtFrom);
                                candidates.add(new Candidate(walk, va, vb, beside[1] && cutsThrough(walk, upper)));
                            }
                        }
                    }
                }
            }
        }
        return candidates;
    }

    /** Whether a flight's last treads, below the deck it climbs to, rise under a deck beside the line rather than in the open. */
    private boolean cutsThrough(CellPlanner.Walk walk, int level)
    {
        int line = Math.floorDiv(walk.across() - (walk.axis() == Lane.Axis.X ? minZ : minX), CELL);
        int bottom = levels[level] - Palatine.DECK - 4;
        for (int u = walk.from(); u <= walk.to(); u++)
        {
            if (walk.feetAt(u) < bottom || walk.feetAt(u) >= levels[level])
                continue;
            int along = indexOf(u - (walk.axis() == Lane.Axis.X ? minX : minZ));
            for (int across = line - 1; across <= line; across++)
            {
                int cell = walk.axis() == Lane.Axis.X ? cell(along, across) : cell(across, along);
                if (deck(cell, level))
                    return true;
            }
        }
        return false;
    }

    /** Draws the flights, cuts every deck left unjoined and says whether every mouth was joined. */
    private void lay(PalatineRandom random)
    {
        components();
        var candidates = candidates();
        parents = new int[components];
        for (int vertex = 0; vertex < components; vertex++)
            parents[vertex] = vertex;
        var order = new ArrayList<Drawn>();
        for (var candidate : candidates)
        {
            double weight = PalatineRandom.unit(random.nextLong());
            order.add(new Drawn(candidate, candidate.through() ? weight * THROUGH_WEIGHT : weight));
        }
        order.sort(Comparator.comparingDouble(Drawn::weight));
        var chosen = new ArrayList<Candidate>();
        for (var drawn : order)
        {
            var candidate = drawn.candidate();
            if (find(candidate.va()) == find(candidate.vb()) || !fits(candidate.walk()))
                continue;
            flights.add(candidate.walk());
            chosen.add(candidate);
            union(candidate.va(), candidate.vb());
            if (chosen.size() == components - 1)
                break;
        }
        int root = find(component[0][0]);
        joined = true;
        for (var mouth : mouths)
            joined &= find(component[mouth.level()][mouth.cells()[0]]) == root;
        flights.clear();
        for (var candidate : chosen)
        {
            if (find(candidate.va()) == root)
                flights.add(candidate.walk());
        }
        for (int level = 1; level <= top; level++)
        {
            for (int cell = 0; cell < CELLS * CELLS; cell++)
            {
                int id = component[level][cell];
                int index = cell * levels.length + level;
                if (id >= 0 && find(id) != root && !kept.get(index))
                    cut.set(index);
            }
        }

        int budget = (int) Math.round(flights.size() * EXTRA_SHARE);
        for (var drawn : order)
        {
            if (budget <= 0)
                break;
            var candidate = drawn.candidate();
            if (find(candidate.va()) != root || find(candidate.vb()) != root || !random.chance(EXTRA_CHANCE) || !fits(candidate.walk()))
                continue;
            flights.add(candidate.walk());
            budget--;
        }
        components();
    }

    /** The decks of one level joined as one, by its cells; -1 where none lies. */
    int componentOf(int cell, int level)
    {
        return component[level][cell];
    }

    private boolean fits(CellPlanner.Walk walk)
    {
        for (var other : flights)
        {
            if (other.axis() == walk.axis() && other.across() == walk.across() ? Carceri.clashes(walk, other) : other.axis() != walk.axis() && walk.meets(other))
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
