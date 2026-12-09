package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * What the flash and the years left on a Glassed Wastes city once the void has finished mangling it: the shadows burned on its walls, dunes banked
 * against them, sinking sand in their hollows and sandfalls pouring off the islands' edges. Nothing here is laid on a walkway, so routes stay open,
 * though a sandfall may pour across one.
 */
final class GlassedDunes
{
    @FunctionalInterface
    interface CellTest
    {
        boolean test(int x, int y, int z);
    }

    private static final double DUNE_SCALE = 18;
    private static final double DUNE_STRENGTH = 1.8;
    private static final double DUNE_BASE = 0.3;
    /** How much each wall close by banks the sand up. */
    private static final double BANK_PER_WALL = 0.8;
    private static final int BANK_REACH = 2;
    private static final int MAX_DUNE = 4;
    /** A dune climbs no more than a block for each block it lies from a walkway, so a walkway is a trench with sloped sides. */
    private static final int SLOPE_REACH = 3;
    private static final int ENTRY_CLEARING = 6;

    private static final double SINKING_SCALE = 9;
    /** Above this patch noise sand sinks, lowered as difficulty rises: about one patch in four in the hardest dungeons. */
    private static final double SINKING_THRESHOLD = 0.75;
    private static final double SINKING_THRESHOLD_PER_DIFFICULTY = 0.07;
    private static final int MIN_SINKING_DEPTH = 2;

    private static final int[] SANDFALLS_BY_SIZE = { 1, 5, 14 };
    private static final int SANDFALL_ATTEMPTS_EACH = 80;
    private static final int MIN_SANDFALL_DROP = 5;
    private static final int MIN_SANDFALL_SPACING = 6;
    private static final int MIN_SANDFALL_FROM_ENTRY = 10;

    private static final int SHADOW_ONE_IN = 6;

    private static final int BURROW_REACH = 6;
    private static final int BURROW_HEIGHT = 4;

    private static final long SANDCLAD_SALT = 0x5A_DC1AL;
    /** Sandclads a Glassed Wastes keeps by size at the hardest difficulty, fewer below, never none. */
    public static final int[] SANDCLADS_PER_SIZE = { 1, 2, 3 };
    public static final int SANDCLAD_HEADROOM = 3;
    public static final int SANDCLAD_FROM_ENTRY = 12;
    public static final int SANDCLAD_MOB_CLEARANCE = 2;
    /** How near sand a Sandclad would rather stand, so its coat is in reach when it is stripped. */
    public static final int SANDCLAD_SAND_REACH = 6;
    private static final int SANDCLAD_ATTEMPTS = 40;
    private static final int SANDCLAD_FLOOR_REACH = 2;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final CellTest safe;
    private final int[] entry;
    private final RandomSource random;
    private final SimplexNoise dunes;
    private final SimplexNoise sinking;

