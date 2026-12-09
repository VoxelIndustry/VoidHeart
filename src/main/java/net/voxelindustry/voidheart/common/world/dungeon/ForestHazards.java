package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.forest.TideClock;
import net.voxelindustry.voidheart.common.content.forest.TideFlood;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * The Corrupted Forest's hazards, set once its rooms, pools, trees and mobs are settled: a spring under some of the toxic pools that floods them out over
 * the ground round them now and then, and snare roots hanging from the inverted trees' crowns over the ground they shade. Neither shuts a way: a flood
 * only slows and poisons, and a snare holds a while. More of each in harder forests, never harder ones.
 * <p>
 * It draws from a random of its own, so the rest of a forest's layout is the same with or without them, but for the plants cleared from the ground a
 * pool floods.
 */
final class ForestHazards
{
    /** What was laid: each spring under a pool, and each snare root, hanging from the cell over it. */
    record Laid(List<int[]> springs, List<int[]> snares)
    {
        static final Laid NONE = new Laid(List.of(), List.of());
    }

    /** A pool smaller than this is a terrace's puddle and never floods. */
    static final int MIN_POOL = 4;
    /** Air under a crown before the ground, which a snare root hangs into the top of. */
    static final int SNARE_DROP = 3;
    static final int SNARE_SPACING = 3;
    static final double ENTRY_CLEARANCE = 8;

    private static final long SALT = 0xF0_2E57L;
    private static final int CELL_MARGIN = 2;

    private final DungeonBlueprint blueprint;
    private final DungeonGrid grid;
    private final List<DungeonRoom> rooms;
    private final int[] entry;
    private final List<DungeonMobTable.Placement> mobs;
    private final RandomSource random;
    private final List<int[]> springs = new ArrayList<>();
    private final List<int[]> snares = new ArrayList<>();
    private final Set<Long> seenSurface = new HashSet<>();

    ForestHazards(DungeonBlueprint blueprint, DungeonGrid grid, List<DungeonRoom> rooms, int[] entry, List<DungeonMobTable.Placement> mobs)
    {
        this.blueprint = blueprint;
        this.grid = grid;
        this.rooms = rooms;
        this.entry = entry;
        this.mobs = mobs;
        random = RandomSource.create(blueprint.seed() ^ SALT);
    }

    Laid lay()
    {
        int difficulty = Math.max(1, blueprint.difficulty());
        double springChance = Math.min(1, 0.4 + 0.15 * difficulty);
        for (var room : rooms)
        {
            for (var pool : pools(room))
            {
                if (random.nextDouble() < springChance)
                    trySpring(pool);
            }
            hangSnares(room, difficulty);
        }
        return new Laid(springs, snares);
    }

    // Tides -----------------------------------------------------------------------------------------------------------------------------

