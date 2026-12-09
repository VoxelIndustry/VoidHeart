package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.mycosis.PuffballCycle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Mycosis Hell's hazards, laid once its rooms and mobs are settled, only in its villages, huts and farms, never its lava pit. Patches of ember mycelium
 * take over some of the floor of streets, yards and farm rows, open to the air so no house wall stands on them; spore puffballs stand on the floor, out of
 * the walkways, a little way off any flame, so a cloud only flashes once it spreads to one or something burning comes into it. Nothing burns as a fire
 * block, so the village's wood stands.
 * <p>
 * Nothing lands on a stair, near where players arrive or where a mob stands. More of each come in harder dungeons, never stronger ones. It draws from a
 * random of its own, so the rest of a dungeon's layout is the same with or without them.
 */
public final class MycosisHazards
{
    public static final Set<String> ROOMS = Set.of("village", "hut", "farm");
    public static final double ENTRY_CLEARANCE = 10;
    public static final int PUFFBALL_SPACING = 4;
    /**
     * How far round a puffball flames are looked for. Only those its cloud touches the moment it bursts keep it away, so a campfire or magma gill a little
     * further off is reached as the cloud spreads, and flashes late.
     */
    public static final int FLAME_CLEARANCE = 2;
    /** A patch of ember mycelium only lies this large or larger, and grows to at most {@link #MOST_PATCH}. */
    public static final int LEAST_PATCH = 6;
    public static final int MOST_PATCH = 14;
    /** Cells of two patches keep at least this far apart, so each burns on its own. */
    public static final int PATCH_SPACING = 3;

    private static final long SALT = 0x5B0_2E5L;
    private static final int[] PUFFBALLS_PER_SIZE = { 3, 6, 12 };
    private static final int[] PATCHES_PER_SIZE = { 1, 3, 6 };
    private static final int FLOOR_REACH = 2;

    /**
     * What was laid: each puffball and each cell of ember mycelium as x, y and z, and how many patches the cells make.
     */
    public record Laid(List<int[]> puffballs, List<int[]> embers, int patches)
    {
        public static final Laid NONE = new Laid(List.of(), List.of(), 0);
    }

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final DepthsReef.CellTest safe;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> puffballs = new ArrayList<>();
    private final List<int[]> embers = new ArrayList<>();

    MycosisHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, DepthsReef.CellTest safe, int[] entry,
                   List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms.stream().filter(room -> ROOMS.contains(room.kind.name())).toList();
        this.safe = safe;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    Laid lay()
    {
        if (rooms.isEmpty())
            return Laid.NONE;
        int patches = layEmbers();
        growPuffballs();
        return new Laid(List.copyOf(puffballs), List.copyOf(embers), patches);
    }

    private int wanted(int[] perSize)
    {
        return Math.max(1, perSize[blueprint.size().ordinal()] * (2 + Math.max(1, blueprint.difficulty())) / 4);
    }

    private <T> void shuffle(List<T> list)
    {
        for (int i = list.size() - 1; i > 0; i--)
            Collections.swap(list, i, random.nextInt(i + 1));
    }

    private List<int[]> floorCells(java.util.function.Predicate<int[]> test)
    {
        var cells = new ArrayList<int[]>();
        for (var room : rooms)
        {
            for (int y = room.minY() - FLOOR_REACH; y <= room.maxY(); y++)
            {
                for (int z = room.minZ() + 1; z < room.maxZ(); z++)
                {
                    for (int x = room.minX() + 1; x < room.maxX(); x++)
                    {
                        var cell = new int[] { x, y, z };
                        if (grid.isInside(x, y, z) && test.test(cell))
                            cells.add(cell);
                    }
                }
            }
        }
        return cells;
    }

    // Ember carpets -----------------------------------------------------------------------------------------------------

    private int layEmbers()
    {
        var open = new HashSet<Long>();
        for (var cell : floorCells(cell -> isEmberSpot(cell[0], cell[1], cell[2])))
            open.add(pack(cell[0], cell[1], cell[2]));
        var seeds = new ArrayList<>(open);
        Collections.sort(seeds);
        shuffle(seeds);

        int wanted = wanted(PATCHES_PER_SIZE);
        int laid = 0;
        var taken = new ArrayList<int[]>();
        for (long seed : seeds)
        {
            if (laid >= wanted)
                break;
            if (!open.contains(seed))
                continue;
            var patch = grow(seed, open, LEAST_PATCH + random.nextInt(MOST_PATCH - LEAST_PATCH + 1));
            if (patch.size() < LEAST_PATCH || near(patch, taken, PATCH_SPACING))
                continue;
            for (var cell : patch)
            {
                grid.set(cell[0], cell[1], cell[2], EMBER_CARPET);
                open.remove(pack(cell[0], cell[1], cell[2]));
                embers.add(cell);
            }
            taken.addAll(patch);
            laid++;
        }
        return laid;
    }