    GlassedDunes(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, CellTest safe, int[] entry, RandomSource random)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.safe = safe;
        this.entry = entry;
        this.random = random;
        dunes = new SimplexNoise(random);
        sinking = new SimplexNoise(random);
    }

    void grow()
    {
        burnShadows();
        bankDunes();
        softenHollows();
        pourSandfalls();
    }

    private int last()
    {
        return grid.width - 1 - DungeonPlan.SHELL;
    }

    private boolean isInner(int x, int y, int z)
    {
        int last = last();
        return x >= DungeonPlan.SHELL && y >= DungeonPlan.SHELL && z >= DungeonPlan.SHELL && x <= last && y <= last && z <= last;
    }

    private boolean isFree(int x, int y, int z)
    {
        return isInner(x, y, z) && grid.material(x, y, z).isOpen() && !safe.test(x, y, z);
    }

    private boolean nearEntry(int x, int y, int z, int reach)
    {
        return Math.abs(x - entry[0]) < reach && Math.abs(y - entry[1]) < reach && Math.abs(z - entry[2]) < reach;
    }

    private static boolean isGround(DungeonMaterial material)
    {
        return switch (material)
        {
            case FLOOR, FLOOR_TRIM, ROCK, ROCK_NATIVE, GLASS_FLOOR, POOL_BED, SAND -> true;
            default -> false;
        };
    }

    /**
     * Two blocks of wall with open floor before them: about one in {@link #SHADOW_ONE_IN} keeps someone's shadow.
     */
    private void burnShadows()
    {
        for (var room : rooms)
        {
            for (int y = room.minY() + 1; y < room.maxY() - 1; y++)
            {
                for (int z = room.minZ(); z <= room.maxZ(); z++)
                {
                    for (int x = room.minX(); x <= room.maxX(); x++)
                    {
                        if (grid.material(x, y, z) != WALL || grid.material(x, y + 1, z) != WALL || random.nextInt(SHADOW_ONE_IN) != 0)
                            continue;
                        for (var side : Direction.Plane.HORIZONTAL)
                        {
                            int fx = x + side.getStepX(), fz = z + side.getStepZ();
                            if (grid.material(fx, y, fz).isOpen() && grid.material(fx, y + 1, fz).isOpen() && isGround(grid.material(fx, y - 1, fz))
                                && !grid.material(x - side.getStepX(), y, z - side.getStepZ()).isOpen() && !hasShadowBeside(x, y, z))
                            {
                                grid.set(x, y, z, SHADOW, side, false);
                                grid.set(x, y + 1, z, SHADOW, side, true);
                                break;
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean hasShadowBeside(int x, int y, int z)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (grid.material(x + side.getStepX(), y, z + side.getStepZ()) == SHADOW)
                return true;
        }
        return false;
    }

    /**
     * Sand on every open floor, deeper where the dune noise rises and against walls, climbing from each walkway as a slope.
     */
    private void bankDunes()
    {
        int last = last();
        for (int z = DungeonPlan.SHELL; z <= last; z++)
        {
            for (int x = DungeonPlan.SHELL; x <= last; x++)
            {
                double noise = dunes.get(x / DUNE_SCALE, 0, z / DUNE_SCALE);
                for (int y = DungeonPlan.SHELL + 1; y < last; y++)
                {
                    if (!isFree(x, y, z) || !isGround(grid.material(x, y - 1, z)) || grid.material(x, y - 1, z) == SAND || nearEntry(x, y, z, ENTRY_CLEARING))
                        continue;

                    double want = DUNE_BASE + noise * DUNE_STRENGTH + walls(x, y, z) * BANK_PER_WALL;
                    int depth = Math.min(Math.min(MAX_DUNE, (int) want), distanceToSafe(x, y, z));
                    int filled = 0;
                    while (filled < depth && isFree(x, y + filled, z))
                    {
                        grid.set(x, y + filled, z, SAND);
                        filled++;
                    }
                    y += filled;
                }
            }
        }
    }

    private int walls(int x, int y, int z)
    {
        int walls = 0;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            for (int step = 1; step <= BANK_REACH; step++)
            {
                var material = grid.material(x + side.getStepX() * step, y, z + side.getStepZ() * step);
                if (!material.isOpen() && material != SAND)
                {
                    walls++;
                    break;
                }
            }
        }
        return walls;
    }

    private int distanceToSafe(int x, int y, int z)
    {
        for (int reach = 1; reach <= SLOPE_REACH; reach++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    if ((Math.abs(dx) == reach || Math.abs(dz) == reach) && grid.isInside(x + dx, y, z + dz) && safe.test(x + dx, y, z + dz))
                        return reach;
                }
            }
        }
        return MAX_DUNE;
    }

    /**
     * Patches of the dunes' tops turn to sinking sand, as deep as the sand there, never beside a walkway.
     */
    private void softenHollows()
    {
        double threshold = SINKING_THRESHOLD - SINKING_THRESHOLD_PER_DIFFICULTY * (blueprint.difficulty() - DungeonAddress.MIN_DIFFICULTY);
        int last = last();
        for (int z = DungeonPlan.SHELL; z <= last; z++)
        {
            for (int x = DungeonPlan.SHELL; x <= last; x++)
            {
                if (sinking.get(x / SINKING_SCALE, 0, z / SINKING_SCALE) < threshold)
                    continue;
                for (int y = last; y > DungeonPlan.SHELL; y--)
                {
                    if (grid.material(x, y, z) != SAND || !grid.material(x, y + 1, z).isOpen() || besideSafe(x, y + 1, z) || nearEntry(x, y, z, ENTRY_CLEARING))
                        continue;
                    int depth = 0;
                    while (grid.material(x, y - depth, z) == SAND)
                        depth++;
                    if (depth < MIN_SINKING_DEPTH)
                        continue;
                    for (int down = 0; down < depth; down++)
                        grid.set(x, y - down, z, SINKING_SAND);
                    y -= depth;
                }
            }
        }
    }

    private boolean besideSafe(int x, int y, int z)
    {
        for (int dz = -1; dz <= 1; dz++)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                if (safe.test(x + dx, y, z + dz))
                    return true;
            }
        }
        return false;
    }

    /**
     * Sources under the rims of islands and floors, each with a clear drop below it.
     */
    private void pourSandfalls()
    {
        int wanted = SANDFALLS_BY_SIZE[blueprint.size().ordinal()] + blueprint.difficulty() - DungeonAddress.MIN_DIFFICULTY;
        var placed = new ArrayList<int[]>();
        int last = last();
        for (int attempt = 0; attempt < wanted * SANDFALL_ATTEMPTS_EACH && placed.size() < wanted; attempt++)
        {
            int x = DungeonPlan.SHELL + random.nextInt(last - DungeonPlan.SHELL);
            int y = DungeonPlan.SHELL + MIN_SANDFALL_DROP + random.nextInt(last - DungeonPlan.SHELL - MIN_SANDFALL_DROP);
            int z = DungeonPlan.SHELL + random.nextInt(last - DungeonPlan.SHELL);
            if (isSandfallSite(x, y, z) && isApart(placed, x, y, z) && !nearEntry(x, y, z, MIN_SANDFALL_FROM_ENTRY))
            {
                grid.set(x, y, z, SANDFALL);
                placed.add(new int[] { x, y, z });
            }
        }
    }

    private boolean isSandfallSite(int x, int y, int z)
    {
        var material = grid.material(x, y, z);
        if (!isGround(material) && material != WALL || safe.test(x, y, z) || grid.material(x, y + 1, z).isOpen())
            return false;
        for (int down = 1; down <= MIN_SANDFALL_DROP; down++)
        {
            if (!grid.material(x, y - down, z).isOpen())
                return false;
        }
        // At an edge: open air beside it, so the sand pours off the rim rather than out of a ceiling
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (grid.material(x + side.getStepX() * 2, y, z + side.getStepZ() * 2).isOpen())
                return true;
        }
        return false;
    }

    private static boolean isApart(List<int[]> placed, int x, int y, int z)
    {
        for (var other : placed)
        {
            if (Math.abs(other[0] - x) < MIN_SANDFALL_SPACING && Math.abs(other[2] - z) < MIN_SANDFALL_SPACING && Math.abs(other[1] - y) < MIN_SANDFALL_SPACING * 3)
                return false;
        }
        return true;
    }

    /**
     * Small and medium crabs set down near sand lie buried in it instead, as mounds that burst when someone comes near.
     */
    static void burrowCrabs(DungeonGrid grid, List<DungeonMobTable.Placement> mobs, CellTest safe)
    {
        var iterator = mobs.iterator();
        while (iterator.hasNext())
        {
            var placement = iterator.next();
            var mound = switch (placement.mob())
            {
                case CRAB_SMALL -> CRAB_MOUND_SMALL;
                case CRAB_MEDIUM -> CRAB_MOUND_MEDIUM;
                default -> null;
            };
            if (mound == null)
                continue;
            var site = burrowSite(grid, placement, (x, y, z) -> safe.test(x, y, z) || standsIn(mobs, placement, x, y, z));
            if (site != null)
            {
                grid.set(site[0], site[1], site[2], mound);
                iterator.remove();
            }
        }
    }

    /**
     * Stands the Wastes' Sandclads on open ground, each in a room of its own, out of the entry's reach and clear of other mobs, near sand where a room
     * has it. Run once the mobs are placed, on a random of its own, so the rest of the plan stays as it was.
     */
    static void standSandclads(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        var random = RandomSource.create(blueprint.seed() ^ SANDCLAD_SALT);
        int difficulty = Math.max(DungeonAddress.MIN_DIFFICULTY, blueprint.difficulty());
        int wanted = Math.max(1, SANDCLADS_PER_SIZE[blueprint.size().ordinal()] * (1 + difficulty) / (1 + DungeonAddress.MAX_DIFFICULTY));
        var order = new ArrayList<>(rooms);
        for (int i = order.size() - 1; i > 0; i--)
            java.util.Collections.swap(order, i, random.nextInt(i + 1));

        int stood = 0;
        // Rooms with sand near open ground first, then any open ground at all
        for (boolean nearSand : new boolean[] { true, false })
        {
            for (var room : order)
            {
                if (stood >= wanted)
                    return;
                if (mobs.stream().anyMatch(mob -> mob.mob() == DungeonMob.SANDCLAD && inside(room, mob.x(), mob.y(), mob.z())))
                    continue;
                int[] at = sandcladSite(grid, room, entry, mobs, nearSand, random);
                if (at == null)
                    continue;
                mobs.add(new DungeonMobTable.Placement(DungeonMob.SANDCLAD, at[0], at[1], at[2], Direction.UP, 0));
                stood++;
            }
        }
    }

    private static int[] sandcladSite(DungeonGrid grid, DungeonRoom room, int[] entry, List<DungeonMobTable.Placement> mobs, boolean nearSand, RandomSource random)
    {
        for (int attempt = 0; attempt < SANDCLAD_ATTEMPTS; attempt++)
        {
            int x = room.minX() + random.nextInt(room.maxX() - room.minX() + 1);
            int z = room.minZ() + random.nextInt(room.maxZ() - room.minZ() + 1);
            for (int y = room.minY() - SANDCLAD_FLOOR_REACH; y <= room.minY() + SANDCLAD_FLOOR_REACH + 1; y++)
            {
                if (!standsSandclad(grid, x, y, z) || Math.abs(x - entry[0]) < SANDCLAD_FROM_ENTRY && Math.abs(y - entry[1]) < SANDCLAD_FROM_ENTRY
                                                      && Math.abs(z - entry[2]) < SANDCLAD_FROM_ENTRY)
                    continue;
                if (!clearOfMobs(mobs, x, y, z) || nearSand && !sandNear(grid, x, y, z))
                    continue;
                return new int[] { x, y, z };
            }
        }
        return null;
    }

    /** Solid ground under it that holds its weight, neither brittle glass nor sinking sand, and open air for its whole height. */
    static boolean standsSandclad(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !isGround(grid.material(x, y - 1, z)))
            return false;
        for (int up = 0; up < SANDCLAD_HEADROOM; up++)
        {
            if (!grid.isInside(x, y + up, z) || !grid.material(x, y + up, z).isOpen())
                return false;
        }
        return true;
    }

    private static boolean sandNear(DungeonGrid grid, int x, int y, int z)
    {
        for (int dy = -2; dy <= 1; dy++)
        {
            for (int dz = -SANDCLAD_SAND_REACH; dz <= SANDCLAD_SAND_REACH; dz++)
            {
                for (int dx = -SANDCLAD_SAND_REACH; dx <= SANDCLAD_SAND_REACH; dx++)
                {
                    var material = grid.material(x + dx, y - 1 + dy, z + dz);
                    if (material == SAND || material == SINKING_SAND)
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean clearOfMobs(List<DungeonMobTable.Placement> mobs, int x, int y, int z)
    {
        for (var mob : mobs)
        {
            int reach = mob.mob().halfWidth + SANDCLAD_MOB_CLEARANCE;
            if (Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && Math.abs(mob.y() - y) <= Math.max(mob.mob().height, SANDCLAD_HEADROOM))
                return false;
        }
        return true;
    }

    private static boolean inside(DungeonRoom room, int x, int y, int z)
    {
        return x >= room.minX() && x <= room.maxX() && z >= room.minZ() && z <= room.maxZ() && y >= room.minY() - SANDCLAD_FLOOR_REACH && y <= room.maxY();
    }

    /** Whether another mob already stands in a cell, which a mound would bury it in. */
    private static boolean standsIn(List<DungeonMobTable.Placement> mobs, DungeonMobTable.Placement self, int x, int y, int z)
    {
        for (var other : mobs)
        {
            if (other == self)
                continue;
            var mob = other.mob();
            if (Math.abs(x - other.x()) <= mob.halfWidth && Math.abs(z - other.z()) <= mob.halfWidth && y >= other.y() && y < other.y() + Math.max(1, mob.height))
                return true;
        }
        return false;
    }

    private static int[] burrowSite(DungeonGrid grid, DungeonMobTable.Placement placement, CellTest safe)
    {
        int[] best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dy = -BURROW_HEIGHT; dy <= BURROW_HEIGHT + placement.scanHeight(); dy++)
        {
            for (int dz = -BURROW_REACH; dz <= BURROW_REACH; dz++)
            {
                for (int dx = -BURROW_REACH; dx <= BURROW_REACH; dx++)
                {
                    int x = placement.x() + dx, y = placement.y() + dy, z = placement.z() + dz;
                    int distance = dx * dx + dz * dz + dy * dy;
                    // Only bare air or fill light, so a mound never buries another crab's mound, the return rift or a fitting
                    var material = grid.material(x, y, z);
                    if (distance >= bestDistance || !grid.isInside(x, y, z) || material != AIR && material != FILL_LIGHT || safe.test(x, y, z))
                        continue;
                    var below = grid.material(x, y - 1, z);
                    if (below == SAND || below == SINKING_SAND)
                    {
                        best = new int[] { x, y, z };
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }
}
