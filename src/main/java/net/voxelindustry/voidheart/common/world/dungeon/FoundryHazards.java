package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Foundry's machines, set once its rooms and mobs are settled: drop presses hung over open floor on a ram guide from the ceiling, each beating on a
 * die set flush in the floor, and belts in the floor running into some of the dies. A press may hang over a walkway, as a smoker may lie in one: its
 * housing stays above a walkway's headroom, its hammer is never a block, and its die and belts are floor, so every way stays open and crossing it is a
 * question of timing. More presses stand in harder foundries, never harder ones.
 * <p>
 * It draws from a random of its own, so the rest of a foundry's layout is the same with or without them.
 */
final class FoundryHazards
{
    /** How high over the floor a housing hangs, highest first: the hammer rests in the cell under it, clear of a walkway's headroom where it can. */
    static final int[] HOUSING_HEIGHTS = { 5, 4 };
    /** The longest ram guide from a ceiling down to a housing. */
    static final int MOST_GUIDE = 9;
    static final int SPACING = 4;
    static final double ENTRY_CLEARANCE = 8;
    static final int MIN_BELT = 3;
    static final int MOST_BELT = 9;

    private static final long SALT = 0xF0_0D_2E55L;
    private static final int[] PRESSES_PER_SIZE = { 2, 6, 14 };
    private static final double BELT_CHANCE = 0.65;
    private static final int ATTEMPTS = 40;
    /** How far under a room's lowest plane a floor is looked for, since warping can sink one. */
    private static final int CELL_MARGIN = 2;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> presses = new ArrayList<>();
    private final List<int[]> belts = new ArrayList<>();

    FoundryHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
                   List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    /**
     * @return each press's housing as x, y, z
     */
    List<int[]> build()
    {
        if (rooms.isEmpty())
            return presses;
        int wanted = Math.max(1, PRESSES_PER_SIZE[blueprint.size().ordinal()] * (2 + Math.max(1, blueprint.difficulty())) / 4);
        long totalArea = 0;
        for (var room : rooms)
            totalArea += area(room);

        for (int attempt = 0; attempt < wanted * ATTEMPTS && presses.size() < wanted; attempt++)
        {
            var room = pickByArea(totalArea);
            int x = room.minX() + 1 + random.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
            int z = room.minZ() + 1 + random.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
            for (int y = room.maxY(); y > room.minY() - CELL_MARGIN; y--)
            {
                if (tryPress(x, y, z))
                    break;
            }
        }
        return presses;
    }

    /**
     * Each belt as the x, y, z of its first cell and the ordinal of the way it runs, for tests and previews.
     */
    List<int[]> belts()
    {
        return belts;
    }

    /**
     * @param y the open cell standing on the floor where the die would go
     */
    private boolean tryPress(int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.material(x, y, z).isOpen() || !isPlainFloor(grid.material(x, y - 1, z)))
            return false;
        int floor = y - 1;
        if (!farFromEntry(x, y, z) || !clearOfPresses(x, z))
            return false;

