package net.voxelindustry.voidheart.common.world.daedalus;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The catalogue drawers set into the walls of the room an archive's Registrar keeps, which it files what it stamps out of players' hands into. Four to
 * six of them, each in a blind stretch of the room's outer wall on its floor tier, at the height of a face, with room to stand before it and at least
 * {@link #SPACING} from the next, and none where a bay of stacks rolls. What stands before a wall is only known by painting, so the spots are tried on painted chunks in an order the plan
 * hashes, and the first that fit are kept; it is worked out the same wherever it is asked. Pure, so it is unit tested.
 */
public final class DaedalusDrawers
{
    /** How high over the floor block a drawer is set: the second block up, at the face of whoever stands before it. */
    static final int HEIGHT = 2;
    public static final int MIN = 4;
    public static final int MAX = 6;
    /** How far apart two drawers stand, at the least, across the ground. */
    static final int SPACING = 3;
    /** The places along a cell's side a drawer may take: any but the corners, since doors, windows and what dresses the wall are told by painting. */
    private static final int[] LATERALS = { 1, 2, 3, 4, 5, DistrictPos.CELL - 2 };
    private static final int LAST = DistrictPos.CELL - 1;
    private static final long SALT = 0xD0A7_E125L;

    /**
     * @param facing the {@link Compass} side its front opens to, into the room
     */
    public record Drawer(int x, int y, int z, int facing)
    {
        /** Where whoever stands before it stands. */
        public int frontX()
        {
            return x + Compass.dx(facing);
        }

        public int frontZ()
        {
            return z + Compass.dz(facing);
        }
    }

    private DaedalusDrawers()
    {
    }

    public static List<Drawer> of(DistrictPlan plan)
    {
        if (DaedalusWardens.of(plan.theme) != DaedalusMob.REGISTRAR)
            return List.of();
        var room = registrarRoom(plan);
        if (room == null)
            return List.of();

        var candidates = candidates(plan, room);
        long bits = DaedalusHash.mix(plan.worldSeed, plan.pos.x(), plan.pos.z(), SALT);
        shuffle(candidates, bits);
        int wanted = MIN + DaedalusHash.pick(bits >>> 32, MAX - MIN + 1);

        var canvases = new Canvases(plan);
        var drawers = new ArrayList<Drawer>();
        for (var candidate : candidates)
        {
            if (drawers.size() >= wanted)
                break;
            if (fits(canvases, candidate) && !inBay(plan, candidate) && drawers.stream().noneMatch(other -> near(other, candidate)))
                drawers.add(candidate);
        }
        return List.copyOf(drawers);
    }

    /** The garrison room the district's Registrar was placed in, or null when it found no room to stand. */
    static @Nullable Room registrarRoom(DistrictPlan plan)
    {
        for (var placement : plan.mobs().placements())
        {
            if (placement.mob() == DaedalusMob.REGISTRAR && placement.garrison() != DaedalusMobPlan.NO_GARRISON)
                return plan.garrisons().rooms().get(placement.garrison());
        }
        return null;
    }

    /** Every blind stretch of the room's outer wall on its floor tier, at the drawers' height. */
    private static List<Drawer> candidates(DistrictPlan plan, Room room)
    {
        var found = new ArrayList<Drawer>();
        int k = room.minK();
        int y = DistrictPos.floorY(k) + HEIGHT;
        for (int j = room.minJ(); j <= room.maxJ(); j++)
        {
            for (int i = room.minI(); i <= room.maxI(); i++)
            {
                for (int side = 0; side < Compass.COUNT; side++)
                {
                    if (plan.room(i + Compass.dx(side), k, j + Compass.dz(side)) == room || plan.isOpen(i, k, j, side))
                        continue;
                    int cellX = plan.pos.originX() + i * DistrictPos.CELL;
                    int cellZ = plan.pos.originZ() + j * DistrictPos.CELL;
                    int along = side == Compass.NORTH || side == Compass.WEST ? 0 : LAST;
                    for (int lateral : LATERALS)
                    {
                        int x = cellX + (Compass.isAlongX(side) ? along : lateral);
                        int z = cellZ + (Compass.isAlongX(side) ? lateral : along);
                        found.add(new Drawer(x, y, z, Compass.opposite(side)));
                    }
                }
            }
        }
        return found;
    }

    /** A drawer fits where its block is the room's wall, and before it is air to stand in over a floor. */
    private static boolean fits(Canvases canvases, Drawer drawer)
    {
        var wall = canvases.get(drawer.x(), drawer.y(), drawer.z());
        if (wall != DaedalusMaterial.WALL && wall != DaedalusMaterial.PANEL)
            return false;
        int x = drawer.frontX();
        int z = drawer.frontZ();
        int feet = drawer.y() - HEIGHT + 1;
        return canvases.get(x, feet, z) == DaedalusMaterial.AIR && canvases.get(x, feet + 1, z) == DaedalusMaterial.AIR
               && canvases.get(x, feet - 1, z) != DaedalusMaterial.AIR;
    }

    /** Whether whoever stands before the drawer would stand where a bay of stacks rolls, or where it pushes out what it crushes. */
    static boolean inBay(DistrictPlan plan, Drawer drawer)
    {
        int x = drawer.frontX();
        int z = drawer.frontZ();
        int feet = drawer.y() - HEIGHT + 1;
        for (var bay : plan.stacks())
        {
            int[] zone = DaedalusStacks.zone(bay);
            if (feet + 1 >= bay.y() && feet < bay.y() + DaedalusStacks.HEIGHT && x >= zone[0] && x <= zone[2] && z >= zone[1] && z <= zone[3])
                return true;
        }
        return false;
    }

    private static boolean near(Drawer a, Drawer b)
    {
        return Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z())) < SPACING;
    }

    private static void shuffle(List<Drawer> drawers, long bits)
    {
        long state = bits;
        for (int index = drawers.size() - 1; index > 0; index--)
        {
            state = DaedalusHash.mix(state);
            int swap = DaedalusHash.pick(state, index + 1);
            var held = drawers.get(index);
            drawers.set(index, drawers.get(swap));
            drawers.set(swap, held);
        }
    }

    /** The drawers lying in the chunk whose lowest corner this is. */
    public static List<Drawer> inChunk(List<Drawer> drawers, int minX, int minZ)
    {
        var found = new ArrayList<Drawer>();
        for (var drawer : drawers)
        {
            if (drawer.x() >= minX && drawer.x() < minX + 16 && drawer.z() >= minZ && drawer.z() < minZ + 16)
                found.add(drawer);
        }
        return found;
    }

    /** The chunks of the district painted as they are first asked about. */
    private static final class Canvases
    {
        private final DistrictPlan plan;
        private final Map<Long, DaedalusCanvas> painted = new HashMap<>();

        private Canvases(DistrictPlan plan)
        {
            this.plan = plan;
        }

        DaedalusMaterial get(int x, int y, int z)
        {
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
