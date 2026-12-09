package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Grand Theatre's chandeliers, hung once its rooms and mobs are settled: each from a ceiling on a short chain, over open floor far enough below to
 * walk under and near enough to fall on whoever does, with room around its arms. More hang in harder theatres.
 * <p>
 * Its stage traps, lifts and limelights are part of the rooms that hold them. It draws from a random of its own, so the rest of a theatre's layout is
 * the same with or without its chandeliers.
 */
final class TheatreHazards
{
    /** Open cells under a hub, so a player walks under its arms without touching them. */
    public static final int MIN_DROP = 5;
    /** The farthest a hub hangs over the floor, matching how far down a chandelier watches. */
    public static final int MAX_DROP = 24;
    /** Cells of open air around a hub, on its level and the one below, where its arms and drops hang. */
    public static final int ARM_REACH = 1;
    public static final int SPACING = 6;
    public static final double ENTRY_CLEARANCE = 10;

    private static final long SALT = 0x7EA7_1E5L;
    private static final int[] CHANDELIERS_PER_SIZE = { 3, 8, 20 };
    private static final int ATTEMPTS = 40;
    private static final int CEILING_SEARCH = 3;
    private static final int MOST_CHAIN = 3;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> chandeliers = new ArrayList<>();

    TheatreHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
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
     * @return each chandelier's hub as x, y, z, with the rooms' own among them
     */
    List<int[]> hang()
    {
        collectHung();
        if (rooms.isEmpty())
            return chandeliers;
        int wanted = chandeliers.size() + CHANDELIERS_PER_SIZE[blueprint.size().ordinal()] * (2 + Math.max(1, blueprint.difficulty())) / 4;
        long totalArea = 0;
        for (var room : rooms)
            totalArea += area(room);

        for (int attempt = 0; attempt < wanted * ATTEMPTS && chandeliers.size() < wanted; attempt++)
        {
            var room = pickByArea(totalArea);
            int x = room.minX() + 1 + random.nextInt(Math.max(1, room.maxX() - room.minX() - 1));
            int z = room.minZ() + 1 + random.nextInt(Math.max(1, room.maxZ() - room.minZ() - 1));
            for (int y = room.maxY() + CEILING_SEARCH; y >= room.minY(); y--)
            {
                if (tryHang(x, y, z))
                    break;
            }
        }
        return chandeliers;
    }

