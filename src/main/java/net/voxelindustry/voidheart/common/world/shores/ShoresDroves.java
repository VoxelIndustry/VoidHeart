package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.SplittableRandom;

/**
 * The drove roads a dominion's coffles walk, one from each moored world's tower out of its landward door, across the strand to the muster's road a little
 * seaward of its gatehouse. Each is a ragged track of trodden ash about three wide, levelled to steps of a block, kept clear of the wrecks and of what else
 * the pilgrims built, with a pale cairn on alternate sides about every {@link #CAIRN_EVERY} blocks of it, cover from the throne's light. Each holds how many
 * people its moored world has to send. The sealed dominion has no muster and so no roads. Pure.
 */
public final class ShoresDroves implements ShoresStructure
{
    /** The track's core either side of its middle, so three wide, and how far its ragged edge reaches now and then. */
    public static final int  HALF        = 1;
    static final int         RAGGED      = 2;
    static final float       RAGGED_ODDS = 0.35F;
    /** Over how many blocks past the track the land goes back to its own height. */
    public static final int  SHOULDER    = 2;
    /**
     * How far the track's middle keeps from anything else the pilgrims built, so its ragged edge is whole; its shoulders stop short of other works. A road
     * that can't find its way so keeps none.
     */
    static final int         CLEAR       = RAGGED + 1;
    public static final int  CAIRN_EVERY = 24;
    public static final int  CAIRN_HEIGHT = 3;
    /** How far a cairn's near side stands across from the track's middle, past its ragged edge. */
    static final int         CAIRN_OFF   = RAGGED + 1;
    /** No cairn this near either end, the tower's door or the muster's road. */
    static final int         CAIRN_ENDS  = 10;
    /** How far along the road a cairn moves from its place when it can't stand there. */
    static final int         CAIRN_SHIFT = 8;
    /** How far a cairn keeps from anything else the pilgrims built: its pad and the shoulder round it. */
    static final int         CAIRN_ROOM  = 1 + SHOULDER;
    public static final int  PEOPLE_LEAST = 10, PEOPLE_MOST = 16;
    /** Where a road meets the muster's, across from its axis: the first column past the road's paving, kerbs and stelae. */
    public static final int  JOIN_U      = 7;
    /** The deepest inland a road meets the muster's, a little seaward of the camp's wall, and the shallowest it may come down to for want of room. */
    static final int         JOIN_NEAREST = ShoresMuster.CAMP_START - 4;
    static final int         JOIN_FURTHEST = ShoresTerrain.STRAND - 24;
    /** The land a road may cross: inland of the tide's reach, and up past the camp's front, round its walls, where a wreck bars the strand. */
    static final int         SEA_EDGE    = ShoresTerrain.TIDE + 4;
    static final int         INLAND_EDGE = ShoresMuster.CAMP_START + 48;
    /** How far past its ends, along the coast, a road may wander to find its way round. */
    static final int         MARGIN      = 64;
    /** Within this of either end, nothing built nearby turns a road away, so it can reach its door and the muster's road. */
    static final int         ENDS_FREE   = 6;
    /** What a block of the road costs to walk, beyond its length: a block of rise or fall, and the land's lie, which makes it wander. */
    static final float       SLOPE_COST   = 3;
    static final float       MEANDER_COST = 1.4F;
    static final float       MEANDER_SCALE = 22;
    /** A road's bends are pulled straight over stretches of at most this many blocks where nothing stands in the way. */
    static final int         STRAIGHTEN  = 14;
    /** What a block of a road laid earlier costs to walk, against new ground, so a later road joins it rather than running beside it. */
    static final float       MERGE_COST  = 0.5F;

    private static final long DROVE_SALT   = 0xD7_0FE5L;
    private static final long MEANDER_SALT = 0x3EA7_D2L;
    private static final long RAGGED_SALT  = 0x7A66_EDL;
    private static final int  NONE         = ShoresTerrain.NONE;

