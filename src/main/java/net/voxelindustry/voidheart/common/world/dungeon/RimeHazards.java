package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Rime Bastion's hazards, laid once its rooms, frost and mobs are settled: icicles hanging over open floor, draft breaches opened in its arrow slits,
 * and some of its garrison frozen into the walls beside where they stood.
 * <p>
 * It draws from a random of its own, so the rest of a Rime Bastion's layout is the same with or without them.
 */
final class RimeHazards
{
    /** Open cells needed under an icicle's tip, so a player fits beneath it and sees the trickle land. */
    public static final int ICICLE_CLEARANCE = 3;
    /** The most open cells under a tip, matching how far down the icicle watches. */
    public static final int ICICLE_MAX_DROP = 10;
    public static final int MAX_ICICLE = 3;
    /** How far to each side of an icicle's tip something stands to set it loose, in blocks, as its tile measures it. */
    static final double ICICLE_REACH = 1.0;
    public static final double ENTRY_CLEARANCE = 10;
    /** Cells of the stream a breach needs clear before it is worth opening. */
    public static final int BREACH_MIN_REACH = 3;
    /** How far a breach's stream may run above the floor, so it blows through where players stand. */
    public static final int BREACH_MAX_HEIGHT = 3;
    public static final int BREACH_SPACING = 6;
    /** One frozen effigy for this many eligible mobs. */
    public static final int EFFIGY_ONE_IN = 3;

    private static final long SALT = 0x41C1_CE5L;
    private static final long AUROCHS_SALT = 0xA0_2C45L;
    /** Aurochs a Bastion keeps by size, scaled by difficulty, each in a hall of its own wide and deep enough to charge across. */
    private static final int[] AUROCHS_PER_SIZE = { 1, 2, 3 };
    public static final int AUROCHS_HALL = 9;
    /** Cells from its middle to the nearest mob's own edge. */
    public static final int AUROCHS_MOB_CLEARANCE = 2;
    private static final int AUROCHS_ATTEMPTS = 60;
    /** A floor this far under or over a room's base is still its floor, where the void sagged or lifted it. */
    private static final int AUROCHS_FLOOR_REACH = 2;
    private static final int[] ICICLES_PER_SIZE = { 6, 16, 40 };
    private static final int[] BREACHES_PER_SIZE = { 2, 5, 12 };
    private static final int ICICLE_ATTEMPTS = 40;
    private static final int ICICLE_SPACING = 2;
    private static final int CEILING_SEARCH = 3;

    public record Effigy(int x, int y, int z, DungeonMob mob)
    {
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> icicles = new ArrayList<>();
    private final List<int[]> breaches = new ArrayList<>();
    private final List<Effigy> effigies = new ArrayList<>();

    RimeHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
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
     * @return the effigies laid, each holding the mob that stood beside it, which leaves the mob list
     */
    List<Effigy> lay()
    {
        if (rooms.isEmpty())
            return effigies;
        hangIcicles();
        openBreaches();
        freezeGarrison();
        standAurochs();
        return effigies;
    }

    List<int[]> icicles()
    {
        return icicles;
    }

    List<int[]> breaches()
    {
        return breaches;
    }

    private int difficulty()
    {
        return Math.max(1, blueprint.difficulty());
    }

    // Icicles ----------------------------------------------------------------------------------------------------------