    /** The surface of every pool in the room, each found once. */
    private List<List<int[]>> pools(DungeonRoom room)
    {
        var pools = new ArrayList<List<int[]>>();
        for (int y = room.minY() - CELL_MARGIN; y <= room.maxY(); y++)
        {
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    if (!isFluid(x, y, z) || isFluid(x, y + 1, z) || seenSurface.contains(key(x, y, z)))
                        continue;
                    // Down to the bed under this cell, and the surface back up from there
                    int bed = y;
                    while (isFluid(x, bed - 1, z))
                        bed--;
                    var surface = TideFlood.surface(this::isFluid, x, bed - 1, z);
                    surface.forEach(cell -> seenSurface.add(key(cell[0], cell[1], cell[2])));
                    if (surface.size() >= MIN_POOL)
                        pools.add(surface);
                }
            }
        }
        return pools;
    }

    private void trySpring(List<int[]> surface)
    {
        // The spring sits in the bed under the open water nearest the pool's middle, never in place of one of its lights
        double cx = surface.stream().mapToInt(cell -> cell[0]).average().orElse(0);
        double cz = surface.stream().mapToInt(cell -> cell[2]).average().orElse(0);
        int[] spring = null;
        for (var cell : surface.stream().sorted(java.util.Comparator.comparingDouble(cell -> distance(cell, cx, cz))).toList())
        {
            int bed = cell[1];
            while (isFluid(cell[0], bed, cell[2]))
                bed--;
            if (grid.isInside(cell[0], bed, cell[2]) && grid.material(cell[0], bed, cell[2]) == POOL_BED
                && TideFlood.surface(this::isFluid, cell[0], bed, cell[2]).size() == surface.size())
            {
                spring = new int[] { cell[0], bed, cell[2] };
                break;
            }
        }
        if (spring == null)
            return;

        // Flood only the part the spring floods in the world, so the plan clears and counts the same cells
        var rings = TideFlood.rings(TideFlood.nearSpring(surface, spring[0], spring[2]), this::isFloodable, this::isGround, TideClock.REACH);
        // A pool a walkway has paved over all but a corner of has too little open water to rise from
        if (rings.getFirst().size() < MIN_POOL)
            return;
        for (var ring : rings)
        {
            for (var cell : ring)
            {
                if (!farFromEntry(cell[0], cell[1], cell[2]))
                    return;
            }
        }
        for (var ring : rings)
        {
            for (var cell : ring)
                clearPlant(cell[0], cell[1], cell[2]);
        }
        grid.set(spring[0], spring[1], spring[2], TIDE_SPRING);
        springs.add(spring);
    }

    private void clearPlant(int x, int y, int z)
    {
        var material = grid.material(x, y, z);
        if (material == PLANT || material == TALL_PLANT)
            grid.set(x, y, z, AIR);
        if (material == TALL_PLANT && grid.isInside(x, y + 1, z) && grid.material(x, y + 1, z) == TALL_PLANT)
            grid.set(x, y + 1, z, AIR);
    }

    private boolean isFluid(int x, int y, int z)
    {
        return grid.isInside(x, y, z) && grid.material(x, y, z) == FLUID;
    }

    /** Open air or a plant the flood washes away. */
    boolean isFloodable(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z))
            return false;
        var material = grid.material(x, y, z);
        return material.isOpen() || material == PLANT || material == TALL_PLANT;
    }

    boolean isGround(int x, int y, int z)
    {
        if (!grid.isInside(x, y, z))
            return false;
        var material = grid.material(x, y, z);
        return material != FLUID && !material.isPassable() && material.isCube() && !material.isOpen();
    }

    // Snares ----------------------------------------------------------------------------------------------------------------------------

    /**
     * Snare roots under the room's crowns: from the lowest leaves with just enough air under them to walk through, over solid ground.
     */
    private void hangSnares(DungeonRoom room, int difficulty)
    {
        var candidates = new ArrayList<int[]>();
        for (int y = room.minY(); y <= room.maxY() + CELL_MARGIN; y++)
        {
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    if (!grid.isInside(x, y, z) || grid.material(x, y, z) != LEAVES)
                        continue;
                    boolean clear = true;
                    for (int dy = 1; dy <= SNARE_DROP && clear; dy++)
                        clear = grid.isInside(x, y - dy, z) && grid.material(x, y - dy, z).isOpen();
                    if (clear && isGround(x, y - SNARE_DROP - 1, z) && farFromEntry(x, y - SNARE_DROP, z) && clearOfMobs(x, y - SNARE_DROP, y - 1, z))
                        candidates.add(new int[] { x, y - 1, z });
                }
            }
        }
        if (candidates.isEmpty())
            return;
        for (int i = candidates.size() - 1; i > 0; i--)
            java.util.Collections.swap(candidates, i, random.nextInt(i + 1));

        // A crown's underside has only two or three cells of leaves with a clean drop under them: about one snare a tree in the easiest forests, two
        // in the hardest
        double expected = candidates.size() / 2.5 * (0.6 + 0.3 * difficulty) / 1.5;
        int wanted = (int) expected + (random.nextDouble() < expected - (int) expected ? 1 : 0);
        int hung = 0;
        for (var snare : candidates)
        {
            if (hung >= wanted)
                break;
            if (snares.stream().anyMatch(other -> Math.abs(other[0] - snare[0]) < SNARE_SPACING && Math.abs(other[2] - snare[2]) < SNARE_SPACING
                                                  && Math.abs(other[1] - snare[1]) < SNARE_SPACING))
                continue;
            grid.set(snare[0], snare[1], snare[2], SNARE_ROOT);
            snares.add(snare);
            hung++;
        }
    }

    // Shared ----------------------------------------------------------------------------------------------------------------------------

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

    private static double distance(int[] cell, double cx, double cz)
    {
        return (cell[0] - cx) * (cell[0] - cx) + (cell[2] - cz) * (cell[2] - cz);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x1FFFFF) | (((long) z & 0x1FFFFF) << 21) | (((long) y & 0x3FFFFF) << 42);
    }
}
