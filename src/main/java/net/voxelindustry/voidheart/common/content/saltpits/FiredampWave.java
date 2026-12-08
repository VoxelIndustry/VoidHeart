package net.voxelindustry.voidheart.common.content.saltpits;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How lit firedamp burns through its pocket: a front runs out from the spark at {@link #SPEED}, one cell to the next, and each cell burns for
 * {@link #BAND} blocks behind it. The pocket burns once, then is spent. Cells are given as x, y, z.
 */
public final class FiredampWave
{
    /** Blocks a tick: two a second, so a pocket of 12 burns over about six seconds. */
    public static final double SPEED = 0.1;
    /** How far behind the front a cell still burns. */
    public static final double BAND = 1.5;
    public static final int UNREACHED = Integer.MAX_VALUE;

    private static final int[][] SIDES = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    private FiredampWave()
    {
    }

    /**
     * Steps from the spark to each cell through the pocket, face to face. A cell cut off from the spark is never reached.
     */
    public static int[] distances(List<int[]> cells, int origin)
    {
        Map<Long, Integer> index = new HashMap<>();
        for (int i = 0; i < cells.size(); i++)
            index.put(key(cells.get(i)), i);

        int[] distance = new int[cells.size()];
        Arrays.fill(distance, UNREACHED);
        if (origin < 0 || origin >= cells.size())
            return distance;

        distance[origin] = 0;
        var queue = new ArrayDeque<Integer>();
        queue.add(origin);
        while (!queue.isEmpty())
        {
            int current = queue.poll();
            int[] cell = cells.get(current);
            for (int[] side : SIDES)
            {
                var next = index.get(key(cell[0] + side[0], cell[1] + side[1], cell[2] + side[2]));
                if (next != null && distance[next] == UNREACHED)
                {
                    distance[next] = distance[current] + 1;
                    queue.add(next);
                }
            }
        }
        return distance;
    }

    /** The cell nearest to a point, where a spark lights the pocket. */
    public static int nearest(List<int[]> cells, double x, double y, double z)
    {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < cells.size(); i++)
        {
            int[] cell = cells.get(i);
            double dx = cell[0] + 0.5 - x;
            double dy = cell[1] + 0.5 - y;
            double dz = cell[2] + 0.5 - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    public static double front(double ticks)
    {
        return ticks * SPEED;
    }

    public static boolean burning(int distance, double ticks)
    {
        if (distance == UNREACHED)
            return false;
        double front = front(ticks);
        return distance <= front && distance > front - BAND;
    }

    /** Whether the front has passed every cell, and the last of them stopped burning. */
    public static boolean burntOut(int[] distances, double ticks)
    {
        int farthest = 0;
        for (int distance : distances)
        {
            if (distance != UNREACHED)
                farthest = Math.max(farthest, distance);
        }
        return front(ticks) - BAND >= farthest;
    }

    private static long key(int[] cell)
    {
        return key(cell[0], cell[1], cell[2]);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (long) y & 0xFFF;
    }
}