    /**
     * One drove road.
     *
     * @param mooring which of its dominion's moorings it leaves from
     * @param walk    its middle, a block at a time from outside the tower's door to the muster's road: x, feet y and z, each a block's step from the last
     * @param cairns  each cairn's seaward west column: x, the height of its lowest block and z
     * @param people  how many people its moored world holds to send
     * @param side    which side of the muster's road it meets, -1 west or 1 east
     */
    public record Drove(int mooring, List<int[]> walk, List<int[]> cairns, int people, int side)
    {
        /** How far inland it meets the muster's road. */
        public int join()
        {
            return -walk.getLast()[2];
        }
    }

    private final int              dominion;
    private final List<Drove>      droves;
    /** By column: the top of the track, of a cairn's pad, or the blend of a shoulder. */
    private final Map<Long, Integer> track    = new HashMap<>();
    private final Map<Long, Integer> pads     = new HashMap<>();
    private final Map<Long, int[]>   shoulder = new HashMap<>();
    /** By column: the lowest block of a cairn and how high it stands there. */
    private final Map<Long, int[]>   cairnColumns = new HashMap<>();

    /**
     * @param before what levels the dominion's land ahead of the roads, which they are laid on
     */
    ShoresDroves(ShoresPlan plan, int dominion, List<ShoresStructure> before)
    {
        this.dominion = dominion;
        var muster = plan.muster(dominion);
        var moorings = plan.moorings(dominion).moorings();
        var laid = new ArrayList<Drove>();
        if (muster != null)
        {
            var random = new SplittableRandom(plan.seed() ^ DROVE_SALT ^ dominion * 0x9E37_79B9L);
            var others = new ArrayList<ShoresStructure>(before);
            others.add(plan.wrecks(dominion));
            var ground = new Ground(plan, before);
            for (int index = 0; index < moorings.size(); index++)
            {
                var mooring = moorings.get(index);
                int people = PEOPLE_LEAST + random.nextInt(PEOPLE_MOST - PEOPLE_LEAST + 1);
                if (mooring.snapped())
                    continue;
                var drove = lay(plan, muster, mooring, index, people, ground, others);
                if (drove != null)
                    laid.add(drove);
            }
        }
        droves = Collections.unmodifiableList(laid);
    }

    public int dominion()
    {
        return dominion;
    }

    public List<Drove> droves()
    {
        return droves;
    }

    /** The road leaving from one of the dominion's moorings, or null for one with none. */
    public @Nullable Drove from(int mooring)
    {
        for (var drove : droves)
        {
            if (drove.mooring() == mooring)
                return drove;
        }
        return null;
    }

    /** Whether a column lies on a road's track, where its walkers tread. */
    public boolean onTrack(int x, int z)
    {
        return track.containsKey(key(x, z));
    }

    // ---- The land under it

