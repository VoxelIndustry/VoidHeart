package net.voxelindustry.voidheart.common.world.daedalus;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The trails of spilled ink that lead through a district to its shroud gate. They follow ways that can be walked without a jump, from the far reaches to
 * the altar, merging on the way, and their stains lie closer and larger the nearer the gate is. Pure, so it is unit tested.
 */
public final class DaedalusInkTrail
{
    /** Trails are begun until no walkable spot is farther than this from one, in steps, or {@link #MOST_TRAILS} are laid. */
    static final int COVER = 16;
    static final int MOST_TRAILS = 14;
    /** Within this many steps of the gate the stains are large, and ink smears the walls too. */
    static final int NEAR = 20;
    /** Within this many steps they are still of the middle size. */
    static final int MIDDLE = 56;
    private static final long SALT = 0x14C_57A1L;

    public enum Size
    {
        FAINT,
        SPILLED,
        POOLED
    }

    /**
     * @param face  the side it clings to, numbered as vanilla's Direction numbers its 3D data values
     * @param steps how far it lies from the gate on foot
     */
    public record Stain(int x, int y, int z, int face, Size size, int steps)
    {
    }

    private DaedalusInkTrail()
    {
    }

    public static List<Stain> of(DistrictPlan plan)
    {
        var gate = plan.shroudGate();
        if (gate == null)
            return List.of();
        var walk = new Walk(plan, gate);
        if (walk.size == 0)
            return List.of();

        var stains = new LinkedHashMap<Long, Stain>();
        var trodden = new boolean[walk.size];
        var away = new int[walk.size];
        Arrays.fill(away, Integer.MAX_VALUE);
        spread(walk, away, new int[] { 0 });
        trodden[0] = true;

        var kept = DaedalusWeeds.kept(plan);
        for (int trail = 0; trail < MOST_TRAILS; trail++)
        {
            // The spot farthest from every trail so far begins the next one
            int start = 0;
            for (int node = 1; node < walk.size; node++)
            {
                if (away[node] != Integer.MAX_VALUE && away[node] > away[start])
                    start = node;
            }
            if (away[start] <= COVER)
                break;

            var laid = new ArrayList<Integer>();
            for (int node = start; node >= 0 && !trodden[node]; node = walk.parent[node])
            {
                trodden[node] = true;
                laid.add(node);
            }
            spread(walk, away, laid.stream().mapToInt(Integer::intValue).toArray());
        }

        for (int node = 0; node < walk.size; node++)
        {
            if (trodden[node])
                stain(plan, walk, node, kept, stains);
        }
        return List.copyOf(stains.values());
    }

    private static void stain(DistrictPlan plan, Walk walk, int node, List<int[]> kept, Map<Long, Stain> stains)
    {
        int x = walk.x[node], y = walk.y[node], z = walk.z[node];
        int steps = walk.steps[node];
        long bits = DaedalusHash.mix(plan.worldSeed, x, z, SALT + y);
        int spacing = steps <= NEAR ? 1 : steps <= MIDDLE ? 2 : 3;
        if (steps % spacing != 0 || DaedalusWeeds.inside(kept, x, y, z))
            return;

        var size = steps <= NEAR ? (DaedalusHash.pick(bits, 3) == 0 ? Size.SPILLED : Size.POOLED)
                : steps <= MIDDLE ? Size.SPILLED : Size.FAINT;
        put(walk, stains, new Stain(x, y, z, 0, size, steps));
        // A wall smear shares no block with the floor's stain
        boolean floored = stains.containsKey(key(x, y, z));
        if (steps > NEAR)
            return;

        // Near the gate the ink spatters wider, onto the floor beside the way and up its walls
        bits = DaedalusHash.mix(bits);
        for (int side = 0; side < Compass.COUNT; side++)
        {
            int besideX = x + Compass.dx(side), besideZ = z + Compass.dz(side);
            long roll = DaedalusHash.mix(bits + side);
            if (DaedalusAllicium.SUPPORT.contains(walk.canvases.get(besideX, y, besideZ)))
            {
                int smearY = floored ? y + 1 : y + DaedalusHash.pick(roll >>> 32, 2);
                if (DaedalusHash.pick(roll, 2) == 0 && !DaedalusWeeds.inside(kept, x, smearY, z))
                    put(walk, stains, new Stain(x, smearY, z, face(side), Size.SPILLED, steps));
            }
            else if (DaedalusHash.pick(roll, 3) == 0 && !DaedalusWeeds.inside(kept, besideX, y, besideZ))
                put(walk, stains, new Stain(besideX, y, besideZ, 0, Size.SPILLED, steps));
        }
    }

