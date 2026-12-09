package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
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

    // The Cap Mother ---------------------------------------------------------------------------------------------------------------------------------------

    private static final long CAP_MOTHER_SALT = 0xCA9_307EL;
    private static final int[] CAP_MOTHERS_PER_SIZE = { 1, 2, 3 };
    /** Rooms it only stands in when no other will do: a lava pit leaves little floor to sow. */
    private static final Set<String> CAP_MOTHER_LAST_RESORT = Set.of("pit");
    /** Open cells it needs over the floor, its own column and those beside it. */
    public static final int CAP_MOTHER_HEADROOM = 3;
    public static final int CAP_MOTHER_BREADTH = 1;
    public static final double CAP_MOTHER_FROM_ENTRY = 12;
    /** How far round it open floor counts as room to sow, and how far a puffball or ember carpet its sprouts may set off. */
    public static final int CAP_MOTHER_SOW_REACH = 6;
    public static final double CAP_MOTHER_HAZARD_REACH = 8;
    private static final int PUFFBALL_WEIGHT = 4;
    private static final int CAP_MOTHER_MOB_CLEARANCE = 1;
    private static final int CAP_MOTHER_ATTEMPTS = 40;
    private static final int CAP_MOTHER_FLOOR_REACH = 2;
    /** Two Cap Mothers never stand closer than this, so their sowing doesn't cover one floor twice. */
    public static final double CAP_MOTHER_SPACING = 16;

    /**
     * Stands the Cap Mothers, on a random of their own once every other mob and hazard is placed: where the most open floor lies round them to sow, and
     * puffballs and ember carpets their sprouts can set off, in a lava pit only when nothing else will do, on top of the mob budget as the Treants are.
     */
    static void standCapMothers(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs,
                                Laid laid)
    {
        var random = RandomSource.create(blueprint.seed() ^ CAP_MOTHER_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, CAP_MOTHERS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));

        // Rooms with floor to spare first, then cramped ones, and a lava pit's ledges only in a hell with nothing else far enough from the entry
        var sites = new ArrayList<int[]>();
        for (int pass = 0; pass < 4 && sites.isEmpty(); pass++)
        {
            boolean pits = pass >= 2;
            int breadth = pass % 2 == 0 ? CAP_MOTHER_BREADTH : 0;
            for (var room : rooms)
            {
                if (!pits && CAP_MOTHER_LAST_RESORT.contains(room.kind.name()))
                    continue;
                int[] site = capMotherSite(grid, room, entry, mobs, laid, random, breadth);
                if (site != null)
                    sites.add(site);
            }
        }
        sites.sort((a, b) -> Integer.compare(b[3], a[3]));

        var stood = new ArrayList<int[]>();
        for (var site : sites)
        {
            if (stood.size() >= wanted)
                break;
            boolean crowded = false;
            for (var other : stood)
            {
                double dx = other[0] - site[0], dy = other[1] - site[1], dz = other[2] - site[2];
                if (dx * dx + dy * dy + dz * dz < CAP_MOTHER_SPACING * CAP_MOTHER_SPACING)
                    crowded = true;
            }
            if (crowded)
                continue;
            mobs.add(new DungeonMobTable.Placement(DungeonMob.CAP_MOTHER, site[0], site[1], site[2], Direction.UP, 0));
            stood.add(site);
        }
    }

    /** Of a few spots tried in the room, the one with the most to sow round it, as x, y, z and that score. */
    private static int[] capMotherSite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, Laid laid,
                                       RandomSource random, int breadth)
    {
        int[] best = null;
        for (int attempt = 0; attempt < CAP_MOTHER_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - CAP_MOTHER_FLOOR_REACH; y <= room.maxY(); y++)
            {
                if (!standsCapMother(grid, x, y, z, breadth) || !clearOfCapMotherMobs(mobs, x, y, z))
                    continue;
                double dx = x - entry[0], dy = y - entry[1], dz = z - entry[2];
                if (dx * dx + dy * dy + dz * dz < CAP_MOTHER_FROM_ENTRY * CAP_MOTHER_FROM_ENTRY)
                    continue;
                int score = sowingAround(grid, laid, x, y, z);
                if (best == null || score > best[3])
                    best = new int[] { x, y, z, score };
                break;
            }
        }
        return best;
    }

    /** The open floor within its reach to sow on, and the puffballs and ember carpets its sprouts could set off, a puffball counting more. */
    static int sowingAround(DungeonGrid grid, Laid laid, int x, int y, int z)
    {
        int score = 0;
        for (int dz = -CAP_MOTHER_SOW_REACH; dz <= CAP_MOTHER_SOW_REACH; dz++)
        {
            for (int dx = -CAP_MOTHER_SOW_REACH; dx <= CAP_MOTHER_SOW_REACH; dx++)
            {
                if (dx * dx + dz * dz > CAP_MOTHER_SOW_REACH * CAP_MOTHER_SOW_REACH)
                    continue;
                if (sowable(grid, x + dx, y, z + dz))
                    score++;
            }
        }
        for (var puffball : laid.puffballs())
        {
            if (within(puffball, x, y, z, CAP_MOTHER_HAZARD_REACH))
                score += PUFFBALL_WEIGHT;
        }
        for (var ember : laid.embers())
        {
            if (within(ember, x, y, z, CAP_MOTHER_HAZARD_REACH))
                score++;
        }
        return score;
    }

    private static boolean sowable(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        return !floor.isOpen() && floor.isCube() && grid.material(x, y, z).isOpen() && grid.material(x, y + 1, z).isOpen();
    }

    private static boolean within(int[] at, int x, int y, int z, double reach)
    {
        double dx = at[0] - x, dy = at[1] - y, dz = at[2] - z;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    /** Firm floor under it and open air over it, its own column and those beside it. */
    static boolean standsCapMother(DungeonGrid grid, int x, int y, int z)
    {
        return standsCapMother(grid, x, y, z, CAP_MOTHER_BREADTH);
    }

    /** Firm floor under it and open air over its own column, for a hell with no room to spare. */
    static boolean fitsCapMother(DungeonGrid grid, int x, int y, int z)
    {
        return standsCapMother(grid, x, y, z, 0);
    }

    private static boolean standsCapMother(DungeonGrid grid, int x, int y, int z, int breadth)
    {
        if (!grid.isInside(x, y - 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        // Never on ember mycelium, as no mob is
        if (floor.isOpen() || !floor.isCube() || floor == FLUID || floor == EMBER_CARPET)
            return false;
        for (int dx = -breadth; dx <= breadth; dx++)
        {
            for (int dz = -breadth; dz <= breadth; dz++)
            {
                for (int up = 0; up < CAP_MOTHER_HEADROOM; up++)
                {
                    if (!grid.isInside(x + dx, y + up, z + dz) || !grid.material(x + dx, y + up, z + dz).isOpen())
                        return false;
                }
            }
        }
        return true;
    }

    private static boolean clearOfCapMotherMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + 1 + CAP_MOTHER_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, CAP_MOTHER_HEADROOM))
                return false;
        }
        return true;
    }
}