    @Override
    public int groundTop(int x, int z, int top)
    {
        if (top == NONE)
            return top;
        long key = key(x, z);
        var on = track.get(key);
        if (on != null)
            return on;
        var pad = pads.get(key);
        if (pad != null)
            return pad;
        var blend = shoulder.get(key);
        if (blend != null)
            return Math.round(blend[0] + (top - blend[0]) * blend[1] / (float) (SHOULDER + 1));
        return top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        long key = key(x, z);
        var on = track.get(key);
        if (on != null)
            return y == on ? ShoresBuild.TRACK : ShoresBuild.EMPTY;
        var cairn = cairnColumns.get(key);
        if (cairn != null)
            return y >= cairn[0] && y < cairn[0] + cairn[1] ? ShoresBuild.ASHLAR : ShoresBuild.EMPTY;
        return ShoresBuild.EMPTY;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        long key = key(x, z);
        var on = track.get(key);
        if (on != null)
            return new int[] { on, on };
        var cairn = cairnColumns.get(key);
        if (cairn != null)
            return new int[] { cairn[0], cairn[0] + cairn[1] - 1 };
        return null;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    // ---- Laying a road

    /** Where a road may go: the land before the roads level it, each column read once. */
    private static final class Ground
    {
        private final ShoresPlan              plan;
        private final List<ShoresStructure>   before;
        private final Map<Long, Integer>      tops = new HashMap<>();

        Ground(ShoresPlan plan, List<ShoresStructure> before)
        {
            this.plan = plan;
            this.before = before;
        }

        /** The land's own top, before anything levels it. */
        int land(int x, int z)
        {
            return ShoresTerrain.top(plan, x, z);
        }

        int top(int x, int z)
        {
            return tops.computeIfAbsent(key(x, z), key ->
            {
                int top = ShoresTerrain.top(plan, x, z);
                for (var structure : before)
                    top = structure.groundTop(x, z, top);
                return top;
            });
        }
    }

    private @Nullable Drove lay(ShoresPlan plan, ShoresMuster muster, ShoresMooring mooring, int index, int people, Ground ground,
                                       List<ShoresStructure> others)
    {
        int[] door = mooring.door();
        int startX = door[0];
        // Past the apron levelled round the tower, which the road leaves as the tower has it
        int startIn = -door[2] + 1 + ShoresMooring.APRON;
        int side = mooring.x() < muster.axis() ? -1 : 1;
        int endX = muster.axis() + side * JOIN_U;

        int west = Math.min(startX, endX) - MARGIN;
        int east = Math.max(startX, endX) + MARGIN;
        int south = SEA_EDGE;
        int north = INLAND_EDGE;
        if (startIn > north || startIn < south)
            return null;
        var grid = new Grid(west, east, south, north);

        // What stands where a road can't go, and what it must keep its distance from
        boolean[] hard = new boolean[grid.size()];
        boolean[] near = new boolean[grid.size()];
        // Its own tower's ground the road leaves untouched, but keeps no distance from, so it can leave the door
        boolean[] own = new boolean[grid.size()];
        for (int in = south; in <= north; in++)
        {
            for (int x = west; x <= east; x++)
            {
                int cell = grid.cell(x, in);
                if (ground.top(x, -in) == NONE)
                {
                    hard[cell] = true;
                    continue;
                }
                for (var other : others)
                {
                    if (other instanceof ShoresMoorings moorings)
                    {
                        for (var each : moorings.moorings())
                        {
                            if (each == mooring)
                                own[cell] |= each.inTowerGround(x, -in);
                            else if (each.span(x, -in) != null || each.inTowerGround(x, -in))
                                hard[cell] = true;
                        }
                    }
                    else if (other instanceof ShoresWrecks wrecks)
                    {
                        // A wreck's whole box, the ring of what it strewed included, is left as it lies
                        for (var wreck : wrecks.wrecks())
                        {
                            if (x >= wreck.minX() && x <= wreck.maxX() && -in >= wreck.minZ() && -in <= wreck.maxZ())
                                hard[cell] = true;
                        }
                    }
                    else if (other.builtSpan(x, -in) != null)
                        hard[cell] = true;
                }
            }
        }
        dilate(grid, hard, near, CLEAR);
        // A road laid earlier is joined where they meet, its cairns and their pads walked round
        boolean[] trodden = new boolean[grid.size()];
        int[] trackTop = new int[grid.size()];
        for (int in = south; in <= north; in++)
        {
            for (int x = west; x <= east; x++)
            {
                int cell = grid.cell(x, in);
                long key = key(x, -in);
                if (own[cell] || cairnColumns.containsKey(key) || pads.containsKey(key))
                    hard[cell] = true;
                else if (track.containsKey(key))
                {
                    trodden[cell] = true;
                    trackTop[cell] = track.get(key);
                }
            }
        }
        // A cairn needs only the room for its pad and the shoulder round it
        boolean[] crowded = new boolean[grid.size()];
        dilate(grid, hard, crowded, CAIRN_ROOM);

        int join = joinDepth(muster, side, ground);
        if (join == NONE)
            return null;
        int start = grid.cell(startX, startIn);
        int end = grid.cell(endX, join);
        if (hard[start] || hard[end])
            return null;

        long meanderSeed = plan.seed() ^ MEANDER_SALT ^ index * 0x51_7CC1L;
        int[] path = search(grid, hard, near, trodden, trackTop, ground, start, end, startX, startIn, endX, join, meanderSeed);
        if (path == null)
        {
            near = new boolean[grid.size()];
            path = search(grid, hard, near, trodden, trackTop, ground, start, end, startX, startIn, endX, join, meanderSeed);
            if (path == null)
                return null;
        }
        path = straighten(grid, hard, near, trodden, trackTop, ground, path, startX, startIn, endX, join);

        // Feet along the way, within a block of the land and of each other, pinned to the tower's floor, the muster road's and a road it joins
        int[] feet = new int[path.length];
        boolean[] pinned = new boolean[path.length];
        for (int i = 0; i < path.length; i++)
        {
            var joined = track.get(key(grid.x(path[i]), -grid.in(path[i])));
            pinned[i] = joined != null;
            feet[i] = joined != null ? joined + 1 : ground.top(grid.x(path[i]), -grid.in(path[i])) + 1;
        }
        feet[0] = mooring.floor();
        feet[feet.length - 1] = muster.floorAt(join);
        pinned[0] = pinned[feet.length - 1] = true;
        limit(feet, pinned);

        var walk = new ArrayList<int[]>();
        for (int i = 0; i < path.length; i++)
            walk.add(new int[] { grid.x(path[i]), feet[i], -grid.in(path[i]) });
        var cairns = cairns(walk, grid, hard, crowded, trodden);
        var drove = new Drove(index, Collections.unmodifiableList(walk), Collections.unmodifiableList(cairns), people, side);
        mark(plan.seed(), drove, (x, z) -> grid.contains(x, -z) && !hard[grid.cell(x, -z)]);
        return drove;
    }

    /**
     * The depth a road meets the muster's on a side, as near the camp's gate as the road there lies on the land, with no causeway's wall to climb, and its
     * shoulder level with it out to {@link #JOIN_U}; or {@link ShoresTerrain#NONE}.
     */
    private static int joinDepth(ShoresMuster muster, int side, Ground ground)
    {
        for (int join = JOIN_NEAREST; join >= JOIN_FURTHEST; join--)
        {
            boolean level = true;
            for (int in = join - 1; in <= join + 1 && level; in++)
            {
                int feet = muster.floorAt(in);
                int x = muster.axis() + side * ShoresMuster.KERB;
                if (muster.at(x, feet, -in, ground.land(x, -in)) != ShoresBuild.EMPTY || muster.floorAt(in) != muster.floorAt(join))
                    level = false;
                for (int u = ShoresMuster.KERB + 1; u <= JOIN_U && level; u++)
                {
                    int top = ground.top(muster.axis() + side * u, -in);
                    if (top == NONE || Math.abs(top + 1 - feet) > (u == JOIN_U ? 1 : 0))
                        level = false;
                }
            }
            if (level)
                return join;
        }
        return NONE;
    }

    /**
     * A cheapest way across the land from one cell to the other, by eight ways from each, or null if there is none. It never steps between two cells of
     * roads laid earlier whose tracks lie more than a block apart, as across the outside of a road's bend, since the way keeps to their heights there.
     */
    private static int @Nullable [] search(Grid grid, boolean[] hard, boolean[] near, boolean[] trodden, int[] trackTop, Ground ground, int start, int end,
                                           int startX, int startIn, int endX, int endIn, long meanderSeed)
    {
        float[] cost = new float[grid.size()];
        Arrays.fill(cost, Float.MAX_VALUE);
        int[] from = new int[grid.size()];
        Arrays.fill(from, -1);
        cost[start] = 0;
        var open = new PriorityQueue<float[]>((a, b) -> Float.compare(a[0], b[0]));
        open.add(new float[] { distance(grid, start, end), start });
        while (!open.isEmpty())
        {
            var next = open.poll();
            int cell = (int) next[1];
            if (cell == end)
                break;
            if (next[0] - distance(grid, cell, end) > cost[cell] + 1e-3F)
                continue;
            int x = grid.x(cell);
            int in = grid.in(cell);
            int top = ground.top(x, -in);
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int din = -1; din <= 1; din++)
                {
                    if (dx == 0 && din == 0)
                        continue;
                    int nx = x + dx;
                    int nin = in + din;
                    if (!grid.contains(nx, nin))
                        continue;
                    int other = grid.cell(nx, nin);
                    if (hard[other] || near[other] && !nearEnds(nx, nin, startX, startIn, endX, endIn))
                        continue;
                    // A diagonal step may not cut a corner past what stands in the way
                    if (dx != 0 && din != 0 && (hard[grid.cell(x + dx, in)] || hard[grid.cell(x, in + din)]))
                        continue;
                    if (trodden[cell] && trodden[other] && Math.abs(trackTop[other] - trackTop[cell]) > 1
                        || pastRaisedTrack(grid, trodden, trackTop, ground, cell, other))
                        continue;
                    int otherTop = ground.top(nx, -nin);
                    float step = (dx != 0 && din != 0 ? 1.4142F : 1) + Math.abs(otherTop - top) * SLOPE_COST
                                 + ShoresNoise.smooth(nx / MEANDER_SCALE, nin / MEANDER_SCALE, meanderSeed) * MEANDER_COST;
                    float reached = cost[cell] + (trodden[other] ? step * MERGE_COST : step);
                    if (reached < cost[other])
                    {
                        cost[other] = reached;
                        from[other] = cell;
                        open.add(new float[] { reached + distance(grid, other, end), other });
                    }
                }
            }
        }
        if (from[end] < 0)
            return null;
        var cells = new ArrayList<Integer>();
        for (int cell = end; cell != -1; cell = from[cell])
            cells.add(cell);
        Collections.reverse(cells);
        return cells.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Whether a diagonal step passes a corner a road laid earlier has tracked higher than the higher of its two ends. That road keeps its heights there, so
     * the step would squeeze past a block standing at its feet.
     */
    private static boolean pastRaisedTrack(Grid grid, boolean[] trodden, int[] trackTop, Ground ground, int from, int to)
    {
        int x = grid.x(from), in = grid.in(from);
        int tx = grid.x(to), tin = grid.in(to);
        if (x == tx || in == tin)
            return false;
        int high = Math.max(trodden[from] ? trackTop[from] : ground.top(x, -in), trodden[to] ? trackTop[to] : ground.top(tx, -tin));
        int across = grid.cell(tx, in);
        int along = grid.cell(x, tin);
        return trodden[across] && trackTop[across] > high || trodden[along] && trackTop[along] > high;
    }

