package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.content.crystal.BundleSize;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The allicium grown in a district: {@link #MIN} to {@link #MAX} clusters, each a medium or large bundle with a few smaller ones beside it, on a room's
 * floor against a wall, on its walls, or hung from its ceiling. No cluster grows in a doorway, on a stair or over one, across a passage one block wide,
 * nor near a hazard, a drawer, a horn's mouth or a fixed mob, and none in the hatch, shroud, flooded or stack rooms. Spots are sampled in an order the
 * plan hashes and tried on painted chunks, so it is worked out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusAllicium
{
    public static final int MIN = 3;
    public static final int MAX = 6;
    /** How far apart two clusters' hearts stand, at the least, across the ground. */
    static final int SPACING = 12;
    /** How far from anything a hazard or warden needs that a cluster keeps. */
    static final int CLEARANCE = 2;
    /** Spots sampled before the district settles for the clusters it has. */
    private static final int ATTEMPTS = 6000;
    private static final long SALT = 0xA111_C1A0L;

    /** Facings, numbered as vanilla's Direction numbers its 3D data values. */
    public static final int DOWN = 0;
    public static final int UP = 1;
    public static final int NORTH = 2;
    public static final int SOUTH = 3;
    public static final int WEST = 4;
    public static final int EAST = 5;

    private static final int[] FACING_DX = { 0, 0, 0, 0, -1, 1 };
    private static final int[] FACING_DY = { -1, 1, 0, 0, 0, 0 };
    private static final int[] FACING_DZ = { 0, 0, -1, 1, 0, 0 };

    private static final Set<RoomShape> GROWN_IN = EnumSet.of(RoomShape.PLAIN, RoomShape.CELL, RoomShape.COLONNADE, RoomShape.CHAMBER, RoomShape.VAULT,
            RoomShape.PIT, RoomShape.ATRIUM);
    /** What a bundle can stand on: whole stone, never a lamp, a stair, a carpet or a fixture. */
    private static final Set<DaedalusMaterial> SUPPORT = EnumSet.of(DaedalusMaterial.FILL, DaedalusMaterial.FLOOR, DaedalusMaterial.FLOOR_TRIM,
            DaedalusMaterial.FLOOR_INLAY, DaedalusMaterial.WALL, DaedalusMaterial.PANEL, DaedalusMaterial.TRIM, DaedalusMaterial.CEILING);
    private static final Set<DaedalusMaterial> PASSAGE = EnumSet.of(DaedalusMaterial.OPENING, DaedalusMaterial.ARCH_NORTH, DaedalusMaterial.ARCH_EAST,
            DaedalusMaterial.ARCH_SOUTH, DaedalusMaterial.ARCH_WEST, DaedalusMaterial.STAIRS_NORTH, DaedalusMaterial.STAIRS_EAST,
            DaedalusMaterial.STAIRS_SOUTH, DaedalusMaterial.STAIRS_WEST, DaedalusMaterial.SLAB, DaedalusMaterial.SLAB_TOP, DaedalusMaterial.HATCH,
            DaedalusMaterial.SHROUD);

    /**
     * @param facing where it points, one of {@link #UP}, {@link #DOWN}, {@link #NORTH}, {@link #SOUTH}, {@link #WEST} or {@link #EAST}; it stands on
     *               the block the other way
     */
    public record Bundle(int x, int y, int z, int facing, BundleSize size)
    {
    }

    record Spot(int x, int y, int z, int facing)
    {
    }

    private DaedalusAllicium()
    {
    }

    public static List<Bundle> of(DistrictPlan plan)
    {
        var rooms = new ArrayList<Room>();
        for (var room : plan.rooms())
        {
            if (GROWN_IN.contains(room.shape()) && room != plan.pendulumAtrium())
                rooms.add(room);
        }
        if (rooms.isEmpty())
            return List.of();

        long bits = DaedalusHash.mix(plan.worldSeed, plan.pos.x(), plan.pos.z(), SALT);
        int wanted = MIN + DaedalusHash.pick(bits >>> 32, MAX - MIN + 1);
        var canvases = new Canvases(plan);
        var avoided = avoided(plan);
        var hearts = new ArrayList<Spot>();
        var bundles = new ArrayList<Bundle>();
        long state = bits;
        for (int attempt = 0; attempt < ATTEMPTS && hearts.size() < wanted; attempt++)
        {
            state = DaedalusHash.mix(state);
            var spot = sample(plan, rooms.get(DaedalusHash.pick(state, rooms.size())), DaedalusHash.mix(state));
            if (hearts.stream().anyMatch(heart -> Math.max(Math.abs(heart.x() - spot.x()), Math.abs(heart.z() - spot.z())) < SPACING))
                continue;
            if (nearAvoided(avoided, spot) || !fits(canvases, spot))
                continue;

            state = DaedalusHash.mix(state);
            hearts.add(spot);
            bundles.add(new Bundle(spot.x(), spot.y(), spot.z(), spot.facing(), DaedalusHash.pick(state, 5) < 2 ? BundleSize.LARGE : BundleSize.MEDIUM));
            state = DaedalusHash.mix(state);
            int satellites = 1 + DaedalusHash.pick(state, 3);
            for (var beside : beside(spot))
            {
                if (satellites == 0)
                    break;
                if (nearAvoided(avoided, beside) || bundles.stream().anyMatch(held -> touches(held, beside)) || !fits(canvases, beside, bundles))
                    continue;
                state = DaedalusHash.mix(state);
                bundles.add(new Bundle(beside.x(), beside.y(), beside.z(), beside.facing(), DaedalusHash.pick(state, 3) == 0 ? BundleSize.MEDIUM : BundleSize.SMALL));
                satellites--;
            }
        }
        return List.copyOf(bundles);
    }

    /**
     * A spot somewhere in one of the room's cells, hashed from the bits: on its floor, on a wall of its lowest tier one or two blocks over the floor, or
     * hung from its ceiling. Most fall inside stone or in mid-air and are thrown away by {@link #fits}.
     */
    private static Spot sample(DistrictPlan plan, Room room, long bits)
    {
        int i = room.minI() + DaedalusHash.pick(bits, room.maxI() - room.minI() + 1);
        bits = DaedalusHash.mix(bits);
        int j = room.minJ() + DaedalusHash.pick(bits, room.maxJ() - room.minJ() + 1);
        bits = DaedalusHash.mix(bits);
        int x = plan.pos.originX() + i * DistrictPos.CELL + DaedalusHash.pick(bits, DistrictPos.CELL);
        bits = DaedalusHash.mix(bits);
        int z = plan.pos.originZ() + j * DistrictPos.CELL + DaedalusHash.pick(bits, DistrictPos.CELL);
        bits = DaedalusHash.mix(bits);
        int floor = DistrictPos.floorY(room.minK()) + 1;
        return switch (DaedalusHash.pick(bits, 4))
        {
            case 0 -> new Spot(x, floor, z, UP);
            case 1 -> new Spot(x, DistrictPos.floorY(room.maxK() + 1) - 1, z, DOWN);
            default ->
            {
                bits = DaedalusHash.mix(bits);
                yield new Spot(x, floor + 1 + DaedalusHash.pick(bits, 2), z, NORTH + DaedalusHash.pick(bits >>> 32, 4));
            }
        };
    }

    /** The spots right beside a heart on the same face it grows from, nearest first. */
    private static List<Spot> beside(Spot heart)
    {
        var out = new ArrayList<Spot>();
        int f = heart.facing();
        for (int a = -1; a <= 1; a++)
        {
            for (int b = -1; b <= 1; b++)
            {
                if (a == 0 && b == 0)
                    continue;
                // Across the face it stands on: x and z on a floor or ceiling, along the wall and up it on a wall
                int x = heart.x(), y = heart.y(), z = heart.z();
                if (f == UP || f == DOWN)
                {
                    x += a;
                    z += b;
                }
                else if (FACING_DX[f] != 0)
                {
                    z += a;
                    y += b;
                }
                else
                {
                    x += a;
                    y += b;
                }
                out.add(new Spot(x, y, z, f));
            }
        }
        out.sort((p, q) -> Integer.compare(Math.abs(p.x() - heart.x()) + Math.abs(p.y() - heart.y()) + Math.abs(p.z() - heart.z()),
                Math.abs(q.x() - heart.x()) + Math.abs(q.y() - heart.y()) + Math.abs(q.z() - heart.z())));
        return out;
    }

    static boolean fits(Canvases canvases, Spot spot)
    {
        return fits(canvases, spot, List.of());
    }

    /**
     * A bundle fits in air, on whole stone behind it, with no doorway, arch, stair or hatch beside it. On a floor or low on a wall it takes a block someone
     * could walk through, so it grows there only where the way stays open around it, counting the bundles already grown as stone. Hung from a ceiling,
     * two blocks of air must lie under it and no stair below that, so it never takes a tread's headroom. On a wall it hangs over bare floor, never over a
     * prop someone could climb onto.
     */
    static boolean fits(Canvases canvases, Spot spot, List<Bundle> grown)
    {
        int f = spot.facing();
        int x = spot.x(), y = spot.y(), z = spot.z();
        if (canvases.get(x, y, z) != DaedalusMaterial.AIR || !SUPPORT.contains(canvases.get(x - FACING_DX[f], y - FACING_DY[f], z - FACING_DZ[f])))
            return false;
        for (int side = 0; side < Compass.COUNT; side++)
        {
            if (PASSAGE.contains(canvases.get(x + Compass.dx(side), y, z + Compass.dz(side))))
                return false;
        }
        if (f == DOWN)
        {
            for (int below = 1; below <= 2; below++)
            {
                if (canvases.get(x, y - below, z) != DaedalusMaterial.AIR)
                    return false;
            }
            for (int below = 3; below <= 8; below++)
            {
                if (PASSAGE.contains(canvases.get(x, y - below, z)))
                    return false;
            }
            return true;
        }

        int feet = y;
        if (f != UP)
        {
            var under = DaedalusMaterial.AIR;
            while (feet > y - 3 && (under = canvases.get(x, feet - 1, z)) == DaedalusMaterial.AIR)
                feet--;
            if (!SUPPORT.contains(under))
                return false;
            // High on a wall, over the head of whoever walks under it
            if (y - feet >= 2)
                return true;
        }
        return keepsTheWayOpen(canvases, grown, x, feet, z);
    }

    /**
     * Whether taking the block at those feet leaves every way past it open: it stands against a wall, in no passage one block wide, and the ways beside it
     * meet round its front.
     */
    private static boolean keepsTheWayOpen(Canvases canvases, List<Bundle> grown, int x, int feet, int z)
    {
        int open = 0;
        var opens = new boolean[Compass.COUNT];
        for (int side = 0; side < Compass.COUNT; side++)
        {
            opens[side] = walkable(canvases, grown, x + Compass.dx(side), feet, z + Compass.dz(side));
            if (opens[side])
                open++;
        }
        if (open == Compass.COUNT || open == 0)
            return false;
        if (open == 1)
            return true;
        if (open == 2)
        {
            int a = -1, b = -1;
            for (int side = 0; side < Compass.COUNT; side++)
            {
                if (!opens[side])
                    continue;
                if (a < 0)
                    a = side;
                else
                    b = side;
            }
            if (b == Compass.opposite(a))
                return false;
            // A corner: the block between its two ways must be open too, or it is the bend of a passage one block wide
            return walkable(canvases, grown, x + Compass.dx(a) + Compass.dx(b), feet, z + Compass.dz(a) + Compass.dz(b));
        }
        // Along a wall: the two ways beside it along the wall must meet round its front
        int wall = 0;
        while (opens[wall])
            wall++;
        int front = Compass.opposite(wall);
        int left = Compass.clockwise(front);
        int right = Compass.opposite(left);
        return walkable(canvases, grown, x + Compass.dx(front) + Compass.dx(left), feet, z + Compass.dz(front) + Compass.dz(left))
               && walkable(canvases, grown, x + Compass.dx(front) + Compass.dx(right), feet, z + Compass.dz(front) + Compass.dz(right));
    }

    private static boolean walkable(Canvases canvases, List<Bundle> grown, int x, int feet, int z)
    {
        for (var bundle : grown)
        {
            if (bundle.x() == x && bundle.z() == z && (bundle.y() == feet || bundle.y() == feet + 1))
                return false;
        }
        return canvases.get(x, feet, z).isPassable() && canvases.get(x, feet + 1, z).isPassable() && !canvases.get(x, feet - 1, z).isPassable();
    }

    /**
     * Every block a hazard, warden or fixture of the district needs kept clear around it, as {minX, minY, minZ, maxX, maxY, maxZ, clearance}. A horn or
     * drawer only needs the block before it, since warrens are lined with horns.
     */
    private static List<int[]> avoided(DistrictPlan plan)
    {
        var out = new ArrayList<int[]>();
        for (var horn : plan.horns())
            out.add(new int[] { horn.x(), horn.y(), horn.z(), horn.x(), horn.y(), horn.z(), 1 });
        for (var drawer : plan.drawers())
            out.add(new int[] { drawer.x(), drawer.y(), drawer.z(), drawer.x(), drawer.y(), drawer.z(), 1 });
        for (var intake : plan.intakes())
            out.add(new int[] { intake.x(), intake.y(), intake.z(), intake.x(), intake.y(), intake.z(), CLEARANCE });
        // A collar pair arcs across its aisle, so the whole span between the two columns is kept
        for (var arc : plan.arcs())
        {
            int span = DistrictPos.CELL;
            out.add(arc.alongX() ? new int[] { arc.x() - span, arc.y() - 3, arc.z(), arc.x() + span, arc.y() + 3, arc.z(), CLEARANCE }
                    : new int[] { arc.x(), arc.y() - 3, arc.z() - span, arc.x(), arc.y() + 3, arc.z() + span, CLEARANCE });
        }
        for (var bay : plan.stacks())
        {
            int[] zone = DaedalusStacks.zone(bay);
            out.add(new int[] { zone[0], bay.y() - 1, zone[1], zone[2], bay.y() + DaedalusStacks.HEIGHT, zone[3], CLEARANCE });
        }
        for (var flight : plan.flights())
            out.add(new int[] { flight.wellX(), flight.groundY(), flight.wellZ(), flight.wellX() + flight.size() - 1, flight.highY() + 4,
                    flight.wellZ() + flight.size() - 1, CLEARANCE });
        for (var placement : plan.mobs().placements())
        {
            if (placement.localX() == DaedalusMobPlan.ANYWHERE)
                continue;
            int x = plan.pos.originX() + placement.i() * DistrictPos.CELL + placement.localX();
            int z = plan.pos.originZ() + placement.j() * DistrictPos.CELL + placement.localZ();
            int y = DistrictPos.floorY(placement.k()) + 1;
            out.add(new int[] { x, y, z, x, y + 1, z, CLEARANCE });
        }
        return out;
    }

    private static boolean nearAvoided(List<int[]> avoided, Spot spot)
    {
        for (var box : avoided)
        {
            int clear = box[6];
            if (spot.x() >= box[0] - clear && spot.x() <= box[3] + clear && spot.y() >= box[1] - clear && spot.y() <= box[4] + clear
                && spot.z() >= box[2] - clear && spot.z() <= box[5] + clear)
                return true;
        }
        return false;
    }

    private static boolean touches(Bundle held, Spot spot)
    {
        return held.x() == spot.x() && held.y() == spot.y() && held.z() == spot.z();
    }

    /** The bundles lying in the chunk whose lowest corner this is. */
    public static List<Bundle> inChunk(List<Bundle> bundles, int minX, int minZ)
    {
        var found = new ArrayList<Bundle>();
        for (var bundle : bundles)
        {
            if (bundle.x() >= minX && bundle.x() < minX + 16 && bundle.z() >= minZ && bundle.z() < minZ + 16)
                found.add(bundle);
        }
        return found;
    }

    /** The chunks of the district painted as they are first asked about. */
    static final class Canvases
    {
        private final DistrictPlan plan;
        private final Map<Long, DaedalusCanvas> painted = new HashMap<>();

        Canvases(DistrictPlan plan)
        {
            this.plan = plan;
        }

        DaedalusMaterial get(int x, int y, int z)
        {
            if (y < 0 || y > DistrictPos.TOP_Y)
                return DaedalusMaterial.FILL;
            int chunkX = Math.floorDiv(x, 16);
            int chunkZ = Math.floorDiv(z, 16);
            var canvas = painted.computeIfAbsent((long) chunkX << 32 | (chunkZ & 0xFFFFFFFFL), key ->
            {
                var fresh = new DaedalusCanvas(16, 16);
                fresh.reset(chunkX * 16, chunkZ * 16);
                DistrictPainter.paint(plan, fresh);
                return fresh;
            });
            return canvas.get(x, y, z);
        }
    }
}