        for (int height : HOUSING_HEIGHTS)
        {
            int housing = floor + height;
            if (!isColumnOpen(x, floor + 1, housing - 1, z) || !isFree(x, housing, z))
                continue;
            int ceiling = ceilingOver(x, housing, z);
            // Nothing planned may stand in the hammer's way, nor cling where the housing and its guide will be
            if (ceiling < 0 || !clearOfMobs(x, floor + 1, ceiling - 1, z))
                continue;

            for (int guide = housing + 1; guide < ceiling; guide++)
                grid.set(x, guide, z, METAL_CUT, Direction.UP);
            grid.set(x, housing, z, DROP_PRESS);
            grid.set(x, floor, z, PRESS_DIE);
            presses.add(new int[] { x, housing, z });
            if (random.nextDouble() < BELT_CHANCE)
                layBelt(x, floor, z);
            return true;
        }
        return false;
    }

    /**
     * The y of the solid ceiling a housing at {@code housing} would hang from, its guide running through free cells between, or -1 if none is near
     * enough.
     */
    private int ceilingOver(int x, int housing, int z)
    {
        for (int y = housing + 1; y <= housing + 1 + MOST_GUIDE; y++)
        {
            if (!grid.isInside(x, y, z))
                return -1;
            var material = grid.material(x, y, z);
            if (material.isAnchor() && material.isCube())
                return y;
            if (!isFree(x, y, z))
                return -1;
        }
        return -1;
    }

    /**
     * A belt running into the die from one side, across plain floor with open air over it, as long as the floor allows up to a length of its own.
     */
    private void layBelt(int x, int floor, int z)
    {
        var sides = new ArrayList<>(List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST));
        for (int i = sides.size() - 1; i > 0; i--)
            java.util.Collections.swap(sides, i, random.nextInt(i + 1));
        int wanted = MIN_BELT + random.nextInt(MOST_BELT - MIN_BELT + 1);

        for (var runs : sides)
        {
            int length = 0;
            while (length < wanted)
            {
                int bx = x - runs.getStepX() * (length + 1);
                int bz = z - runs.getStepZ() * (length + 1);
                // A belt stops short of the entry and of any planned mob, which would otherwise be carried under the hammer
                if (!grid.isInside(bx, floor + 1, bz) || !isPlainFloor(grid.material(bx, floor, bz)) || !grid.material(bx, floor + 1, bz).isOpen()
                    || !farFromEntry(bx, floor + 1, bz) || !clearOfMobs(bx, floor + 1, floor + 1, bz))
                    break;
                length++;
            }
            if (length < MIN_BELT)
                continue;
            for (int step = 1; step <= length; step++)
                grid.set(x - runs.getStepX() * step, floor, z - runs.getStepZ() * step, CONVEYOR, runs);
            belts.add(new int[] { x - runs.getStepX() * length, floor, z - runs.getStepZ() * length, runs.ordinal() });
            return;
        }
    }

    /** Floor a die or belt can be set into: a solid cube people stand on, never a step, a pool's bed or another machine. */
    static boolean isPlainFloor(DungeonMaterial material)
    {
        return switch (material)
        {
            case FLOOR, FLOOR_TRIM, PANEL, ROCK, ROCK_NATIVE, METAL_CUT, CEILING, WALL -> true;
            default -> false;
        };
    }

    private boolean isColumnOpen(int x, int bottom, int top, int z)
    {
        for (int y = bottom; y <= top; y++)
        {
            if (!grid.isInside(x, y, z) || !grid.material(x, y, z).isOpen())
                return false;
        }
        return true;
    }

    private boolean isFree(int x, int y, int z)
    {
        return grid.isInside(x, y, z) && grid.material(x, y, z).isOpen() && !safe.test(x, y, z);
    }

    private static long area(DungeonRoom room)
    {
        return (long) (room.maxX() - room.minX() + 1) * (room.maxZ() - room.minZ() + 1);
    }

    private DungeonRoom pickByArea(long totalArea)
    {
        long pick = (long) (random.nextDouble() * totalArea);
        for (var room : rooms)
        {
            pick -= area(room);
            if (pick < 0)
                return room;
        }
        return rooms.getLast();
    }

    private boolean clearOfPresses(int x, int z)
    {
        for (var other : presses)
        {
            if (Math.abs(other[0] - x) < SPACING && Math.abs(other[2] - z) < SPACING)
                return false;
        }
        return true;
    }

    private boolean clearOfMobs(int x, int bottom, int top, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && mob.y() <= top && mob.y() + mob.mob().height >= bottom)
                return false;
        }
        return true;
    }

    private boolean farFromEntry(int x, int y, int z)
    {
        double dx = x - entry[0];
        double dy = y - entry[1];
        double dz = z - entry[2];
        return dx * dx + dy * dy + dz * dz > ENTRY_CLEARANCE * ENTRY_CLEARANCE;
    }
}
