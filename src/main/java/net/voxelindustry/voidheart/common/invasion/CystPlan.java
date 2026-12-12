package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * A bile cyst, the pool a tentacle raises where it can only reach water: a floor of flesh laid at the raft's level over the whole cyst, a wall of gristle
 * {@link #HEIGHT} blocks high round its rim, and acid filled inside up to the wall's top, so the acid stands over the water and never touches it. It is
 * planned on the same height grid as a pool ({@link BasinFinder}), and only over flat, open water. Pure, so it is unit tested.
 */
public final class CystPlan
{
    // How high its wall stands over its floor, and so how deep its acid
    public static final int HEIGHT = 2;

    /**
     * A block of the cyst, in grid columns and world height.
     */
    public record Block(int x, int y, int z)
    {
    }

    /**
     * @param level    the y of its floor, the water's top
     * @param interior the cells its acid fills
     * @param wall     the cells its wall stands on
     * @param build    its floor, then its wall course by course, in the order they are laid
     * @param fill     its acid, from the bottom up
     */
    public record Cyst(int level, IntList interior, IntList wall, List<Block> build, List<Block> fill)
    {
        /**
         * The wall cell nearest the given one, where a tentacle hooks over the rim.
         */
        public int nearestWall(int size, int x, int z)
        {
            return nearest(wall, size, x, z);
        }

        /**
         * The interior cell nearest the given one, over which a tentacle's tip hangs.
         */
        public int nearestInterior(int size, int x, int z)
        {
            return nearest(interior, size, x, z);
        }

        public boolean holds(int cell)
        {
            return interior.contains(cell) || wall.contains(cell);
        }
    }

    private CystPlan()
    {
    }

    /**
     * A cyst round a cell of open water: ragged at its edge, at least {@link InvasionBalance#POOL_MIN_VOLUME} and at most
     * {@link InvasionBalance#POOL_MAX_VOLUME} blocks of acid.
     *
     * @param heights each column's top, as {@link BasinFinder} reads them
     * @param wet     which columns are wet
     * @param allowed which cells it may take, as within the breach's reach and not another pool's
     * @return the cyst, or null where the water round the cell isn't open and level, or the cyst would be too small or too big
     */
    public static @Nullable Cyst plan(int[] heights, boolean[] wet, int size, int centerX, int centerZ, float radius, long seed, IntPredicate allowed)
    {
        if (centerX <= 0 || centerZ <= 0 || centerX >= size - 1 || centerZ >= size - 1)
            return null;
        var random = new Random(seed);
        int level = heights[centerX + centerZ * size];
        var inside = new boolean[heights.length];
        var interior = new IntArrayList();
        int reach = (int) Math.ceil(radius * 1.2F) + 1;
        for (int dz = -reach; dz <= reach; dz++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                int x = centerX + dx, z = centerZ + dz;
                float edge = radius * (0.85F + random.nextFloat() * 0.3F);
                if (x <= 0 || z <= 0 || x >= size - 1 || z >= size - 1 || (dx != 0 || dz != 0) && Math.sqrt(dx * dx + dz * dz) > edge)
                    continue;
                int cell = x + z * size;
                inside[cell] = true;
                interior.add(cell);
            }
        }

        // Its wall closes round it on every side, corners too, so it reads as one rim
        var wall = new IntArrayList();
        var walled = new boolean[heights.length];
        for (int i = 0; i < interior.size(); i++)
        {
            int cell = interior.getInt(i), x = cell % size, z = cell / size;
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++)
                {
                    int nx = x + dx, nz = z + dz;
                    if (nx < 0 || nz < 0 || nx >= size || nz >= size)
                        return null;
                    int neighbour = nx + nz * size;
                    if (!inside[neighbour] && !walled[neighbour])
                    {
                        walled[neighbour] = true;
                        wall.add(neighbour);
                    }
                }
        }

        for (var cells : List.of(interior, wall))
            for (int i = 0; i < cells.size(); i++)
            {
                int cell = cells.getInt(i);
                if (!wet[cell] || heights[cell] != level || !allowed.test(cell))
                    return null;
            }
        int volume = interior.size() * HEIGHT;
        if (volume < InvasionBalance.POOL_MIN_VOLUME || volume > InvasionBalance.POOL_MAX_VOLUME)
            return null;

        Comparator<Block> fromMiddle = Comparator.comparingInt(block -> (block.x() - centerX) * (block.x() - centerX) + (block.z() - centerZ) * (block.z() - centerZ));
        var floor = new ArrayList<Block>();
        for (var cells : List.of(interior, wall))
            for (int i = 0; i < cells.size(); i++)
                floor.add(new Block(cells.getInt(i) % size, level, cells.getInt(i) / size));
        floor.sort(fromMiddle.thenComparingInt(Block::x).thenComparingInt(Block::z));
        var build = new ArrayList<>(floor);
        var fill = new ArrayList<Block>();
        for (int course = 1; course <= HEIGHT; course++)
        {
            var rim = new ArrayList<Block>();
            for (int i = 0; i < wall.size(); i++)
                rim.add(new Block(wall.getInt(i) % size, level + course, wall.getInt(i) / size));
            rim.sort(Comparator.<Block>comparingDouble(block -> Math.atan2(block.z() - centerZ, block.x() - centerX)).thenComparingInt(Block::x));
            build.addAll(rim);
            var acid = new ArrayList<Block>();
            for (int i = 0; i < interior.size(); i++)
                acid.add(new Block(interior.getInt(i) % size, level + course, interior.getInt(i) / size));
            acid.sort(fromMiddle.thenComparingInt(Block::x).thenComparingInt(Block::z));
            fill.addAll(acid);
        }
        return new Cyst(level, interior, wall, build, fill);
    }

    private static int nearest(IntList cells, int size, int x, int z)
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
