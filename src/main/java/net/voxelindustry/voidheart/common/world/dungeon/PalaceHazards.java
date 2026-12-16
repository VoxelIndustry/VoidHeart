package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.CELL;

/**
 * The Palace's hazards, laid once its rooms, chests and mobs are settled. Some rooms are trapped: a portcullis housing takes the place of each doorway's
 * lintel, and seamed tiles in their floors, or a trapped coffer standing on one, drop every gate of the room at once. Sentinel Statues stand against walls
 * and columns, facing into their rooms. A Seneschal stands in a trapped room for each of the size's count, to walk the trapped rooms and seal them.
 * <p>
 * It draws from a random of its own, so the rest of a Palace's layout is the same with or without them.
 */
public final class PalaceHazards
{
    /** How far, in blocks across, a trap tile keeps from every cell of a doorway, so whoever springs it is well inside when the gates fall. */
    public static final int TILE_DOOR_CLEARANCE = 3;
    public static final int TILE_SPACING = 3;
    public static final double ENTRY_CLEARANCE = 10;
    /** One chest in this many in a trapped room's reach becomes a trapped coffer. */
    public static final int COFFER_ONE_IN = 3;
    public static final int SENTINEL_SPACING = 6;
    /** How far a sentinel keeps from other mobs, so it stands alone against its wall. */
    public static final int SENTINEL_MOB_CLEARANCE = 3;
    /** Cells of a doorway's opening the bars drop through, from just over the floor to under the lintel. */
    public static final int OPENING_HEIGHT = CELL - 1;

    private static final long SALT = 0x9A1A_CE5L;
    private static final long SENESCHAL_SALT = 0x5E_4E5C_A1L;
    private static final int[] SENESCHALS_PER_SIZE = { 1, 2, 3 };
    private static final int SENESCHAL_ATTEMPTS = 60;
    /** How far a Seneschal keeps from its room's doorways, so it starts inside and not in a gate's way. */
    public static final int SENESCHAL_DOOR_CLEARANCE = 3;
    private static final int[] TRAPPED_ROOMS_PER_SIZE = { 1, 3, 6 };
    private static final int[] SENTINELS_PER_SIZE = { 2, 4, 9 };
    private static final int MOST_TILES_PER_ROOM = 3;
    private static final int TILE_ATTEMPTS = 60;
    private static final int SENTINEL_ATTEMPTS = 80;
    /** A floor this far under or over a room's base is still its floor, where the void sagged or lifted it. */
    private static final int FLOOR_REACH = 2;

    /** A tile that springs the gates over its room's doorways, each a housing's grid coordinates. */
    public record Trap(int x, int y, int z, List<int[]> housings)
    {
    }

    /**
     * A trapped room, its walls' bounds, the housings over its doorways and the trap tiles under its coffers, all in grid coordinates.
     */
    public record GatedRoom(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, List<int[]> housings, List<int[]> coffers)
    {
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final DepthsReef.CellTest walkwayFloor;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final List<int[]> chests;
    private final RandomSource random;
    private final List<Trap> traps = new ArrayList<>();
    private final List<int[]> sentinels = new ArrayList<>();
    private final Map<DungeonRoom, List<int[]>> trapped = new LinkedHashMap<>();
    private final List<GatedRoom> gatedRooms = new ArrayList<>();

    PalaceHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, DepthsReef.CellTest walkwayFloor,
                  int[] entry, List<DungeonMobTable.Placement> mobs, List<int[]> chests)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.walkwayFloor = walkwayFloor;
        this.entry = entry;
        this.mobs = mobs;
        this.chests = chests;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    /**
     * @return the trap tiles laid, each knowing the housings it drops
     */
    List<Trap> lay()
    {
        if (rooms.isEmpty())
            return traps;
        setTraps();
        raiseSentinels();
        gateRooms();
        standSeneschals();
        return traps;
    }

    List<GatedRoom> gatedRooms()
    {
        return gatedRooms;
    }

    List<int[]> sentinels()
    {
        return sentinels;
    }

    /** The housings of each trapped room. */
    Map<DungeonRoom, List<int[]>> trappedRooms()
    {
        return trapped;
    }

    private int difficulty()
    {
        return Math.max(1, blueprint.difficulty());
    }

    // Traps -------------------------------------------------------------------------------------------------------------

