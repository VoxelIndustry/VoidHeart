package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;

/**
 * Walks the halls the way a player would without jumping: two blocks of headroom over solid ground, one step up only onto a stair, and drops of a block. Keeps how many steps each place took.
 */
final class PalatineWalker
{
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    private static final int MAX_DROP = 1;

    private final PalatineRegion region;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;
    private final Long2IntOpenHashMap steps = new Long2IntOpenHashMap();

    PalatineWalker(PalatineRegion region, int minX, int minZ, int maxX, int maxZ)
    {
        this.region = region;
        this.minX = minX;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxZ = maxZ;
        steps.defaultReturnValue(-1);
    }

    static long key(int x, int y, int z)
    {
        return ((long) (x + (1 << 25)) << 38) | ((long) (z + (1 << 25)) << 12) | (y - Palatine.MIN_Y);
    }

    private boolean inside(int x, int z)
    {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    PalatineWalker walkFrom(int x, int y, int z)
    {
        if (!region.canStand(x, y, z))
            throw new IllegalArgumentException("Cannot stand at " + x + " " + y + " " + z + " on " + region.get(x, y - 1, z));
        var queue = new LongArrayFIFOQueue();
        steps.put(key(x, y, z), 0);
        queue.enqueue(key(x, y, z));
        queue.enqueue(0);
        int[] at = new int[3];
        while (!queue.isEmpty())
        {
            long here = queue.dequeueLong();
            int distance = (int) queue.dequeueLong();
            unpack(here, at);
            for (int[] side : SIDES)
            {
                int nx = at[0] + side[0];
                int nz = at[2] + side[1];
                if (!inside(nx, nz))
                    continue;
                int ny = next(at[0], at[1], at[2], nx, nz);
                if (ny == Integer.MIN_VALUE)
                    continue;
                long there = key(nx, ny, nz);
                if (steps.containsKey(there))
                    continue;
                steps.put(there, distance + 1);
                queue.enqueue(there);
                queue.enqueue(distance + 1);
            }
        }
        return this;
    }

    private int next(int x, int y, int z, int nx, int nz)
    {
        if (region.canStand(nx, y, nz))
            return y;
        if (region.get(nx, y, nz).isStair() && region.canStand(nx, y + 1, nz) && region.isAir(x, y + 2, z))
            return y + 1;
        for (int drop = 1; drop <= MAX_DROP; drop++)
        {
            if (!region.isAir(nx, y - drop + 1, nz))
                break;
            if (region.canStand(nx, y - drop, nz))
                return y - drop;
        }
        return Integer.MIN_VALUE;
    }

    private static void unpack(long key, int[] into)
    {
        into[0] = (int) (key >>> 38) - (1 << 25);
        into[2] = (int) ((key >>> 12) & ((1L << 26) - 1)) - (1 << 25);
        into[1] = (int) (key & 0xFFF) + Palatine.MIN_Y;
    }

    boolean reached(int x, int y, int z)
    {
        return steps.containsKey(key(x, y, z));
    }

    /** Steps taken to reach this place, or -1 if it never was. */
    int steps(int x, int y, int z)
    {
        return steps.get(key(x, y, z));
    }

    int size()
    {
        return steps.size();
    }
}