    private static boolean nearEnds(int x, int in, int startX, int startIn, int endX, int endIn)
    {
        return Math.abs(x - startX) <= ENDS_FREE && Math.abs(in - startIn) <= ENDS_FREE || Math.abs(x - endX) <= ENDS_FREE && Math.abs(in - endIn) <= ENDS_FREE;
    }

    private static float distance(Grid grid, int a, int b)
    {
        float dx = grid.x(a) - grid.x(b);
        float din = grid.in(a) - grid.in(b);
        return (float) Math.sqrt(dx * dx + din * din);
    }

    /** Pulls a way's stair-stepped bends into straight stretches where every block of the stretch, and the room round it, is free. */
    private static int[] straighten(Grid grid, boolean[] hard, boolean[] near, boolean[] trodden, int[] trackTop, Ground ground, int[] path, int startX,
                                    int startIn, int endX, int endIn)
    {
        var out = new ArrayList<Integer>();
        out.add(path[0]);
        int at = 0;
        while (at < path.length - 1)
        {
            int best = at + 1;
            List<Integer> bestLine = List.of(path[at + 1]);
            for (int to = Math.min(path.length - 1, at + STRAIGHTEN); to > at + 1; to--)
            {
                var line = line(grid, path[at], path[to]);
                boolean free = true;
                int last = ground.top(grid.x(path[at]), -grid.in(path[at]));
                int previous = path[at];
                for (int cell : line)
                {
                    int x = grid.x(cell);
                    int in = grid.in(cell);
                    int top = ground.top(x, -in);
                    // Nor up or down a step the way round didn't take, nor diagonally past a corner in the way
                    int px = grid.x(previous);
                    int pin = grid.in(previous);
                    boolean corner = x != px && in != pin && (hard[grid.cell(x, pin)] || hard[grid.cell(px, in)]);
                    boolean tracks = trodden[cell] && trodden[previous] && Math.abs(trackTop[cell] - trackTop[previous]) > 1
                                     || pastRaisedTrack(grid, trodden, trackTop, ground, previous, cell);
                    if (hard[cell] || near[cell] && !nearEnds(x, in, startX, startIn, endX, endIn) || Math.abs(top - last) > 1 || corner || tracks)
                    {
                        free = false;
                        break;
                    }
                    last = top;
                    previous = cell;
                }
                if (free)
                {
                    best = to;
                    bestLine = line;
                    break;
                }
            }
            out.addAll(bestLine);
            at = best;
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** The cells of a straight line between two, the first left out and the last in, each a king's step from the one before. */
    private static List<Integer> line(Grid grid, int from, int to)
    {
        int x0 = grid.x(from), in0 = grid.in(from);
        int x1 = grid.x(to), in1 = grid.in(to);
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(in1 - in0));
        var cells = new ArrayList<Integer>();
        for (int step = 1; step <= steps; step++)
        {
            int x = Math.round(x0 + (x1 - x0) * step / (float) steps);
            int in = Math.round(in0 + (in1 - in0) * step / (float) steps);
            cells.add(grid.cell(x, in));
        }
        return cells;
    }

    /** Brings each height within a block of its neighbours', those pinned kept where they are, moving the others as little as it can. */
    static void limit(int[] feet, boolean[] pinned)
    {
        for (int pass = 0; pass < feet.length; pass++)
        {
            boolean changed = false;
            for (int i = 1; i < feet.length; i++)
            {
                if (pinned[i])
                    continue;
                int clamped = Math.clamp(feet[i], feet[i - 1] - 1, feet[i - 1] + 1);
                changed |= clamped != feet[i];
                feet[i] = clamped;
            }
            for (int i = feet.length - 2; i >= 0; i--)
            {
                if (pinned[i])
                    continue;
                int clamped = Math.clamp(feet[i], feet[i + 1] - 1, feet[i + 1] + 1);
                changed |= clamped != feet[i];
                feet[i] = clamped;
            }
            if (!changed)
                return;
        }
    }

    /**
     * A cairn on alternate sides every {@link #CAIRN_EVERY} blocks of a road, away from its ends and from anything in the way: where one can't stand, on the
     * other side, or a few blocks on.
     */
    private static List<int[]> cairns(List<int[]> walk, Grid grid, boolean[] hard, boolean[] near, boolean[] trodden)
    {
        var cairns = new ArrayList<int[]>();
        int sideOf = 1;
        for (int target = CAIRN_ENDS; target < walk.size() - CAIRN_ENDS; target += CAIRN_EVERY)
        {
            search:
            for (int shift = 0; shift <= CAIRN_SHIFT; shift++)
            {
                for (int sign = 1; sign >= -1; sign -= 2)
                {
                    int i = target + shift * sign;
                    if (i < CAIRN_ENDS || i >= walk.size() - CAIRN_ENDS || shift == 0 && sign < 0)
                        continue;
                    for (int side : new int[] { sideOf, -sideOf })
                    {
                        var cairn = cairnAt(walk, i, side, grid, hard, near, trodden);
                        if (cairn != null)
                        {
                            cairns.add(cairn);
                            sideOf = -side;
                            break search;
                        }
                    }
                }
            }
        }
        return cairns;
    }

    /** A cairn's seaward west column beside a block of a road's middle, on one side of it, or null where it can't stand. */
    private static int @Nullable [] cairnAt(List<int[]> walk, int i, int side, Grid grid, boolean[] hard, boolean[] near, boolean[] trodden)
    {
        int[] before = walk.get(Math.max(0, i - 3));
        int[] after = walk.get(Math.min(walk.size() - 1, i + 3));
        double dx = after[0] - before[0];
        double dz = after[2] - before[2];
        double length = Math.max(1e-6, Math.hypot(dx, dz));
        // Across the way, to one side, past the ragged edge; a cairn is two by two from there
        double ax = -dz / length * side;
        double az = dx / length * side;
        int[] middle = walk.get(i);
        int x = (int) Math.floor(middle[0] + ax * (CAIRN_OFF + 1));
        int z = (int) Math.floor(middle[2] + az * (CAIRN_OFF + 1));
        for (int ox = 0; ox <= 1; ox++)
        {
            for (int oz = 0; oz <= 1; oz++)
            {
                int in = -(z + oz);
                if (!grid.contains(x + ox, in) || hard[grid.cell(x + ox, in)] || near[grid.cell(x + ox, in)] || trodden[grid.cell(x + ox, in)]
                    || offTrack(walk, x + ox, z + oz) <= RAGGED)
                    return null;
            }
        }
        return new int[] { x, middle[1], z };
    }

    /** How far a column lies from the nearest block of a road's middle, by the larger of its two distances. */
    private static int offTrack(List<int[]> walk, int x, int z)
    {
        int best = Integer.MAX_VALUE;
        for (int[] step : walk)
            best = Math.min(best, Math.max(Math.abs(step[0] - x), Math.abs(step[2] - z)));
        return best;
    }

    /** Which columns a road may lay its track, pads and shoulders on: those nothing else the pilgrims built stands on. */
    @FunctionalInterface
    private interface Free
    {
        boolean at(int x, int z);
    }

    /** Lays a road's track, its cairns' pads and its shoulders into the columns. */
    private void mark(long seed, Drove drove, Free free)
    {
        var walk = drove.walk();
        // Each column of the track takes the height of the nearest block of the way's middle, the earlier on a tie
        var nearest = new HashMap<Long, int[]>();
        for (int[] step : walk)
        {
            int top = step[1] - 1;
            for (int dz = -RAGGED; dz <= RAGGED; dz++)
            {
                for (int dx = -RAGGED; dx <= RAGGED; dx++)
                {
                    int x = step[0] + dx;
                    int z = step[2] + dz;
                    boolean core = Math.abs(dx) <= HALF && Math.abs(dz) <= HALF;
                    if (!free.at(x, z) || !core && ShoresNoise.hash(x, z, seed ^ RAGGED_SALT) >= RAGGED_ODDS)
                        continue;
                    int away = dx * dx + dz * dz;
                    var known = nearest.get(key(x, z));
                    if (known == null || known[0] > away)
                        nearest.put(key(x, z), new int[] { away, top });
                }
            }
        }
        // A road laid earlier keeps its own heights where this one joins it
        nearest.forEach((key, known) -> track.putIfAbsent(key, known[1]));
        for (int[] cairn : drove.cairns())
        {
            int top = cairn[1] - 1;
            for (int ox = -1; ox <= 2; ox++)
            {
                for (int oz = -1; oz <= 2; oz++)
                {
                    long key = key(cairn[0] + ox, cairn[2] + oz);
                    if (!track.containsKey(key) && free.at(cairn[0] + ox, cairn[2] + oz))
                        pads.putIfAbsent(key, top);
                }
            }
            // A stepped pile: four stones, three, then one
            long topCorner = ShoresNoise.hash(cairn[0], cairn[2], seed ^ RAGGED_SALT) < 0.5F ? 0 : 1;
            for (int ox = 0; ox <= 1; ox++)
            {
                for (int oz = 0; oz <= 1; oz++)
                {
                    int height = ox == topCorner && oz == 0 ? CAIRN_HEIGHT : ox == 1 - topCorner && oz == 1 ? 1 : 2;
                    cairnColumns.put(key(cairn[0] + ox, cairn[2] + oz), new int[] { cairn[1], height });
                }
            }
        }
        // Shoulders: past the track and the pads, the land blends back to its own height
        var edges = new HashMap<Long, Integer>(track);
        pads.forEach(edges::putIfAbsent);
        for (var entry : edges.entrySet())
        {
            int x = (int) (entry.getKey() >> 32);
            int z = (int) (long) entry.getKey();
            for (int dz = -SHOULDER; dz <= SHOULDER; dz++)
            {
                for (int dx = -SHOULDER; dx <= SHOULDER; dx++)
                {
                    long key = key(x + dx, z + dz);
                    if (edges.containsKey(key) || !free.at(x + dx, z + dz))
                        continue;
                    int away = Math.max(Math.abs(dx), Math.abs(dz));
                    var known = shoulder.get(key);
                    if (known == null || known[1] > away)
                        shoulder.put(key, new int[] { entry.getValue(), away });
                }
            }
        }
    }

    /** Spreads what stands in the way into the room kept round it. */
    private static void dilate(Grid grid, boolean[] hard, boolean[] near, int reach)
    {
        // By rows then by columns, a square's reach
        boolean[] rows = new boolean[grid.size()];
        for (int in = grid.south; in <= grid.north; in++)
        {
            int last = Integer.MIN_VALUE / 2;
            for (int x = grid.west; x <= grid.east; x++)
            {
                if (hard[grid.cell(x, in)])
                    last = x;
                if (x - last <= reach)
                    rows[grid.cell(x, in)] = true;
            }
            last = Integer.MAX_VALUE / 2;
            for (int x = grid.east; x >= grid.west; x--)
            {
                if (hard[grid.cell(x, in)])
                    last = x;
                if (last - x <= reach)
                    rows[grid.cell(x, in)] = true;
            }
        }
        for (int x = grid.west; x <= grid.east; x++)
        {
            int last = Integer.MIN_VALUE / 2;
            for (int in = grid.south; in <= grid.north; in++)
            {
                if (rows[grid.cell(x, in)])
                    last = in;
                if (in - last <= reach)
                    near[grid.cell(x, in)] = true;
            }
            last = Integer.MAX_VALUE / 2;
            for (int in = grid.north; in >= grid.south; in--)
            {
                if (rows[grid.cell(x, in)])
                    last = in;
                if (last - in <= reach)
                    near[grid.cell(x, in)] = true;
            }
        }
    }

    /** A box of columns along the coast and inland, numbered row by row. */
    private record Grid(int west, int east, int south, int north)
    {
        int width()
        {
            return east - west + 1;
        }

        int size()
        {
            return width() * (north - south + 1);
        }

        boolean contains(int x, int in)
        {
            return x >= west && x <= east && in >= south && in <= north;
        }

        int cell(int x, int in)
        {
            return (in - south) * width() + x - west;
        }

        int x(int cell)
        {
            return west + cell % width();
        }

        int in(int cell)
        {
            return south + cell / width();
        }
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFF_FFFFL;
    }
}