    /** The chandeliers rooms hung themselves, so new ones keep their distance. */
    private void collectHung()
    {
        for (var room : rooms)
        {
            for (int y = room.minY(); y <= room.maxY(); y++)
            {
                for (int z = room.minZ(); z <= room.maxZ(); z++)
                {
                    for (int x = room.minX(); x <= room.maxX(); x++)
                    {
                        if (grid.isInside(x, y, z) && grid.material(x, y, z) == CHANDELIER)
                            chandeliers.add(new int[] { x, y, z });
                    }
                }
            }
        }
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

    /**
     * @param top the open cell right under a ceiling, from which the chain hangs
     */
    private boolean tryHang(int x, int top, int z)
    {
        if (!grid.isInside(x, top + 1, z) || !grid.isInside(x, top - 1, z))
            return false;
        var ceiling = grid.material(x, top + 1, z);
        if (!ceiling.isAnchor() || !ceiling.isCube() || !isFree(x, top, z))
            return false;

        int chain = random.nextInt(MOST_CHAIN + 1);
        int hub = top - chain;
        for (int y = top; y >= hub; y--)
        {
            if (!isFree(x, y, z))
                return false;
        }
        for (int dz = -ARM_REACH; dz <= ARM_REACH; dz++)
        {
            for (int dx = -ARM_REACH; dx <= ARM_REACH; dx++)
            {
                if (!grid.isInside(x + dx, hub - 1, z + dz) || !isFree(x + dx, hub, z + dz) || !isFree(x + dx, hub - 1, z + dz))
                    return false;
            }
        }

        int open = 0;
        while (open <= MAX_DROP && grid.isInside(x, hub - open - 2, z) && isFree(x, hub - open - 1, z))
            open++;
        var floor = grid.material(x, hub - open - 1, z);
        if (open < MIN_DROP || open > MAX_DROP || !floor.isCube() || floor.isOpen() || floor == STAIRS || floor == SLAB || floor == STAGE_TRAP)
            return false;
        int floorY = hub - open;
        if (!farFromEntry(x, floorY, z) || !clearOfChandeliers(x, z) || !clearOfMobs(x, hub - 1, hub, z))
            return false;

        for (int y = top; y > hub; y--)
            grid.set(x, y, z, CHAIN, Direction.UP);
        grid.set(x, hub, z, CHANDELIER);
        chandeliers.add(new int[] { x, hub, z });
        return true;
    }

    private boolean isFree(int x, int y, int z)
    {
        return grid.isInside(x, y, z) && grid.material(x, y, z).isOpen() && !safe.test(x, y, z);
    }

    private boolean clearOfChandeliers(int x, int z)
    {
        for (var other : chandeliers)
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
            int reach = mob.mob().halfWidth + ARM_REACH;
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

    // The Understudy ---------------------------------------------------------------------------------------------------

    private static final long UNDERSTUDY_SALT = 0x0DE757D1L;
    private static final int[] UNDERSTUDIES_PER_SIZE = { 1, 2, 3 };
    /** Rooms it waits in, the first it finds a spot in: the wardrobe it came from, then the dressing rooms, then the stages. */
    static final List<String> UNDERSTUDY_ROOMS = List.of("wardrobe", "dressing_rooms", "stage");
    public static final int UNDERSTUDY_HEADROOM = 3;
    public static final double UNDERSTUDY_FROM_ENTRY = 12;
    private static final int UNDERSTUDY_MOB_CLEARANCE = 2;
    private static final int UNDERSTUDY_ATTEMPTS = 40;
    private static final int UNDERSTUDY_FLOOR_REACH = 2;

    /**
     * Stands the theatre's Understudies once its mobs are placed, on a random of its own: one to a room, in the wardrobe, the dressing rooms or on a
     * stage first and any room after, on firm floor with room over it, away from the entry and the other mobs. Never none where any spot will do.
     */
    static void standUnderstudies(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        var random = RandomSource.create(blueprint.seed() ^ UNDERSTUDY_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, UNDERSTUDIES_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));
        var order = new ArrayList<>(rooms);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, random.nextInt(i + 1));
        // Rooms of its own first, in the order it favours them, then the rest
        order.sort(java.util.Comparator.comparingInt(room -> UNDERSTUDY_ROOMS.contains(room.kind.name()) ? UNDERSTUDY_ROOMS.indexOf(room.kind.name()) : UNDERSTUDY_ROOMS.size()));

        int stood = 0;
        for (var room : order)
        {
            if (stood >= wanted)
                return;
            int[] at = understudySite(grid, room, entry, mobs, random);
            if (at == null)
                continue;
            mobs.add(new DungeonMobTable.Placement(DungeonMob.UNDERSTUDY, at[0], at[1], at[2], Direction.UP, 0));
            stood++;
        }
    }

    private static int[] understudySite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, RandomSource random)
    {
        for (int attempt = 0; attempt < UNDERSTUDY_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - UNDERSTUDY_FLOOR_REACH; y <= room.maxY(); y++)
            {
                if (!standsUnderstudy(grid, x, y, z) || !clearOfUnderstudyMobs(mobs, x, y, z))
                    continue;
                double dx = x - entry[0];
                double dy = y - entry[1];
                double dz = z - entry[2];
                if (dx * dx + dy * dy + dz * dz < UNDERSTUDY_FROM_ENTRY * UNDERSTUDY_FROM_ENTRY)
                    continue;
                return new int[] { x, y, z };
            }
        }
        return null;
    }

    /** Firm floor under it that no trap or lift drops away, and open air for its whole height. */
    static boolean standsUnderstudy(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        if (floor.isOpen() || !floor.isCube() || floor == STAGE_TRAP || floor == STAGE_LIFT)
            return false;
        for (int up = 0; up < UNDERSTUDY_HEADROOM; up++)
        {
            if (!grid.isInside(x, y + up, z) || !grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    private static boolean clearOfUnderstudyMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1 + UNDERSTUDY_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, UNDERSTUDY_HEADROOM))
                return false;
        }
        return true;
    }
}
