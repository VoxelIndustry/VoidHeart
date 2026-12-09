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
 * It draws from a random of its own, so the rest of a foundry's layout is the same with or without them. Last, a Foreman stands by some of the
 * presses, near enough to be lured under one, on top of the mob budget and from a random of its own again, so the presses are the same with or
 * without it.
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
    private static final long FOREMAN_SALT = 0xF0_2E_3A4EL;
    private static final int[] FOREMEN_PER_SIZE = { 1, 2, 3 };
    /** How far from a press a Foreman may stand, and how far from its column it must keep, across x and z. */
    static final int FOREMAN_NEAR_PRESS = 8;
    static final int FOREMAN_OFF_PRESS = 3;
    static final double FOREMAN_ENTRY_CLEARANCE = ENTRY_CLEARANCE;
    /** How far above or below a press's floor a Foreman may stand, and how far apart two stand across x and z. */
    static final int FOREMAN_FLOOR_SPREAD = 2;
    static final int FOREMAN_SPACING = 10;
    /** How far the one Foreman of a cramped foundry looks when nothing near its presses has room. */
    static final int FOREMAN_FAR_PRESS = 14;
    static final int FOREMAN_FAR_SPREAD = 5;
    private static final int FOREMAN_ATTEMPTS = 120;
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
        standForemen();
        return presses;
    }

    /**
     * Stands a Foreman by some of the presses, on plain floor about as high as the press's die, near it but clear of its column, its die and its belts,
     * and well apart from any other Foreman.
     */
    private void standForemen()
    {
        if (presses.isEmpty())
            return;
        var foremanRandom = RandomSource.create(blueprint.seed() ^ FOREMAN_SALT);
        int wanted = Math.max(1, FOREMEN_PER_SIZE[blueprint.size().ordinal()] * (2 + Math.max(1, blueprint.difficulty())) / 4);

        var order = new ArrayList<>(presses);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, foremanRandom.nextInt(i + 1));

        var stood = new ArrayList<int[]>();
        stand(order, stood, wanted, FOREMAN_NEAR_PRESS, FOREMAN_FLOOR_SPREAD, foremanRandom);
        // A cramped foundry may have no room close by, so its one Foreman looks further off before it does without
        if (stood.isEmpty())
            stand(order, stood, 1, FOREMAN_FAR_PRESS, FOREMAN_FAR_SPREAD, foremanRandom);
    }

    private void stand(List<int[]> order, List<int[]> stood, int wanted, int near, int spread, RandomSource foremanRandom)
    {
        for (var press : order)
        {
            if (stood.size() >= wanted)
                break;
            int die = dieUnder(press);
            for (int attempt = 0; attempt < FOREMAN_ATTEMPTS; attempt++)
            {
                int x = press[0] + foremanRandom.nextInt(near * 2 + 1) - near;
                int z = press[2] + foremanRandom.nextInt(near * 2 + 1) - near;
                if (!apartFrom(stood, x, z))
                    continue;
                int y = foremanFloor(x, z, die, spread);
                if (y < 0)
                    continue;
                mobs.add(new DungeonMobTable.Placement(DungeonMob.FOREMAN, x, y, z, Direction.UP, 0));
                stood.add(new int[] { x, y, z });
                break;
            }
        }
    }

    /** The y of the die a press beats on. */
    private int dieUnder(int[] press)
    {
        int y = press[1] - 1;
        while (y > 0 && grid.material(press[0], y, press[2]).isOpen())
            y--;
        return y;
    }

    private static boolean apartFrom(List<int[]> stood, int x, int z)
    {
        for (var other : stood)
        {
            if (Math.abs(other[0] - x) < FOREMAN_SPACING && Math.abs(other[2] - z) < FOREMAN_SPACING)
                return false;
        }
        return true;
    }

    /**
     * The open cell a Foreman could stand in at this column, at about the height of the die it was drawn to, highest first, or -1.
     */
    private int foremanFloor(int x, int z, int die, int spread)
    {
        int half = DungeonMob.FOREMAN.halfWidth;
        int height = DungeonMob.FOREMAN.height;
        for (int y = die + 1 + spread; y >= die + 1 - spread; y--)
        {
            if (canStandForeman(x, y, z, half, height))
                return y;
        }
        return -1;
    }

    /** Any whole block to stand on but a press's die or a belt, which it must be lured onto. */
    private static boolean isForemanFloor(DungeonMaterial material)
    {
        return !material.isOpen() && material.isCube() && material != PRESS_DIE && material != CONVEYOR && material != DROP_PRESS;
    }

    private boolean canStandForeman(int x, int y, int z, int half, int height)
    {
        for (int dx = -half; dx <= half; dx++)
        {
            for (int dz = -half; dz <= half; dz++)
            {
                if (!grid.isInside(x + dx, y - 1, z + dz) || !isForemanFloor(grid.material(x + dx, y - 1, z + dz)))
                    return false;
                // A mob stands in the open air the plan keeps clear, as the others do, so only the air itself is asked for
                for (int up = 0; up < height; up++)
                {
                    if (!grid.isInside(x + dx, y + up, z + dz))
                        return false;
                    var air = grid.material(x + dx, y + up, z + dz);
                    if (!air.isOpen() && !(up == 0 && air == RUNNER))
                        return false;
                }
            }
        }
        double ex = x - entry[0], ey = y - entry[1], ez = z - entry[2];
        if (ex * ex + ey * ey + ez * ez <= FOREMAN_ENTRY_CLEARANCE * FOREMAN_ENTRY_CLEARANCE)
            return false;
        for (var press : presses)
        {
            if (Math.abs(press[0] - x) < FOREMAN_OFF_PRESS && Math.abs(press[2] - z) < FOREMAN_OFF_PRESS)
                return false;
        }
        for (var mob : mobs)
        {
            // Its body spans a block and a half, so a mob in the next cell would stand in it
            int reach = mob.mob().halfWidth + 1;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && mob.y() <= y + height && mob.y() + mob.mob().height >= y)
                return false;
        }
        return true;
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
