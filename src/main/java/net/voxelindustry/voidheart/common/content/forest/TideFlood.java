package net.voxelindustry.voidheart.common.content.forest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where a pool's tide reaches, worked out the same way by the dungeon's plan, which clears the ground for it, and by the spring in the world, which floods
 * it: the pool's surface found from its spring, then ring after ring of open cells level with the pool's sheet, each over solid ground, so the flood
 * never hangs over a drop or runs off a ledge.
 */
public final class TideFlood
{
    /** A pool bigger than this is cut short, which only happens to the oddest of shapes. */
    public static final int MOST_SURFACE = 256;
    /** How far up from its spring a pool's surface may lie. */
    public static final int MOST_DEPTH = 6;
    /** How far across from its spring, in x or z, a pool's surface is flooded from; a pool any wider is cut short there. */
    public static final int SPRING_REACH = 16;

    /**
     * The part of a pool's surface its spring at this x and z floods from, the same in the plan and the world.
     */
    public static List<int[]> nearSpring(List<int[]> surface, int x, int z)
    {
        return surface.stream().filter(cell -> Math.abs(cell[0] - x) <= SPRING_REACH && Math.abs(cell[2] - z) <= SPRING_REACH).toList();
    }

    public interface Cells
    {
        boolean test(int x, int y, int z);
    }

    private TideFlood()
    {
    }

    /**
     * The top layer of the pool over a spring at x, y, z: its water cells with no water over them, joined side by side, at a corner or across a
     * stepping stone a walkway set in it, or empty if the spring has no water over it.
     */
    public static List<int[]> surface(Cells fluid, int x, int y, int z)
    {
        int top = y + 1;
        if (!fluid.test(x, top, z))
            return List.of();
        while (top < y + MOST_DEPTH && fluid.test(x, top + 1, z))
            top++;
        if (fluid.test(x, top + 1, z))
            return List.of();

        var found = new ArrayList<int[]>();
        var seen = new HashSet<Long>();
        var queue = new ArrayList<int[]>();
        queue.add(new int[] { x, top, z });
        seen.add(key(x, z));
        for (int i = 0; i < queue.size() && found.size() < MOST_SURFACE; i++)
        {
            var cell = queue.get(i);
            // A stepping stone set in the pool's top layer is crossed, but not part of its surface
            if (fluid.test(cell[0], top, cell[2]))
                found.add(cell);
            for (int[] step : AROUND)
            {
                int nx = cell[0] + step[0], nz = cell[2] + step[1];
                boolean open = fluid.test(nx, top, nz) && !fluid.test(nx, top + 1, nz);
                boolean stone = !fluid.test(nx, top, nz) && fluid.test(nx, top - 1, nz) && fluid.test(cell[0], top, cell[2]);
                if ((open || stone) && seen.add(key(nx, nz)))
                    queue.add(new int[] { nx, top, nz });
            }
        }
        return found;
    }

    /**
     * The rings a pool floods, ring 0 the open cells right over its surface and each next ring the open cells beside the last over solid ground, up to
     * reach rings out.
     *
     * @param open   a cell the flood may fill
     * @param ground a cell the flood may lie on
     */
    public static List<List<int[]>> rings(List<int[]> surface, Cells open, Cells ground, int reach)
    {
        var rings = new ArrayList<List<int[]>>();
        var seen = new HashSet<Long>();
        var first = new ArrayList<int[]>();
        for (var cell : surface)
        {
            seen.add(key(cell[0], cell[2]));
            if (open.test(cell[0], cell[1] + 1, cell[2]))
                first.add(new int[] { cell[0], cell[1] + 1, cell[2] });
        }
        rings.add(first);
        var frontier = first;
        for (int ring = 1; ring <= reach && !frontier.isEmpty(); ring++)
        {
            var next = new ArrayList<int[]>();
            for (var cell : frontier)
            {
                for (int[] step : STEPS)
                {
                    int nx = cell[0] + step[0], nz = cell[2] + step[1];
                    if (seen.contains(key(nx, nz)) || !open.test(nx, cell[1], nz) || !ground.test(nx, cell[1] - 1, nz))
                        continue;
                    seen.add(key(nx, nz));
                    next.add(new int[] { nx, cell[1], nz });
                }
            }
            rings.add(next);
            frontier = next;
        }
        while (rings.size() <= reach)
            rings.add(List.of());
        return rings;
    }

    public static Set<Long> keys(List<List<int[]>> rings)
    {
        var keys = new HashSet<Long>();
        for (var ring : rings)
        {
            for (var cell : ring)
                keys.add(key(cell[0], cell[2]));
        }
        return keys;
    }

    static long key(int x, int z)
    {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    /** A pool's water may touch only at corners where the ground has warped through it, and is one pool all the same. */
    private static final int[][] AROUND = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };
}
