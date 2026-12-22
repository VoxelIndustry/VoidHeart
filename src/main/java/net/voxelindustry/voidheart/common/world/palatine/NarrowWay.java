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
 * lattice's piers, the processionals' balconies and the fallen shards' tips.
 *
 * @param door    the sealed door it starts behind
 * @param squares its landings in order, {x, y, z} of each one's least corner and its floor's height, from the one in the wall behind the wicket to the
 *                one in the far wall behind its own door
 * @param target  the space it comes out in
 * @param axis    the axis it comes out along
 * @param sense   which way along that axis it comes out
 */
record NarrowWay(SealedDoor door, List<int[]> squares, Volume target, int axis, int sense)
{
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
    /** How far a way may run straight out of its last landing into the wall it comes out of. */
    private static final int STUB = 12;
    /** A space it comes out in keeps its door this far from its corners. */
    private static final int CORNER = 6;
    private static final int TURN_COST = 6;
    private static final int FLIGHT_COST = 4;
    /** How high over a fallen shard's well's roof its tip may break out. */
    private static final int SHARD_TIP = 32;
    /** How far a processional's balcony reaches past its end. */
    private static final int BALCONY = 32;
    private static final Cache<SealedDoor, Optional<NarrowWay>> WAYS = CacheBuilder.newBuilder().maximumSize(256).build();

    /** The way behind a door, or null if none finds room. */
    static @Nullable NarrowWay of(long key, SealedDoor door)
    {
        try
        {
            return WAYS.get(door, () -> Optional.ofNullable(new Planner(key, door).plan())).orElse(null);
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
        int reach = REACH + PITCH + WALL;
        for (int rz = PalatineReach.regionOf(minZ - reach); rz <= PalatineReach.regionOf(maxZ + reach); rz++)
        {
            for (int rx = PalatineReach.regionOf(minX - reach); rx <= PalatineReach.regionOf(maxX + reach); rx++)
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
        for (int[] s : squares)
        {
            if (s[0] - PITCH <= maxX && s[0] + PITCH >= minX && s[2] - PITCH <= maxZ && s[2] + PITCH >= minZ)
                return true;
        }
        return false;
    }

    /** How far it runs, landing to landing. */
    int length()
    {
        int length = 0;
        for (int n = 1; n < squares.size(); n++)
            length += Math.abs(squares.get(n)[0] - squares.get(n - 1)[0]) + Math.abs(squares.get(n)[2] - squares.get(n - 1)[2]);
        return length;
    }

    /** Where one stands inside the far door, on the target's floor: {x, y, z}. */
    int[] exit()
    {
        int[] last = squares.getLast();
        int along = axis == X ? (sense > 0 ? last[0] + WIDE + 1 : last[0] - 2) : (sense > 0 ? last[2] + WIDE + 1 : last[2] - 2);
        return axis == X ? new int[] { along, last[1], last[2] + 1 } : new int[] { last[0] + 1, last[1], along };
    }

    /** Where one stands inside it just behind the wicket: {x, y, z}. */
    int[] entry()
    {
        int[] first = squares.getFirst();
        return new int[] { first[0] + 1, first[1], first[2] + 1 };
    }

    /**
     * Lays it: its sleeve into {@code sleeves}, laid with the frame; the room inside, its treads, filament, slits and the far door into {@code inside},
     * laid after everything, so its pieces never fill one another and it cuts through the walls it comes out of.
     */
    void lay(List<PlanBox> sleeves, List<PlanBox> inside)
    {
        var air = new ArrayList<PlanBox>();
        var finish = new ArrayList<PlanBox>();
        for (int n = 1; n < squares.size(); n++)
            piece(squares.get(n - 1), squares.get(n), sleeves, air, finish);
        inside.addAll(air);
        inside.addAll(finish);
        // The wicket's own leaf, which opens onto the way
        int leaf = door.face() + door.into() * 2;
        int u = door.wicketU();
        var wicket = door.axis() == X ? PalatineMaterial.leaf(true, 0, door.into()) : PalatineMaterial.leaf(true, door.into(), 0);
        inside.add(slab(door.axis(), u, u + SealedDoor.WICKET_WIDE - 1, door.floor(), door.floor() + SealedDoor.WICKET_HIGH - 1, leaf, leaf, wicket));
        // The far door, a leaf of living metal in the wall's face under a carved lintel between dark jambs, as the halls' false doors stand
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
    private static void piece(int[] a, int[] b, List<PlanBox> sleeves, List<PlanBox> air, List<PlanBox> finish)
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
                    finish.add(slab(axis, u, u, stand - 1, stand - 1, across + 1, across + 1, LIGHT));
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
        finish.add(slab(axis, lo, hi, y - 1, y - 1, across + 1, across + 1, LIGHT));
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
        private final List<Threshold> thresholds = new ArrayList<>();
        private Volume gallery;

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
                if (settled.floored() && v.kind() != PalatineVolumes.Kind.SHAFT)
                    floors.add(settled);
                if (v.kind() == PalatineVolumes.Kind.TIER)
                    continue;
                spaces.add(settled);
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
            return search();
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

        private @Nullable NarrowWay search()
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
            var queue = new PriorityQueue<Node>((p, q) -> Integer.compare(p.cost(), q.cost()));
            var best = new HashMap<Long, Integer>();
            queue.add(new Node(first[0], first[1], first[2], axis == X ? (sense > 0 ? 0 : 1) : (sense > 0 ? 2 : 3), 0, null));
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
                if (node.cost() >= LEAST)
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
                        if (blocked(sleeve(at, next)))
                            continue;
                        int cost = node.cost() + PITCH + (dy != 0 ? FLIGHT_COST : 0) + (d != node.from() ? TURN_COST : 0);
                        long nid = id(nx, ny, nz);
                        if (cost < best.getOrDefault(nid, Integer.MAX_VALUE))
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
        private @Nullable NarrowWay exit(Node node, int[] wall)
        {
            for (int d = 0; d < 4; d++)
            {
                int axis = d < 2 ? X : Z;
                int sense = d % 2 == 0 ? 1 : -1;
                for (var space : floors)
                {
                    if (space.y0() != node.y() || sameRect(space, gallery) || !besideOf(space, node, axis))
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
                    if (blockedBut(stretch, space))
                        continue;
                    var squares = new ArrayList<int[]>();
                    squares.add(last);
                    for (var n = node; n != null; n = n.previous())
                        squares.add(new int[] { n.x(), n.y(), n.z() });
                    squares.add(wall);
                    java.util.Collections.reverse(squares);
                    return new NarrowWay(door, List.copyOf(squares), space, axis, sense);
                }
            }
            return null;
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