    /** Keeps the stain if it has air to lie in and whole stone to lie on, the first of a spot winning. */
    private static void put(Walk walk, Map<Long, Stain> stains, Stain stain)
    {
        int[] toward = stain.face() == 0 ? new int[] { 0, -1, 0 } : stain.face() == 2 ? new int[] { 0, 0, -1 }
                : stain.face() == 3 ? new int[] { 0, 0, 1 } : stain.face() == 4 ? new int[] { -1, 0, 0 } : new int[] { 1, 0, 0 };
        if (walk.canvases.get(stain.x(), stain.y(), stain.z()) != DaedalusMaterial.AIR
            || !DaedalusAllicium.SUPPORT.contains(walk.canvases.get(stain.x() + toward[0], stain.y() + toward[1], stain.z() + toward[2])))
            return;
        stains.putIfAbsent(key(stain.x(), stain.y(), stain.z()), stain);
    }

    /** Vanilla's number for the wall on a compass side. */
    private static int face(int side)
    {
        return side == Compass.NORTH ? 2 : side == Compass.SOUTH ? 3 : side == Compass.WEST ? 4 : 5;
    }

    /** Lowers each node's distance to the trails by what the new sources bring. */
    private static void spread(Walk walk, int[] away, int[] sources)
    {
        var queue = new ArrayDeque<Integer>();
        for (int source : sources)
        {
            away[source] = 0;
            queue.add(source);
        }
        while (!queue.isEmpty())
        {
            int at = queue.poll();
            for (int next : walk.links[at])
            {
                if (next >= 0 && away[next] > away[at] + 1)
                {
                    away[next] = away[at] + 1;
                    queue.add(next);
                }
            }
        }
    }

    static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (y & 0xFFF);
    }

    /** Every spot of the district walked from before the altar, without jumps or drops, so that each step can be taken both ways. */
    private static final class Walk
    {
        final DaedalusAllicium.Canvases canvases;
        int[] x = new int[1024], y = new int[1024], z = new int[1024], parent = new int[1024], steps = new int[1024];
        int[][] links = new int[1024][];
        int size;

        private final DistrictPos pos;
        private final Map<Long, Integer> found = new java.util.HashMap<>();

        Walk(DistrictPlan plan, ShroudGate gate)
        {
            canvases = new DaedalusAllicium.Canvases(plan);
            pos = plan.pos;
            int startX = gate.worldX(0, ShroudGate.ALTAR_DEPTH + 1);
            int startZ = gate.worldZ(0, ShroudGate.ALTAR_DEPTH + 1);
            if (!canStand(startX, gate.y(), startZ))
                return;
            add(startX, gate.y(), startZ, -1);
            for (int at = 0; at < size; at++)
            {
                var near = new int[Compass.COUNT];
                for (int side = 0; side < Compass.COUNT; side++)
                    near[side] = step(at, x[at] + Compass.dx(side), z[at] + Compass.dz(side));
                links[at] = near;
            }
        }

        private int step(int from, int toX, int toZ)
        {
            int height = y[from];
            if (canStand(toX, height, toZ))
                return add(toX, height, toZ, from);
            if (canvases.get(toX, height, toZ).isStep() && canStand(toX, height + 1, toZ))
                return add(toX, height + 1, toZ, from);
            if (canvases.get(x[from], height - 1, z[from]).isStep() && canStand(toX, height - 1, toZ))
                return add(toX, height - 1, toZ, from);
            return -1;
        }

        private boolean canStand(int atX, int atY, int atZ)
        {
            if (atX < pos.originX() || atX >= pos.originX() + DistrictPos.SIZE || atZ < pos.originZ() || atZ >= pos.originZ() + DistrictPos.SIZE
                || atY < 1 || atY >= DistrictPos.TOP_Y - 1)
                return false;
            var feet = canvases.get(atX, atY, atZ);
            return feet.isPassable() && feet != DaedalusMaterial.OPENING && feet != DaedalusMaterial.WATER
                   && canvases.get(atX, atY + 1, atZ).isPassable() && !canvases.get(atX, atY - 1, atZ).isPassable();
        }

        private int add(int atX, int atY, int atZ, int from)
        {
            long key = key(atX, atY, atZ);
            var known = found.get(key);
            if (known != null)
                return known;
            if (size == x.length)
            {
                int room = size * 2;
                x = Arrays.copyOf(x, room);
                y = Arrays.copyOf(y, room);
                z = Arrays.copyOf(z, room);
                parent = Arrays.copyOf(parent, room);
                steps = Arrays.copyOf(steps, room);
                links = Arrays.copyOf(links, room);
            }
            x[size] = atX;
            y[size] = atY;
            z[size] = atZ;
            parent[size] = from;
            steps[size] = from < 0 ? 0 : steps[from] + 1;
            found.put(key, size);
            return size++;
        }
    }

    /** The stains lying in the chunk whose lowest corner this is. */
    public static List<Stain> inChunk(List<Stain> stains, int minX, int minZ)
    {
        var found = new ArrayList<Stain>();
        for (var stain : stains)
        {
            if (stain.x() >= minX && stain.x() < minX + 16 && stain.z() >= minZ && stain.z() < minZ + 16)
                found.add(stain);
        }
        return found;
    }
}
