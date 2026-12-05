package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * Finds the hollows in a patch of ground that a pool would sit in, and digs one where the ground is too flat to hold any. Pure, so it is unit tested.
 * <p>
 * The ground is a square grid of heights, each the y of the top solid block of its column; cell (x, z) is at {@code x + z * size}. A pool fills its
 * hollow's cells from just over their ground up to its level, and every column round it stands at least that high, so nothing spills.
 */
public final class BasinFinder
{
    /**
     * A pool's cells, each filled from one over its ground up to and including {@code level}.
     */
    public record Pool(IntList cells, int level, int volume)
    {
        /**
         * The cell nearest the given one, by grid distance.
         */
        public int nearestTo(int size, int x, int z)
        {
            int best = cells.getInt(0);
            int bestDistance = Integer.MAX_VALUE;
            for (int i = 0; i < cells.size(); i++)
            {
                int cell = cells.getInt(i);
                int dx = cell % size - x, dz = cell / size - z;
                int distance = dx * dx + dz * dz;
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = cell;
                }
            }
            return best;
        }
    }

    /**
     * A bowl dug into flat ground: how far down each of its cells goes, then the pool it holds.
     */
    public record Dig(IntList cells, int[] depths, Pool pool)
    {
    }

    private BasinFinder()
    {
    }

    /**
     * How high each column's water would stand if it rained until every hollow overflowed: the lowest rim it would have to climb over to leave the grid.
     * Priority flood from the edges inward.
     */
    public static int[] spillLevels(int[] heights, int size)
    {
        var spill = new int[heights.length];
        var done = new boolean[heights.length];
        var queue = new PriorityQueue<long[]>((a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < heights.length; i++)
        {
            int x = i % size, z = i / size;
            if (x == 0 || z == 0 || x == size - 1 || z == size - 1)
            {
                spill[i] = heights[i];
                done[i] = true;
                queue.add(new long[] { heights[i], i });
            }
        }
        while (!queue.isEmpty())
        {
            var next = queue.poll();
            int cell = (int) next[1];
            int level = (int) next[0];
            int x = cell % size, z = cell / size;
            for (int side = 0; side < 4; side++)
            {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= size || nz >= size)
                    continue;
                int neighbour = nx + nz * size;
                if (done[neighbour])
                    continue;
                done[neighbour] = true;
                spill[neighbour] = Math.max(heights[neighbour], level);
                queue.add(new long[] { spill[neighbour], neighbour });
            }
        }
        return spill;
    }

    /**
     * The best pool within reach of a point: the nearest hollow at least {@code minVolume} big, lowered until it holds no more than {@code maxVolume}, made
     * only of cells the filter allows.
     *
     * @return the pool, or null where the ground holds none
     */
    public static @Nullable Pool find(int[] heights, int size, int fromX, int fromZ, int reach, int minVolume, int maxVolume, IntPredicate allowed)
    {
        var spill = spillLevels(heights, size);
        var seen = new boolean[heights.length];
        Pool best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int start = 0; start < heights.length; start++)
        {
            if (seen[start] || spill[start] <= heights[start])
                continue;
            // One hollow: its cells under the same spill level, joined side by side
            var hollow = new IntArrayList();
            var open = new ArrayDeque<Integer>();
            open.add(start);
            seen[start] = true;
            int level = spill[start];
            int lowest = start;
            boolean usable = true;
            while (!open.isEmpty())
            {
                int cell = open.poll();
                hollow.add(cell);
                if (!allowed.test(cell))
                    usable = false;
                if (heights[cell] < heights[lowest])
                    lowest = cell;
                int x = cell % size, z = cell / size;
                for (int side = 0; side < 4; side++)
                {
                    int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                    if (nx < 0 || nz < 0 || nx >= size || nz >= size)
                        continue;
                    int neighbour = nx + nz * size;
                    if (!seen[neighbour] && spill[neighbour] == level && heights[neighbour] < level)
                    {
                        seen[neighbour] = true;
                        open.add(neighbour);
                    }
                }
            }
            if (!usable)
                continue;

            var pool = lowered(heights, size, lowest, level, maxVolume);
            if (pool == null || pool.volume() < minVolume)
                continue;
            int near = pool.nearestTo(size, fromX, fromZ);
            int dx = near % size - fromX, dz = near / size - fromZ;
            int distance = dx * dx + dz * dz;
            if (distance <= reach * reach && distance < bestDistance)
            {
                bestDistance = distance;
                best = pool;
            }
        }
        return best;
    }

    /**
     * The pool from the hollow's lowest cell at the highest level up to its rim that holds no more than the most allowed.
     */
    static @Nullable Pool lowered(int[] heights, int size, int lowest, int rim, int maxVolume)
    {
        Pool best = null;
        for (int level = heights[lowest] + 1; level <= rim; level++)
        {
            var pool = fill(heights, size, lowest, level);
            if (pool.volume() > maxVolume)
                break;
            best = pool;
        }
        return best;
    }

    /**
     * Every cell joined to the start under the level, and how many blocks of pool they hold.
     */
    static Pool fill(int[] heights, int size, int start, int level)
    {
        var cells = new IntArrayList();
        var seen = new boolean[heights.length];
        var open = new ArrayDeque<Integer>();
        open.add(start);
        seen[start] = true;
        int volume = 0;
        while (!open.isEmpty())
        {
            int cell = open.poll();
            cells.add(cell);
            volume += level - heights[cell];
            int x = cell % size, z = cell / size;
            for (int side = 0; side < 4; side++)
            {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= size || nz >= size)
                    continue;
                int neighbour = nx + nz * size;
                if (!seen[neighbour] && heights[neighbour] < level)
                {
                    seen[neighbour] = true;
                    open.add(neighbour);
                }
            }
        }
        return new Pool(cells, level, volume);
    }

    /**
     * A bowl dug round a cell of flat ground: deepest in its middle, its edge ragged, every cell at least one deep, and its pool filled level with the
     * ground it was dug from. Cells the filter refuses are left undug, so the bowl keeps a rim there.
     *
     * @return the bowl, or null where the ground round it isn't flat enough to hold its pool
     */
    public static @Nullable Dig dig(int[] heights, int size, int centerX, int centerZ, float radius, int depth, long seed, IntPredicate allowed)
    {
        var random = new Random(seed);
        int ground = heights[centerX + centerZ * size];
        var cells = new IntArrayList();
        var depths = new IntArrayList();
        int reach = (int) Math.ceil(radius + 1);
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                int x = centerX + dx, z = centerZ + dz;
                // Never the grid's edge, so the bowl always has a rim
                if (x <= 0 || z <= 0 || x >= size - 1 || z >= size - 1)
                    continue;
                float edge = radius * (0.8F + random.nextFloat() * 0.4F);
                float distance = (float) Math.sqrt(dx * dx + dz * dz);
                int cell = x + z * size;
                if (distance > edge || !allowed.test(cell) || heights[cell] != ground)
                    continue;
                float share = distance / Math.max(edge, 0.01F);
                cells.add(cell);
                depths.add(Math.max(1, Math.round(depth * (1 - share * share))));
            }
        }
        if (cells.isEmpty())
            return null;

        var inBowl = new boolean[heights.length];
        cells.forEach(cell -> inBowl[cell] = true);
        int volume = 0;
        for (int i = 0; i < cells.size(); i++)
        {
            int cell = cells.getInt(i);
            volume += depths.getInt(i);
            int x = cell % size, z = cell / size;
            // Whatever borders the bowl must stand at least as high as the ground it was dug from, or the pool would run out
            for (int side = 0; side < 4; side++)
            {
                int neighbour = (x + (side == 0 ? 1 : side == 1 ? -1 : 0)) + (z + (side == 2 ? 1 : side == 3 ? -1 : 0)) * size;
                if (!inBowl[neighbour] && heights[neighbour] < ground)
                    return null;
            }
        }
        return new Dig(cells, depths.toIntArray(), new Pool(cells, ground, volume));
    }
}