    private void setTraps()
    {
        var gated = new LinkedHashMap<DungeonRoom, List<int[]>>();
        for (var room : rooms)
        {
            var housings = housings(room);
            if (housings != null)
                gated.put(room, housings);
        }
        if (gated.isEmpty())
            return;

        // Coffers first, so a trapped room is as likely to hold its trap in a chest as in its floor
        var coffers = new HashMap<DungeonRoom, List<int[]>>();
        for (var chest : chests)
        {
            if (random.nextInt(COFFER_ONE_IN) != 0)
                continue;
            var room = roomHolding(gated, chest);
            if (room == null || !canHideUnder(chest[0], chest[1] - 1, chest[2]))
                continue;
            coffers.computeIfAbsent(room, key -> new ArrayList<>()).add(chest);
        }

        var order = new ArrayList<>(gated.keySet());
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, random.nextInt(i + 1));
        int wanted = Math.max(1, TRAPPED_ROOMS_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4);
        int floorRooms = 0;
        for (var room : order)
        {
            var housings = gated.get(room);
            int before = traps.size();
            if (floorRooms < wanted && layTiles(room, housings) > 0)
                floorRooms++;
            for (var chest : coffers.getOrDefault(room, List.of()))
                hideUnder(chest, housings);
            if (traps.size() == before)
                continue;
            for (var housing : housings)
                grid.set(housing[0], housing[1], housing[2], PORTCULLIS_HOUSING, Direction.values()[housing[3]]);
            trapped.put(room, housings);
        }
    }

    /**
     * Where each of a room's doorways would take a housing, over the middle of the opening and either side of it, or null when any doorway can't: a room
     * that drops its gates must close every way out.
     *
     * @return the housings' grid coordinates, the fourth being the way through the doorway as a direction's ordinal
     */
    private List<int[]> housings(DungeonRoom room)
    {
        if (room.doors.isEmpty())
            return null;
        var housings = new ArrayList<int[]>();
        for (var door : room.doors)
        {
            var across = door.into().getClockWise();
            for (int lateral = -1; lateral <= 1; lateral++)
            {
                int x = door.x() + across.getStepX() * lateral;
                int z = door.z() + across.getStepZ() * lateral;
                if (!isGateway(x, door.y(), z))
                    return null;
                housings.add(new int[] { x, door.y() + CELL, z, door.into().ordinal() });
            }
        }
        return housings;
    }

    /**
     * Whether a gate can hang here: a lintel at a doorway's top and clear air, or only a runner, down to a solid floor, so the bars meet it with no gap to
     * crawl under.
     */
    static boolean isGateway(DungeonGrid grid, int x, int floorY, int z)
    {
        if (!grid.isInside(x, floorY, z) || !grid.isInside(x, floorY + CELL, z) || grid.material(x, floorY + CELL, z) != METAL_CUT)
            return false;
        for (int up = 1; up <= OPENING_HEIGHT; up++)
        {
            var material = grid.material(x, floorY + up, z);
            // A runner laid through the doorway is crushed under the bars as they land
            if (!material.isOpen() && !(up == 1 && material == RUNNER))
                return false;
        }
        var floor = grid.material(x, floorY, z);
        return floor.isCube() && !floor.isOpen();
    }

    private boolean isGateway(int x, int floorY, int z)
    {
        return isGateway(grid, x, floorY, z);
    }

    private static DungeonRoom roomHolding(Map<DungeonRoom, List<int[]>> rooms, int[] cell)
    {
        for (var room : rooms.keySet())
        {
            if (cell[0] > room.minX() && cell[0] < room.maxX() && cell[2] > room.minZ() && cell[2] < room.maxZ()
                    && cell[1] >= room.minY() - FLOOR_REACH && cell[1] <= room.maxY())
                return room;
        }
        return null;
    }

    /**
     * @return how many it laid
     */
    private int layTiles(DungeonRoom room, List<int[]> housings)
    {
        int wanted = 1 + random.nextInt(MOST_TILES_PER_ROOM);
        var onWalkways = new ArrayList<int[]>();
        var elsewhere = new ArrayList<int[]>();
        for (int y = room.minY() - FLOOR_REACH; y <= room.minY() + FLOOR_REACH; y++)
        {
            for (int z = room.minZ() + 1; z < room.maxZ(); z++)
            {
                for (int x = room.minX() + 1; x < room.maxX(); x++)
                {
                    if (isTileSpot(x, y, z, housings))
                        (walkwayFloor.test(x, y, z) ? onWalkways : elsewhere).add(new int[] { x, y, z });
                }
            }
        }
        // Where players walk first: a tile off the walkways would rarely be stepped on
        var candidates = onWalkways.isEmpty() ? elsewhere : onWalkways;
        int laid = 0;
        for (int attempt = 0; attempt < TILE_ATTEMPTS && laid < wanted && !candidates.isEmpty(); attempt++)
        {
            var spot = candidates.get(random.nextInt(candidates.size()));
            if (!clearOfTiles(spot[0], spot[1], spot[2]))
                continue;
            grid.set(spot[0], spot[1], spot[2], TRAP_TILE);
            traps.add(new Trap(spot[0], spot[1], spot[2], housings));
            laid++;
        }
        return laid;
    }

    /**
     * A floor block of the palace's own, with room to walk over it, well inside the room and away from where players arrive.
     */
    private boolean isTileSpot(int x, int y, int z, List<int[]> housings)
    {
        if (!grid.isInside(x, y + 2, z) || grid.material(x, y, z) != FLOOR)
            return false;
        if (safe.test(x, y, z) && !walkwayFloor.test(x, y, z))
            return false;
        if (grid.material(x, y + 1, z) != AIR || !grid.material(x, y + 2, z).isOpen())
            return false;
        if (!farFromEntry(x, y, z))
            return false;
        for (var housing : housings)
        {
            if (Math.max(Math.abs(housing[0] - x), Math.abs(housing[2] - z)) < TILE_DOOR_CLEARANCE)
                return false;
        }
        return true;
    }

    private boolean clearOfTiles(int x, int y, int z)
    {
        for (var trap : traps)
        {
            if (Math.abs(trap.x() - x) < TILE_SPACING && Math.abs(trap.z() - z) < TILE_SPACING && Math.abs(trap.y() - y) < TILE_SPACING)
                return false;
        }
        return true;
    }

    private boolean canHideUnder(int x, int y, int z)
    {
        var below = grid.material(x, y, z);
        return below == FLOOR || below == FLOOR_TRIM;
    }

    private void hideUnder(int[] chest, List<int[]> housings)
    {
        var facing = DungeonCell.facing(grid.cell(chest[0], chest[1], chest[2]));
        grid.set(chest[0], chest[1], chest[2], TRAPPED_CHEST, facing);
        grid.set(chest[0], chest[1] - 1, chest[2], TRAP_TILE);
        traps.add(new Trap(chest[0], chest[1] - 1, chest[2], housings));
    }

    private boolean farFromEntry(int x, int y, int z)
    {
        double dx = x - entry[0];
        double dy = y - entry[1];
        double dz = z - entry[2];
        return dx * dx + dy * dy + dz * dz > ENTRY_CLEARANCE * ENTRY_CLEARANCE;
    }

    private void gateRooms()
    {
        for (var entry : trapped.entrySet())
        {
            var room = entry.getKey();
            var coffers = new ArrayList<int[]>();
            for (var trap : traps)
            {
                if (trap.housings() == entry.getValue() && grid.isInside(trap.x(), trap.y() + 1, trap.z())
                        && grid.material(trap.x(), trap.y() + 1, trap.z()) == TRAPPED_CHEST)
                    coffers.add(new int[] { trap.x(), trap.y(), trap.z() });
            }
            gatedRooms.add(new GatedRoom(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ(), entry.getValue(), coffers));
        }
    }

    // Seneschals --------------------------------------------------------------------------------------------------------

    /**
     * Stands a Seneschal in each of as many trapped rooms as the size counts, on open floor well inside it, on top of the other mobs. It draws from a random
     * of its own, so the rest of the palace is the same with or without them.
     */
    private void standSeneschals()
    {
        if (trapped.isEmpty())
            return;
        var seneschalRandom = RandomSource.create(blueprint.seed() ^ SENESCHAL_SALT);
        var order = new ArrayList<>(trapped.entrySet());
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, seneschalRandom.nextInt(i + 1));
        int wanted = Math.max(1, SENESCHALS_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4);
        int stood = 0;
        for (var entry : order)
        {
            if (stood >= wanted)
                break;
            var room = entry.getKey();
            for (int attempt = 0; attempt < SENESCHAL_ATTEMPTS; attempt++)
            {
                int x = room.minX() + 1 + seneschalRandom.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
                int z = room.minZ() + 1 + seneschalRandom.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
                int y = seneschalFloor(x, z, room);
                if (y == Integer.MIN_VALUE || !clearOfDoors(x, z, entry.getValue()))
                    continue;
                mobs.add(new DungeonMobTable.Placement(DungeonMob.SENESCHAL, x, y, z, Direction.UP, 0));
                stood++;
                break;
            }
        }
    }

    /**
     * @return where a Seneschal could stand at this column of the room, or {@link Integer#MIN_VALUE}
     */
    private int seneschalFloor(int x, int z, DungeonRoom room)
    {
        for (int y = room.minY() - FLOOR_REACH + 1; y <= room.minY() + FLOOR_REACH + 1; y++)
        {
            if (isStandable(x, y, z) && grid.isInside(x, y + 2, z) && grid.material(x, y + 2, z).isOpen() && !safe.test(x, y + 2, z)
                    && farFromEntry(x, y, z) && Math.abs(x - entry[0]) + Math.abs(z - entry[2]) > CELL && clearOfMobs(x, y, z))
                return y;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean clearOfDoors(int x, int z, List<int[]> housings)
    {
        for (var housing : housings)
        {
            if (Math.max(Math.abs(housing[0] - x), Math.abs(housing[2] - z)) < SENESCHAL_DOOR_CLEARANCE)
                return false;
        }
        return true;
    }

    // Sentinels ---------------------------------------------------------------------------------------------------------

    /**
     * Stands Sentinel Statues with their backs to a wall or a column, off the walkways, facing away from it into the room. They come on top of the other mobs.
     */
    private void raiseSentinels()
    {
        int wanted = Math.max(1, SENTINELS_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4);
        long totalArea = 0;
        for (var room : rooms)
            totalArea += area(room);

        for (int attempt = 0; attempt < wanted * SENTINEL_ATTEMPTS && sentinels.size() < wanted; attempt++)
        {
            var room = pickByArea(totalArea);
            int x = room.minX() + 1 + random.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
            int z = room.minZ() + 1 + random.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
            for (int y = room.minY() - FLOOR_REACH + 1; y <= room.minY() + FLOOR_REACH + 1; y++)
            {
                var back = sentinelBack(x, y, z);
                if (back == null)
                    continue;
                var facing = back.getOpposite();
                mobs.add(new DungeonMobTable.Placement(DungeonMob.SENTINEL_STATUE, x, y, z, facing, 0));
                sentinels.add(new int[] { x, y, z, facing.ordinal() });
                break;
            }
        }
    }

    /**
     * @return the side of a wall or column a sentinel standing here would have at its back, or null when it can't stand here
     */
    private Direction sentinelBack(int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 2, z))
            return null;
        if (!isStandable(x, y, z) || !farFromEntry(x, y, z) || !clearOfMobs(x, y, z) || !clearOfSentinels(x, y, z))
            return null;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            int bx = x + side.getStepX();
            int bz = z + side.getStepZ();
            int fx = x - side.getStepX();
            int fz = z - side.getStepZ();
            // Something to stand against, and a step of open floor before it to come out on
            if (isBacking(bx, y, bz) && isBacking(bx, y + 1, bz) && isStandable(fx, y, fz))
                return side;
        }
        return null;
    }

    private boolean isStandable(int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        if (!floor.isCube() || floor.isOpen() || floor == TEMPLATE || floor == TRAP_TILE)
            return false;
        return grid.material(x, y, z).isOpen() && grid.material(x, y + 1, z).isOpen() && !safe.test(x, y, z) && !safe.test(x, y + 1, z);
    }

    private boolean isBacking(int x, int y, int z)
    {
        var material = grid.material(x, y, z);
        return material == COLUMN || material == WALL || material == WALL_TRIM || material == PANEL;
    }

    private boolean clearOfMobs(int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + SENTINEL_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= mob.mob().height + 1)
                return false;
        }
        return true;
    }

    private boolean clearOfSentinels(int x, int y, int z)
    {
        for (var other : sentinels)
        {
            if (Math.abs(other[0] - x) + Math.abs(other[1] - y) + Math.abs(other[2] - z) < SENTINEL_SPACING)
                return false;
        }
        return true;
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
}
