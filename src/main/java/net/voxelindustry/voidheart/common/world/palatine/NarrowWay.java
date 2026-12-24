package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutionException;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A narrow way the court's servants went by: a passage 3 wide and 4 high in a sleeve of stone, threaded through the lattice between the spaces from
 * behind a sealed door's wicket to another space's wall, where it comes out at one of that space's floors through a door of its own. It runs on a grid
 * of landings 8 apart, straight between them or climbing 4 on a flight of 4 treads, a filament of light along its floor and slits of glass in its
 * sleeve onto the void between the spaces. Its wicket's leaf opens toward it for whoever carries a warp shard, and its far door, from the hall one
 * more false door, opens only from inside ({@code PalatineLeafBlock}).
 * <p>
 * It is drawn from the key, the door and the spaces round it as their regions settle them, so every cell lays the same one: the shortest way, by
 * length, turns and flights, from the wicket to any other space's floor it can come out on, keeping clear of every space's walls, the cuts, the
 * lattice's piers, the processionals' balconies and the fallen shards' tips. From its landings it forks into up to {@link #BRANCHES} more, each the
 * shortest way on from anywhere along it to a space it doesn't yet reach, coming out through a door of its own, so whoever finds one way in finds a
 * small warren joining several spaces.
 *
 * @param door    the sealed door it starts behind
 * @param squares its landings in order, {x, y, z} of each one's least corner and its floor's height, from the one in the wall behind the wicket to the
 *                one in the far wall behind its own door
 * @param target  the space it comes out in
 * @param axis    the axis it comes out along
 * @param sense   which way along that axis it comes out
 * @param forks   the ways that fork off it, in the order they were found, each from a landing of it or of one before
 */
record NarrowWay(SealedDoor door, List<int[]> squares, Volume target, int axis, int sense, List<Run> forks)
{
    /** A run of landings to a door in a space's wall: the way itself, or a fork of it, whose first landing is the one it leaves from. */
    record Run(List<int[]> squares, Volume target, int axis, int sense)
    {
        /** Where one stands past its door, on the target's floor: {x, y, z}. */
        int[] exit()
        {
            int[] last = squares.getLast();
            int along = axis == X ? (sense > 0 ? last[0] + WIDE + 1 : last[0] - 2) : (sense > 0 ? last[2] + WIDE + 1 : last[2] - 2);
            return axis == X ? new int[] { along, last[1], last[2] + 1 } : new int[] { last[0] + 1, last[1], along };
        }

        /** How far it runs, landing to landing. */
        int length()
        {
            int length = 0;
            for (int n = 1; n < squares.size(); n++)
                length += Math.abs(squares.get(n)[0] - squares.get(n - 1)[0]) + Math.abs(squares.get(n)[2] - squares.get(n - 1)[2]);
            return length;
        }
    }

    static final int WIDE = 3;
    static final int HIGH = 4;
    /** Landings stand this far apart, and a flight between two climbs this much. */
    static final int PITCH = 8;
    static final int RISE = 4;
    /** How far round its door a way may run, and up or down. */
    static final int REACH = 192;
    static final int DEPTH = 48;
    /** How far from every space's walls its sleeve keeps. */
    static final int CLEAR = 2;
    /** The least it runs, so it is a way and not a hole through a wall. */
    static final int LEAST = 32;
    /** How many more ways fork off one at the most, and the least and the most one costs to run. */
    static final int BRANCHES = 3;
    static final int FORK_LEAST = 24;
    static final int FORK_MOST = 220;
    /** How far a way may run straight out of its last landing into the wall it comes out of. */
    private static final int STUB = 12;
    /** How far before its door the floor is kept free of whatever fills the space it comes out in. */
    private static final int BEFORE = 4;
    /** A space it comes out in keeps its door this far from its corners. */
    private static final int CORNER = 6;
    private static final int TURN_COST = 6;
    private static final int FLIGHT_COST = 4;
    /** How high over a fallen shard's well's roof its tip may break out. */
    private static final int SHARD_TIP = 32;
    /** How far a processional's balcony reaches past its end. */
    private static final int BALCONY = 32;
    /** A door in the halls of one key: two worlds may hold the same door with other spaces round it. */
    private record WayKey(long key, SealedDoor door)
    {
    }