    /** Grows a patch outward from a seed through open cells, the way the fire will creep through it, in a random order so it comes out ragged. */
    private List<int[]> grow(long seed, Set<Long> open, int size)
    {
        var patch = new ArrayList<int[]>();
        var seen = new HashSet<Long>();
        var frontier = new ArrayList<Long>();
        frontier.add(seed);
        seen.add(seed);
        while (!frontier.isEmpty() && patch.size() < size)
        {
            long cell = frontier.remove(random.nextInt(frontier.size()));
            int x = unpackX(cell), y = unpackY(cell), z = unpackZ(cell);
            patch.add(new int[] { x, y, z });
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    long next = pack(x + step[0], y + dy, z + step[1]);
                    if (open.contains(next) && seen.add(next))
                        frontier.add(next);
                }
            }
        }
        return patch;
    }

    /**
     * Floor of a street, yard or farm row open to the air, so no wall or fence stands on it, away from stairs, the arrival and mobs.
     */
    private boolean isEmberSpot(int x, int y, int z)
    {
        var floor = grid.material(x, y, z);
        if (floor != FLOOR && floor != FLOOR_TRIM && floor != SOIL)
            return false;
        if (!isOpenAt(x, y + 1, z) || !isOpenAt(x, y + 2, z))
            return false;
        return farFromEntry(x, y, z) && !nearStairs(x, y, z) && clearOfMobs(x, y, y + 1, z);
    }

    // Spore puffballs ---------------------------------------------------------------------------------------------------

    private void growPuffballs()
    {
        var candidates = floorCells(cell -> isPuffballSpot(cell[0], cell[1], cell[2]));
        shuffle(candidates);
        int wanted = wanted(PUFFBALLS_PER_SIZE);
        for (var cell : candidates)
        {
            if (puffballs.size() >= wanted)
                break;
            var spot = new int[] { cell[0], cell[1] + 1, cell[2] };
            if (!spaced(puffballs, spot, PUFFBALL_SPACING))
                continue;
            grid.set(spot[0], spot[1], spot[2], SPORE_PUFFBALL);
            puffballs.add(spot);
        }
    }

    /**
     * A floor cell, the houses' planks among them, with room over it out of the walkways, away from stairs, the arrival, mobs and any flame.
     */
    private boolean isPuffballSpot(int x, int y, int z)
    {
        var floor = grid.material(x, y, z);
        if (floor != FLOOR && floor != FLOOR_TRIM && floor != SOIL && floor != PLANKS && floor != EMBER_CARPET)
            return false;
        if (!isOpenAt(x, y + 1, z) || !isOpenAt(x, y + 2, z) || safe.test(x, y + 1, z))
            return false;
        return farFromEntry(x, y, z) && !nearStairs(x, y, z) && clearOfMobs(x, y + 1, y + 2, z) && !nearFlame(x, y + 1, z);
    }

    private boolean nearFlame(int x, int y, int z)
    {
        for (int dy = -FLAME_CLEARANCE; dy <= FLAME_CLEARANCE; dy++)
        {
            for (int dz = -FLAME_CLEARANCE; dz <= FLAME_CLEARANCE; dz++)
            {
                for (int dx = -FLAME_CLEARANCE; dx <= FLAME_CLEARANCE; dx++)
                {
                    if (grid.isInside(x + dx, y + dy, z + dz) && isFlame(grid.material(x + dx, y + dy, z + dz)) && touchesAtBurst(dx, dy, dz))
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether the block this far from a puffball lies in its cloud the moment it bursts, measured as the cloud is, from the puffball's middle to the
     * nearest point of the block.
     */
    static boolean touchesAtBurst(int dx, int dy, int dz)
    {
        double nx = Math.max(0, Math.abs(dx) - 0.5);
        double ny = Math.max(0, Math.abs(dy) - 0.5);
        double nz = Math.max(0, Math.abs(dz) - 0.5);
        return PuffballCycle.inCloud(nx, ny, nz, PuffballCycle.CLOUD_LEAST_RADIUS);
    }

    /** The Mycosis's flames: campfires, magma gills and its lava. */
    static boolean isFlame(DungeonMaterial material)
    {
        return material == CAMPFIRE || material == CAP_GILL || material == FLUID;
    }

    // Shared ------------------------------------------------------------------------------------------------------------

    private boolean isOpenAt(int x, int y, int z)
    {
        return grid.isInside(x, y, z) && grid.material(x, y, z).isOpen();
    }

    /** Whether a stair or slab lies beside or over the cell, where a flight lands. */
    private boolean nearStairs(int x, int y, int z)
    {
        for (int dy = -1; dy <= 2; dy++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    if (!grid.isInside(x + dx, y + dy, z + dz))
                        continue;
                    switch (grid.material(x + dx, y + dy, z + dz))
                    {
                        case STAIRS, SLAB, METAL_STAIRS, METAL_SLAB, ROOF_STAIRS, ROOF_SLAB -> {
                            return true;
                        }
                        default -> { }
                    }
                }
            }
        }
        return false;
    }

    private static boolean spaced(List<int[]> others, int[] cell, int spacing)
    {
        for (var other : others)
        {
            if (Math.abs(other[0] - cell[0]) < spacing && Math.abs(other[1] - cell[1]) < spacing && Math.abs(other[2] - cell[2]) < spacing)
                return false;
        }
        return true;
    }

    private static boolean near(List<int[]> patch, List<int[]> others, int spacing)
    {
        for (var cell : patch)
        {
            if (!spaced(others, cell, spacing))
                return true;
        }
        return false;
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

    private static long pack(int x, int y, int z)
    {
        return ((long) (y & 0xFFFF) << 32) | ((long) (z & 0xFFFF) << 16) | (x & 0xFFFF);
    }

    private static int unpackX(long packed)
    {
        return (int) (packed & 0xFFFF);
    }

    private static int unpackY(long packed)
    {
        return (int) (packed >>> 32 & 0xFFFF);
    }

    private static int unpackZ(long packed)
    {
        return (int) (packed >>> 16 & 0xFFFF);
    }
}