    private void hangIcicles()
    {
        int wanted = ICICLES_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4;
        long totalArea = 0;
        for (var room : rooms)
            totalArea += area(room);

        for (int attempt = 0; attempt < wanted * ICICLE_ATTEMPTS && icicles.size() < wanted; attempt++)
        {
            var room = pickByArea(totalArea);
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.maxY() + CEILING_SEARCH; y >= room.minY(); y--)
            {
                if (tryIcicle(x, y, z))
                    break;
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
     * @param top the open cell right under a ceiling, where the icicle's base would hang
     */
    private boolean tryIcicle(int x, int top, int z)
    {
        if (!grid.isInside(x, top + 1, z) || !grid.isInside(x, top - 1, z))
            return false;
        var ceiling = grid.material(x, top + 1, z);
        if (!ceiling.isAnchor() || !ceiling.isCube() || !isFree(x, top, z))
            return false;

        int open = 0;
        while (open <= ICICLE_MAX_DROP + MAX_ICICLE && grid.isInside(x, top - open - 1, z) && isFree(x, top - open, z))
            open++;
        var floor = grid.material(x, top - open, z);
        if (!floor.isCube() || floor.isOpen() || floor == STAIRS || floor == SLAB)
            return false;

        int length = Math.min(MAX_ICICLE, 1 + random.nextInt(MAX_ICICLE));
        length = Math.min(length, open - ICICLE_CLEARANCE);
        if (length < 1 || open - length > ICICLE_MAX_DROP)
            return false;
        int tip = top - length + 1;
        int floorY = top - open + 1;
        if (!farFromEntry(x, floorY, z) || !clearOfIcicles(x, z) || !clearOfMobs(x, tip, top, z))
            return false;

        for (int i = 0; i < length; i++)
            grid.set(x, top - i, z, i == length - 1 ? ICICLE_TIP : i == 0 ? ICICLE_BASE : ICICLE_MIDDLE);
        icicles.add(new int[] { x, tip, z, length });
        return true;
    }

    private boolean isFree(int x, int y, int z)
    {
        return grid.material(x, y, z).isOpen() && !safe.test(x, y, z);
    }

    private boolean clearOfIcicles(int x, int z)
    {
        for (var other : icicles)
        {
            if (Math.abs(other[0] - x) < ICICLE_SPACING && Math.abs(other[2] - z) < ICICLE_SPACING)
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

    // Breaches ---------------------------------------------------------------------------------------------------------

    /**
     * Opens some of the lowest cells of the arrow slits into breaches, blowing into the side with the longest clear run.
     */
    private void openBreaches()
    {
        var candidates = new ArrayList<int[]>();
        for (var room : rooms)
        {
            for (int y = room.minY() - 1; y <= room.maxY() + 1; y++)
            {
                for (int z = room.minZ() - 1; z <= room.maxZ() + 1; z++)
                {
                    for (int x = room.minX() - 1; x <= room.maxX() + 1; x++)
                    {
                        if (!grid.isInside(x, y - 1, z) || grid.material(x, y, z) != WINDOW || grid.material(x, y - 1, z) == WINDOW || safe.test(x, y, z))
                            continue;
                        var facing = streamFacing(x, y, z);
                        if (facing != null)
                            candidates.add(new int[] { x, y, z, facing.ordinal() });
                    }
                }
            }
        }
        for (int i = candidates.size() - 1; i > 0; i--)
            java.util.Collections.swap(candidates, i, random.nextInt(i + 1));

        int wanted = BREACHES_PER_SIZE[blueprint.size().ordinal()] * (2 + difficulty()) / 4;
        for (var candidate : candidates)
        {
            if (breaches.size() >= wanted)
                break;
            if (!farFromEntry(candidate[0], candidate[1], candidate[2]) || !clearOfBreaches(candidate[0], candidate[1], candidate[2]))
                continue;
            grid.set(candidate[0], candidate[1], candidate[2], BREACH, Direction.values()[candidate[3]]);
            breaches.add(candidate);
        }
    }

    /**
     * Which way a breach here would blow: the horizontal side whose stream runs longest, at least {@link #BREACH_MIN_REACH}, low enough over a floor
     * to reach whoever stands in it.
     */
    private Direction streamFacing(int x, int y, int z)
    {
        Direction best = null;
        int bestReach = BREACH_MIN_REACH - 1;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            int sx = x + side.getStepX();
            int sz = z + side.getStepZ();
            if (!hasFloorUnder(sx, y, sz))
                continue;
            int reach = 0;
            while (reach < 8 && grid.isInside(x + side.getStepX() * (reach + 1), y, z + side.getStepZ() * (reach + 1))
                    && blowsThrough(grid.material(x + side.getStepX() * (reach + 1), y, z + side.getStepZ() * (reach + 1))))
                reach++;
            if (reach > bestReach)
            {
                bestReach = reach;
                best = side;
            }
        }
        return best;
    }

    /**
     * Whether a breach's gust carries on through a cell: open air, or only something lying flat on the floor, which the stream passes over in game.
     * A plant cell is rime crust in this theme; candles, lanterns and the theme's black ice stop it.
     */
    static boolean blowsThrough(DungeonMaterial material)
    {
        return material.isOpen() || material == RIME_CRUST || material == PLANT || material == RUNNER;
    }

    private boolean hasFloorUnder(int x, int y, int z)
    {
        for (int down = 1; down <= BREACH_MAX_HEIGHT; down++)
        {
            if (!grid.isInside(x, y - down, z))
                return false;
            var below = grid.material(x, y - down, z);
            if (!below.isPassable())
                return below.isCube();
        }
        return false;
    }

    private boolean clearOfBreaches(int x, int y, int z)
    {
        for (var other : breaches)
        {
            if (Math.abs(other[0] - x) + Math.abs(other[1] - y) + Math.abs(other[2] - z) < BREACH_SPACING)
                return false;
        }
        return true;
    }

    // The Aurochs ------------------------------------------------------------------------------------------------------

    /**
     * Stands the Bastion's war oxen in its widest halls, one a hall, on a square of floor three wide with room overhead, off the entry's way and clear of
     * the other mobs. It draws from a random of its own, after the garrison is frozen, so the rest of the Bastion is the same with or without them.
     */
    private void standAurochs()
    {
        var aurochsRandom = RandomSource.create(blueprint.seed() ^ AUROCHS_SALT);
        var halls = new ArrayList<DungeonRoom>();
        for (var room : rooms)
        {
            if (room.maxX() - room.minX() + 1 >= AUROCHS_HALL && room.maxZ() - room.minZ() + 1 >= AUROCHS_HALL)
                halls.add(room);
        }
        halls.sort(java.util.Comparator.comparingLong(RimeHazards::area).reversed());
        // As many as its size keeps at the hardest, fewer below, never none
        int wanted = Math.max(1, AUROCHS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty()) / (1 + DungeonAddress.MAX_DIFFICULTY));
        int stood = 0;
        for (var room : halls)
        {
            if (stood >= wanted)
                break;
            for (int attempt = 0; attempt < AUROCHS_ATTEMPTS; attempt++)
            {
                int x = room.minX() + 2 + aurochsRandom.nextInt(Math.max(1, room.maxX() - room.minX() - 3));
                int z = room.minZ() + 2 + aurochsRandom.nextInt(Math.max(1, room.maxZ() - room.minZ() - 3));
                int y = aurochsFloor(x, z, room);
                if (y == Integer.MIN_VALUE)
                    continue;
                mobs.add(new DungeonMobTable.Placement(DungeonMob.AUROCHS, x, y, z, Direction.UP, 0));
                stood++;
                break;
            }
        }
    }

    /**
     * @return where an Aurochs could stand at this column of the room, or {@link Integer#MIN_VALUE}
     */
    private int aurochsFloor(int x, int z, DungeonRoom room)
    {
        for (int y = room.minY() - AUROCHS_FLOOR_REACH; y <= room.minY() + AUROCHS_FLOOR_REACH + 1; y++)
        {
            if (fitsAurochs(x, y, z) && farFromEntry(x, y, z) && clearOfOthers(x, y, z) && clearOfIciclesOver(x, y, z))
                return y;
        }
        return Integer.MIN_VALUE;
    }

    private boolean fitsAurochs(int x, int y, int z)
    {
        // It is set down where it stands, as every mob is: in the open, or on the crust
        var feet = grid.material(x, y, z);
        if (!feet.isOpen() && feet != RIME_CRUST)
            return false;
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                if (!grid.isInside(x + dx, y - 1, z + dz) || !grid.isInside(x + dx, y + 2, z + dz) || !isSolid(x + dx, y - 1, z + dz))
                    return false;
                // Paths kept clear may be stood on, as any mob may, and the crust and growth on the floor walked through
                for (int up = 0; up <= 2; up++)
                {
                    if (!grid.material(x + dx, y + up, z + dz).isPassable())
                        return false;
                }
            }
        }
        return true;
    }