    private static final Cache<WayKey, Optional<NarrowWay>> WAYS = CacheBuilder.newBuilder().maximumSize(256).build();

    /** The way behind a door, or null if none finds room. */
    static @Nullable NarrowWay of(long key, SealedDoor door)
    {
        try
        {
            return WAYS.get(new WayKey(key, door), () -> Optional.ofNullable(new Planner(key, door).plan())).orElse(null);
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** Every way behind the doors the regions round a window settle, whose boxes may meet it. */
    static List<NarrowWay> near(long key, int minX, int minZ, int maxX, int maxZ)
    {
        var ways = new ArrayList<NarrowWay>();
        // A way's last landing lies within its reach of the first, the far door a stub and two walls past it
        int reach = REACH + PITCH + 2 * WALL + CLEAR + STUB + WIDE + BEFORE;
        // A door is settled by the region its gallery's middle lies in, which may be far along the gallery from it
        int asked = reach + VolumePlan.STAIR_REACH;
        for (int rz = PalatineReach.regionOf(minZ - asked); rz <= PalatineReach.regionOf(maxZ + asked); rz++)
        {
            for (int rx = PalatineReach.regionOf(minX - asked); rx <= PalatineReach.regionOf(maxX + asked); rx++)
            {
                for (var door : PalatineReach.of(key, rx, rz).doors())
                {
                    if (!door.meets(minX, minZ, maxX, maxZ, reach))
                        continue;
                    var way = of(key, door);
                    if (way != null && way.meets(minX, minZ, maxX, maxZ))
                        ways.add(way);
                }
            }
        }
        return ways;
    }

    /** Whether any of its sleeve meets the columns given. */
    boolean meets(int minX, int minZ, int maxX, int maxZ)
    {
        for (var run : runs())
        {
            for (int[] s : run.squares())
            {
                if (s[0] - PITCH <= maxX && s[0] + PITCH >= minX && s[2] - PITCH <= maxZ && s[2] + PITCH >= minZ)
                    return true;
            }
        }
        return false;
    }

    /** The way itself, then its forks. */
    List<Run> runs()
    {
        var runs = new ArrayList<Run>();
        runs.add(new Run(squares, target, axis, sense));
        runs.addAll(forks);
        return runs;
    }

    /** How far the way itself runs, landing to landing. */
    int length()
    {
        return runs().getFirst().length();
    }

    /** Where one stands past its far door, on the target's floor: {x, y, z}. */
    int[] exit()
    {
        return runs().getFirst().exit();
    }

    /** Where one stands inside it just behind the wicket: {x, y, z}. */
    int[] entry()
    {
        int[] first = squares.getFirst();
        return new int[] { first[0] + 1, first[1], first[2] + 1 };
    }

    /**
     * Lays it: its sleeve into {@code sleeves}, laid with the frame; the room inside, its treads, filament, slits and the far doors into {@code inside},
     * laid after everything, so its pieces never fill one another and it cuts through the walls it comes out of.
     */
    void lay(List<PlanBox> sleeves, List<PlanBox> inside)
    {
        var air = new ArrayList<PlanBox>();
        var finish = new ArrayList<PlanBox>();
        var lines = new ArrayList<PlanBox>();
        for (var run : runs())
        {
            for (int n = 1; n < run.squares().size(); n++)
                piece(run.squares().get(n - 1), run.squares().get(n), sleeves, air, finish, lines);
        }
        inside.addAll(air);
        inside.addAll(finish);
        // Last, so where a way forks its line forks with it, whole
        inside.addAll(lines);
        // The wicket's own leaf, which opens onto the way
        int leaf = door.face() + door.into() * 2;
        int u = door.wicketU();
        var wicket = door.axis() == X ? PalatineMaterial.leaf(true, 0, door.into()) : PalatineMaterial.leaf(true, door.into(), 0);
        inside.add(slab(door.axis(), u, u + SealedDoor.WICKET_WIDE - 1, door.floor(), door.floor() + SealedDoor.WICKET_HIGH - 1, leaf, leaf, wicket));
        for (var run : runs())
            farDoor(run.squares(), run.axis(), run.sense(), inside);
    }

    /** A far door, a leaf of living metal in the wall's face under a carved lintel between dark jambs, as the halls' false doors stand. */
    private static void farDoor(List<int[]> squares, int axis, int sense, List<PlanBox> inside)
    {
        int[] last = squares.getLast();
        int face = axis == X ? (sense > 0 ? last[0] + WIDE : last[0] - 1) : (sense > 0 ? last[2] + WIDE : last[2] - 1);
        int y = last[1];
        int c0 = axis == X ? last[2] : last[0];
        int c1 = c0 + WIDE - 1;
        int across = axis == X ? Z : X;
        inside.add(slab(across, c0, c1, y, y + HIGH - 2, face, face, PalatineMaterial.leaf(false, axis == X ? -sense : 0, axis == Z ? -sense : 0)));
        inside.add(slab(across, c0 - 1, c1 + 1, y + HIGH - 1, y + HIGH - 1, face, face, CARVED));
        inside.add(slab(across, c0 - 1, c0 - 1, y, y + HIGH - 2, face, face, CARVED_DARK));
        inside.add(slab(across, c1 + 1, c1 + 1, y, y + HIGH - 2, face, face, CARVED_DARK));
    }

    /** The piece between two landings: straight, or a flight of {@link #RISE} treads climbing between them. */
    private static void piece(int[] a, int[] b, List<PlanBox> sleeves, List<PlanBox> air, List<PlanBox> finish, List<PlanBox> lines)
    {
        int axis = a[0] != b[0] ? X : Z;
        if (a[1] != b[1])
        {
            // Laid climbing from the lower landing
            int[] low = a[1] < b[1] ? a : b;
            int[] high = low == a ? b : a;
            int sense = Integer.signum(axis == X ? high[0] - low[0] : high[2] - low[2]);
            int start = axis == X ? low[0] : low[2];
            int across = axis == X ? low[2] : low[0];
            int y = low[1];
            // The low landing, the treads, a step of landing ahead of the top one and the high landing
            for (int d = 0; d < PITCH + WIDE; d++)
            {
                int u = sense > 0 ? start + d : start + WIDE - 1 - d;
                int tread = d - WIDE;
                int stand;
                if (d < WIDE)
                    stand = y;
                else if (tread < RISE)
                    stand = y + tread + 1;
                else
                    stand = y + RISE;
                column(axis, u, across, y - 1, stand, sleeves, air);
                if (d >= WIDE && tread < RISE)
                {
                    var stair = axis == X ? PalatineMaterial.stair(sense, 0) : PalatineMaterial.stair(0, sense);
                    finish.add(slab(axis, u, u, stand - 1, stand - 1, across, across + WIDE - 1, stair));
                    finish.add(slab(axis, u, u, y - 1, stand - 2, across, across + WIDE - 1, STONE));
                }
                else
                {
                    finish.add(slab(axis, u, u, stand - 1, stand - 1, across, across + WIDE - 1, STONE));
                    lines.add(slab(axis, u, u, stand - 1, stand - 1, across + 1, across + 1, LIGHT));
                }
            }
            return;
        }
        int lo = Math.min(axis == X ? a[0] : a[2], axis == X ? b[0] : b[2]);
        int hi = Math.max(axis == X ? a[0] : a[2], axis == X ? b[0] : b[2]) + WIDE - 1;
        int across = axis == X ? a[2] : a[0];
        int y = a[1];
        sleeves.add(slab(axis, lo - 1, hi + 1, y - 1, y + HIGH, across - 1, across + WIDE, STONE));
        air.add(slab(axis, lo, hi, y, y + HIGH - 1, across, across + WIDE - 1, AIR));
        lines.add(slab(axis, lo, hi, y - 1, y - 1, across + 1, across + 1, LIGHT));
        // Slits in both sides every landing's length, clear of the landings at its ends
        for (int u = lo + WIDE + 2; u <= hi - WIDE - 2; u += PITCH)
        {
            finish.add(slab(axis, u, u, y + 1, y + 2, across - 1, across - 1, GLASS));
            finish.add(slab(axis, u, u, y + 1, y + 2, across + WIDE, across + WIDE, GLASS));
        }
    }

    /** One column of a flight: its sleeve from under its floor to over its headroom, and the room inside over where one stands. */
    private static void column(int axis, int u, int across, int bottom, int stand, List<PlanBox> sleeves, List<PlanBox> air)
    {
        sleeves.add(slab(axis, u - 1, u + 1, bottom, stand + HIGH, across - 1, across + WIDE, STONE));
        air.add(slab(axis, u, u, stand, stand + HIGH - 1, across, across + WIDE - 1, AIR));
    }

    private static PlanBox slab(int axis, int u0, int u1, int y0, int y1, int c0, int c1, PalatineMaterial material)
    {
        return axis == X ? PlanBox.of(Math.min(u0, u1), y0, c0, Math.max(u0, u1), y1, c1, material, PlanBox.SET)
                : PlanBox.of(c0, y0, Math.min(u0, u1), c1, y1, Math.max(u0, u1), material, PlanBox.SET);
    }

    /** The search for a way behind one door. */
    private static final class Planner
    {
        private final long key;
        private final SealedDoor door;
        private final List<int[]> obstacles = new ArrayList<>();
        private final List<Volume> floors = new ArrayList<>();
        private final List<Volume> spaces = new ArrayList<>();
        /** The spaces an interior may fill, as scattered. */
        private final List<Volume> filled = new ArrayList<>();
        private final List<Threshold> thresholds = new ArrayList<>();
        private Volume gallery;
        /** The stretches between landings already taken by the way and its forks, and the spaces they reach. */
        private final List<int[][]> taken = new ArrayList<>();
        private final List<Volume> reached = new ArrayList<>();

        Planner(long key, SealedDoor door)
        {
            this.key = key;
            this.door = door;
        }

        @Nullable NarrowWay plan()
        {
            int cx = door.x(door.wicketU(), door.face());
            int cz = door.z(door.wicketU(), door.face());
            int reach = REACH + STUB + 64;
            var field = PalatineVolumes.scatter(key, cx - reach, cz - reach, cx + reach, cz + reach);
            thresholds.addAll(Threshold.near(key, cx - reach, cz - reach, cx + reach, cz + reach));
            for (var v : field.volumes())
            {
                var fate = PalatineReach.fate(key, v);
                if (fate == Fate.LEFT_OUT)
                    continue;
                var settled = fate == Fate.OPENED ? v.opened() : v;
                if (v.equals(door.gallery()))
                    gallery = settled;
                // A bay leads nowhere, and may hold a reliquary's dais where a door would open
                if (settled.floored() && v.kind() != PalatineVolumes.Kind.SHAFT && v.kind() != PalatineVolumes.Kind.BAY)
                    floors.add(settled);
                if (v.kind() == PalatineVolumes.Kind.TIER)
                    continue;
                spaces.add(settled);
                if (HallInterior.kindOf(key, v) != HallInterior.Kind.PLAIN)
                    filled.add(v);
                obstacles.add(new int[] { settled.x0() - WALL - CLEAR, settled.shellBottom() - CLEAR, settled.z0() - WALL - CLEAR, settled.x1() + WALL + CLEAR,
                        settled.roof() + CLEAR, settled.z1() + WALL + CLEAR });
                if (v.kind() == PalatineVolumes.Kind.PROCESSIONAL)
                {
                    boolean alongX = v.x1() - v.x0() > v.z1() - v.z0();
                    obstacles.add(alongX
                            ? new int[] { v.x0() - BALCONY, v.y0() - 8, v.z0() - 8, v.x1() + BALCONY, v.y0() + 16, v.z1() + 8 }
                            : new int[] { v.x0() - 8, v.y0() - 8, v.z0() - BALCONY, v.x1() + 8, v.y0() + 16, v.z1() + BALCONY });
                }
                if (v.kind() == PalatineVolumes.Kind.WELL && FallenShard.in(key, v) != null)
                    obstacles.add(new int[] { v.x0() - WALL, v.roof(), v.z0() - WALL, v.x1() + WALL, v.roof() + SHARD_TIP, v.z1() + WALL });
            }
            if (gallery == null)
                return null;
            for (var lightwell : field.lightwells())
            {
                var r = lightwell.rect();
                obstacles.add(new int[] { r.x0() - CLEAR, lightwell.lowStorey() * STOREY - 8, r.z0() - CLEAR, r.x1() + CLEAR, lightwell.highStorey() * STOREY + STOREY,
                        r.z1() + CLEAR });
            }
            for (var rift : field.rifts())
            {
                var r = rift.rect();
                obstacles.add(new int[] { r.x0() - CLEAR, Palatine.MIN_Y, r.z0() - CLEAR, r.x1() + CLEAR, rift.top() + 8, r.z1() + CLEAR });
            }
            for (int b = Math.floorDiv(cz - reach, VolumeOrnament.PIER_GRID); b <= Math.floorDiv(cz + reach, VolumeOrnament.PIER_GRID); b++)
            {
                for (int a = Math.floorDiv(cx - reach, VolumeOrnament.PIER_GRID); a <= Math.floorDiv(cx + reach, VolumeOrnament.PIER_GRID); a++)
                {
                    int r = VolumeOrnament.latticeReach(key, a, b);
                    if (r <= 0)
                        continue;
                    int x = a * VolumeOrnament.PIER_GRID + VolumeOrnament.PIER_GRID / 2;
                    int z = b * VolumeOrnament.PIER_GRID + VolumeOrnament.PIER_GRID / 2;
                    obstacles.add(new int[] { x - r, Palatine.MIN_Y, z - r, x + r - 1, Palatine.MAX_Y, z + r - 1 });
                }
            }
            if (!doorStands())
                return null;
            var way = search();
            if (way == null)
                return null;
            reached.add(gallery);
            take(way);
            var runs = new ArrayList<Run>();
            while (runs.size() < BRANCHES)
            {
                var fork = fork(way, runs);
                if (fork == null)
                    break;
                runs.add(fork);
                take(fork);
            }
            return new NarrowWay(door, way.squares(), way.target(), way.axis(), way.sense(), List.copyOf(runs));
        }

        private void take(Run run)
        {
            for (int n = 1; n < run.squares().size(); n++)
                taken.add(new int[][] { run.squares().get(n - 1), run.squares().get(n) });
            reached.add(run.target());
        }

        /** Whether the door's stretch of wall stands whole, as the plans lay it only where it does. */
        private boolean doorStands()
        {
            int outer = door.face() + door.into() * (WALL - 1);
            int u0 = door.middle() - SealedDoor.HALF_SPAN - 2;
            int u1 = door.middle() + SealedDoor.HALF_SPAN + 1;
            int c0 = Math.min(door.face(), outer);
            int c1 = Math.max(door.face(), outer);
            int[] box = door.axis() == X ? new int[] { u0, door.floor() - PalatineVolumes.DECK, c0, u1, door.floor() + SealedDoor.HEIGHT + 8, c1 }
                    : new int[] { c0, door.floor() - PalatineVolumes.DECK, u0, c1, door.floor() + SealedDoor.HEIGHT + 8, u1 };
            for (var v : spaces)
            {
                if (v != gallery && HallWays.meets(box, new int[] { v.x0() - WALL, v.shellBottom(), v.z0() - WALL, v.x1() + WALL, v.roof(), v.z1() + WALL }))
                    return false;
            }
            return true;
        }

        private record Node(int x, int y, int z, int from, int cost, @Nullable Node previous)
        {
        }

        private @Nullable Run search()
        {
            int axis = door.axis() == X ? Z : X;
            int sense = door.into();
            // The landing in the wall behind the wicket, and the first one clear of the wall out from it
            int u = door.wicketU();
            int behind = door.face() + door.into() * (WALL - 1);
            int[] wall = axis == Z ? new int[] { u, door.floor(), sense > 0 ? behind : behind - WIDE + 1 } : new int[] { sense > 0 ? behind : behind - WIDE + 1, door.floor(), u };
            int out = WALL + CLEAR + 2;
            int[] first = axis == Z ? new int[] { u, door.floor(), wall[2] + sense * out } : new int[] { wall[0] + sense * out, door.floor(), u };
            if (blocked(sleeve(first, first)) || blockedBut(sleeve(wall, first), gallery))
                return null;
            return run(first, List.of(new Node(first[0], first[1], first[2], axis == X ? (sense > 0 ? 0 : 1) : (sense > 0 ? 2 : 3), 0, null)), wall, LEAST, Integer.MAX_VALUE);
        }

        /** The shortest run on to a space not yet reached, from any landing of the way or of its forks but the ones in the walls. */
        private @Nullable Run fork(Run way, List<Run> forks)
        {
            var from = new ArrayList<Node>();
            from(way, from);
            for (var fork : forks)
                from(fork, from);
            return run(way.squares().get(1), from, null, FORK_LEAST, FORK_MOST);
        }

        /** The landings of a run a fork may leave from: every one but its first, in the wicket's wall or the run's it left, and its last, in its door's wall. */
        private static void from(Run run, List<Node> from)
        {
            for (int n = 1; n < run.squares().size() - 1; n++)
            {
                int[] s = run.squares().get(n);
                from.add(new Node(s[0], s[1], s[2], -1, 0, null));
            }
        }

        /**
         * The shortest run from any of the landings given to a space's floor it can come out on.
         *
         * @param first the landing the way's reach is counted from
         * @param wall  a landing to put before the run's first, or null
         */
        private @Nullable Run run(int[] first, List<Node> from, int @Nullable [] wall, int least, int most)
        {
            // Of two that cost the same, the one found first, so every cell finds the same run
            var queue = new PriorityQueue<Node>((p, q) -> p.cost() != q.cost() ? Integer.compare(p.cost(), q.cost())
                    : Long.compare(id(p.x(), p.y(), p.z()), id(q.x(), q.y(), q.z())));
            var best = new HashMap<Long, Integer>();
            queue.addAll(from);
            for (var node : from)
                best.put(id(node.x(), node.y(), node.z()), 0);
            int[][] steps = { { PITCH, 0 }, { -PITCH, 0 }, { 0, PITCH }, { 0, -PITCH } };
            int expanded = 0;
            while (!queue.isEmpty() && expanded < 40000)
            {
                var node = queue.poll();
                long id = id(node.x(), node.y(), node.z());
                if (best.getOrDefault(id, Integer.MAX_VALUE) < node.cost())
                    continue;
                expanded++;
                int[] at = { node.x(), node.y(), node.z() };
                if (node.cost() >= least)
                {
                    var way = exit(node, wall);
                    if (way != null)
                        return way;
                }
                for (int d = 0; d < 4; d++)
                {
                    int nx = node.x() + steps[d][0];
                    int nz = node.z() + steps[d][1];
                    if (Math.abs(nx - first[0]) > REACH || Math.abs(nz - first[2]) > REACH)
                        continue;
                    for (int dy : new int[] { 0, RISE, -RISE })
                    {
                        int ny = node.y() + dy;
                        if (Math.abs(ny - first[1]) > DEPTH || ny < Palatine.ABYSS_TOP + 8 || ny + HIGH + 8 > Palatine.MAX_Y)
                            continue;
                        int[] next = { nx, ny, nz };
                        int cost = node.cost() + PITCH + (dy != 0 ? FLIGHT_COST : 0) + (d != node.from() && node.from() >= 0 ? TURN_COST : 0);
                        long nid = id(nx, ny, nz);
                        if (cost <= most && cost < best.getOrDefault(nid, Integer.MAX_VALUE) && !crosses(at, next, node.previous() == null) && !doublesBack(node, next) && !blocked(sleeve(at, next)))
                        {
                            best.put(nid, cost);
                            queue.add(new Node(nx, ny, nz, d, cost, node));
                        }
                    }
                }
            }
            return null;
        }

        /** The way out of a landing straight into a space's wall at one of its floors, if one lies close enough ahead with nothing between. */
        private @Nullable Run exit(Node node, int @Nullable [] wall)
        {
            for (int d = 0; d < 4; d++)
            {
                int axis = d < 2 ? X : Z;
                int sense = d % 2 == 0 ? 1 : -1;
                for (var space : floors)
                {
                    if (space.y0() != node.y() || isReached(space) || !besideOf(space, node, axis))
                        continue;
                    // The wall's outer layer ahead, and the landing behind its face, in the wall itself
                    int faceAt = axis == X ? (sense > 0 ? space.x0() - 1 : space.x1() + 1) : (sense > 0 ? space.z0() - 1 : space.z1() + 1);
                    int start = axis == X ? node.x() : node.z();
                    int edge = sense > 0 ? start + WIDE - 1 : start;
                    int gap = sense > 0 ? faceAt - WALL - edge : edge - (faceAt + WALL);
                    if (gap < 0 || gap > STUB)
                        continue;
                    int lastAlong = sense > 0 ? faceAt - WIDE : faceAt + 1;
                    int[] last = axis == X ? new int[] { lastAlong, node.y(), node.z() } : new int[] { node.x(), node.y(), lastAlong };
                    // The stretch up to the wall clear of all but the space it comes out in, its own wall shared with nothing else
                    int[] stretch = sleeve(new int[] { node.x(), node.y(), node.z() }, last);
                    if (blockedBut(stretch, space) || crosses(new int[] { node.x(), node.y(), node.z() }, last, false)
                            || doublesBack(node, last) || !opens(space, node, axis, sense, faceAt))
                        continue;
                    var squares = new ArrayList<int[]>();
                    squares.add(last);
                    for (var n = node; n != null; n = n.previous())
                        squares.add(new int[] { n.x(), n.y(), n.z() });
                    if (wall != null)
                        squares.add(wall);
                    java.util.Collections.reverse(squares);
                    return new Run(List.copyOf(squares), space, axis, sense);
                }
            }
            return null;
        }

        /** Whether what fills a space leaves the floor before a door in its wall free, and the wall it is cut through, where a sleepers' court has its alcoves. */
        private boolean opens(Volume space, Node node, int axis, int sense, int faceAt)
        {
            int near = faceAt - sense * WALL;
            int far = faceAt + sense * BEFORE;
            for (var v : filled)
            {
                if (!sameRect(v, space))
                    continue;
                var interior = HallInterior.of(key, v, null);
                if (interior == null)
                    continue;
                int u0 = Math.min(near, far);
                int u1 = Math.max(near, far);
                if (axis == X ? interior.takes(u0, node.y(), node.z() - 2, u1, node.y() + HIGH, node.z() + WIDE + 1)
                        : interior.takes(node.x() - 2, node.y(), u0, node.x() + WIDE + 1, node.y() + HIGH, u1))
                    return false;
            }
            return true;
        }

        /** Whether a space is the door's own gallery or one the way already comes out in, a hall and its tiers being one. */
        private boolean isReached(Volume space)
        {
            if (sameRect(space, gallery))
                return true;
            for (var v : reached)
            {
                if (sameRect(space, v))
                    return true;
            }
            return false;
        }

        /**
         * Whether the stretch between two landings runs into any already taken. One leaving a landing of the way shares that landing with the stretches
         * that meet there, and only has to leave it another way than they do.
         */
        private boolean crosses(int[] a, int[] b, boolean leaving)
        {
            int[] box = null;
            for (int[][] stretch : taken)
            {
                int[] meeting = !leaving ? null : java.util.Arrays.equals(stretch[0], a) ? stretch[1] : java.util.Arrays.equals(stretch[1], a) ? stretch[0] : null;
                if (meeting != null)
                {
                    if (Integer.signum(meeting[0] - a[0]) == Integer.signum(b[0] - a[0]) && Integer.signum(meeting[2] - a[2]) == Integer.signum(b[2] - a[2]))
                        return true;
                    continue;
                }
                if (box == null)
                    box = sleeve(a, b);
                if (HallWays.meets(box, sleeve(stretch[0], stretch[1])))
                    return true;
            }
            return false;
        }

        /** Whether the stretch on from a landing runs back into the ones that led to it, the one just before it aside, which it only has to leave another way. */
        private static boolean doublesBack(Node node, int[] next)
        {
            var before = node.previous();
            if (before == null)
                return false;
            if (Integer.signum(before.x() - node.x()) == Integer.signum(next[0] - node.x()) && Integer.signum(before.z() - node.z()) == Integer.signum(next[2] - node.z()))
                return true;
            int[] box = sleeve(new int[] { node.x(), node.y(), node.z() }, next);
            for (var n = before; n.previous() != null; n = n.previous())
            {
                var p = n.previous();
                if (HallWays.meets(box, sleeve(new int[] { n.x(), n.y(), n.z() }, new int[] { p.x(), p.y(), p.z() })))
                    return true;
            }
            return false;
        }

        /** Whether a landing stands square to one of a space's walls along an axis, its door clear of the wall's corners. */
        private static boolean besideOf(Volume space, Node node, int axis)
        {
            if (axis == X)
                return node.z() >= space.z0() + CORNER && node.z() + WIDE - 1 <= space.z1() - CORNER;
            return node.x() >= space.x0() + CORNER && node.x() + WIDE - 1 <= space.x1() - CORNER;
        }

        /** The sleeve round the stretch between two landings, from under the lower's floor to over the higher's headroom. */
        private static int[] sleeve(int[] a, int[] b)
        {
            return new int[] { Math.min(a[0], b[0]) - 1, Math.min(a[1], b[1]) - 1, Math.min(a[2], b[2]) - 1, Math.max(a[0], b[0]) + WIDE, Math.max(a[1], b[1]) + HIGH,
                    Math.max(a[2], b[2]) + WIDE };
        }

        private boolean blocked(int[] box)
        {
            for (int[] o : obstacles)
            {
                if (HallWays.meets(box, o))
                    return true;
            }
            return beforeSeat(box);
        }

        /** Whether a sleeve would hang over a threshold's road or before the Seat as seen from it. */
        private boolean beforeSeat(int[] box)
        {
            for (var threshold : thresholds)
            {
                if (threshold.closes(box[0], box[1], box[2], box[3], box[4], box[5], true))
                    return true;
            }
            return false;
        }

        /** Whether anything but the space given stands in a box: its walls are where the way comes out. */
        private boolean blockedBut(int[] box, Volume space)
        {
            // A tier's walls are its hall's, which shares its rect
            int[] own = { space.x0() - WALL - CLEAR, space.z0() - WALL - CLEAR, space.x1() + WALL + CLEAR, space.z1() + WALL + CLEAR };
            for (int[] o : obstacles)
            {
                if (!(o[0] == own[0] && o[2] == own[1] && o[3] == own[2] && o[5] == own[3]) && HallWays.meets(box, o))
                    return true;
            }
            // Nor any other space's walls, unpadded
            for (var v : spaces)
            {
                if (!sameRect(v, space) && HallWays.meets(box, new int[] { v.x0() - WALL, v.shellBottom(), v.z0() - WALL, v.x1() + WALL, v.roof(), v.z1() + WALL }))
                    return true;
            }
            return beforeSeat(box);
        }

        private static boolean sameRect(Volume a, Volume b)
        {
            return a.x0() == b.x0() && a.z0() == b.z0() && a.x1() == b.x1() && a.z1() == b.z1();
        }

        private static long id(int x, int y, int z)
        {
            return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
        }
    }
}