    private boolean clearOfOthers(int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + AUROCHS_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= mob.mob().height + 1)
                return false;
        }
        for (var effigy : effigies)
        {
            if (Math.abs(effigy.x() - x) <= AUROCHS_MOB_CLEARANCE && Math.abs(effigy.z() - z) <= AUROCHS_MOB_CLEARANCE && Math.abs(effigy.y() - y) <= 2)
                return false;
        }
        return true;
    }

    /** An icicle over where it stands would fall on it the moment it is set down. */
    private boolean clearOfIciclesOver(int x, int y, int z)
    {
        for (var icicle : icicles)
        {
            if (Math.abs(icicle[0] - x) <= 1 + (int) ICICLE_REACH && Math.abs(icicle[2] - z) <= 1 + (int) ICICLE_REACH && icicle[1] > y)
                return false;
        }
        return true;
    }

    // Frozen garrison --------------------------------------------------------------------------------------------------

    /**
     * Freezes about one in {@link #EFFIGY_ONE_IN} of the mobs that could stand in a two-block niche into the wall beside where it was placed. The mob leaves
     * the list, so the dungeon still holds as many as it was given.
     */
    private void freezeGarrison()
    {
        for (int i = 0; i < mobs.size(); i++)
        {
            var placement = mobs.get(i);
            if (!canBeFrozen(placement.mob()) || random.nextInt(EFFIGY_ONE_IN) != 0 || !farFromEntry(placement.x(), placement.y(), placement.z()))
                continue;
            // It steps out where it stood, as tall as the effigy whatever its own height
            if (!grid.material(placement.x(), placement.y(), placement.z()).isPassable()
                    || !grid.material(placement.x(), placement.y() + 1, placement.z()).isPassable())
                continue;
            var wall = niche(placement.x(), placement.y(), placement.z());
            if (wall == null)
                continue;

            int x = placement.x() + wall.getStepX();
            int z = placement.z() + wall.getStepZ();
            grid.set(x, placement.y(), z, EFFIGY, wall.getOpposite());
            grid.set(x, placement.y() + 1, z, EFFIGY, wall.getOpposite(), true);
            effigies.add(new Effigy(x, placement.y(), z, placement.mob()));
            mobs.remove(i--);
        }
    }

    static boolean canBeFrozen(DungeonMob mob)
    {
        return mob.halfWidth == 0 && mob.height <= 2 && !mob.clings && !mob.flies;
    }

    private Direction niche(int x, int y, int z)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            int wx = x + side.getStepX();
            int wz = z + side.getStepZ();
            if (isPlainWall(wx, y, wz) && isPlainWall(wx, y + 1, wz) && isSolid(wx, y - 1, wz)
                    && isSolid(wx + side.getStepX(), y, wz + side.getStepZ()) && isSolid(wx + side.getStepX(), y + 1, wz + side.getStepZ()))
                return side;
        }
        return null;
    }

    private boolean isPlainWall(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z) || safe.test(x, y, z))
            return false;
        var material = grid.material(x, y, z);
        return material == WALL || material == WALL_TRIM || material == PANEL || material == ROCK;
    }

    private boolean isSolid(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z))
            return false;
        var material = grid.material(x, y, z);
        return material.isCube() && !material.isOpen() && material != TEMPLATE;
    }
}
