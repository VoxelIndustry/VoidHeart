package net.voxelindustry.voidheart.common.content.underway;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where a burst main's steam goes: a slab of the room before it, a few blocks deep along the main, spreading from the main through every open cell it can reach without leaving the slab. Cells are
 * given in the main's own frame: {@code along} it from the burst, {@code out} from its wall into the room, and {@code up} from its height.
 */
public final class SteamSlab
{
    /** Whether steam can fill a cell, in the main's frame. */
    @FunctionalInterface
    public interface Open
    {
        boolean test(int along, int out, int up);
    }

    private static final int[][] STEPS = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };

    private SteamSlab()
    {
    }

    /**
     * @param depth how many blocks along the main the slab is, the burst in the middle of them
     * @param reach how far into the room it may spread
     * @param drop  how far below the main
     * @param rise  how far above it
     * @return the cells the steam fills, the burst's own first
     */
    public static List<int[]> fill(Open open, int depth, int reach, int drop, int rise)
    {
        int half = (depth - 1) / 2;
        var cells = new ArrayList<int[]>();
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        // The burst is the main's own place, whatever its pipe leaves of it
        visit(new int[] { 0, 0, 0 }, seen, queue);
        while (!queue.isEmpty())
        {
            var cell = queue.poll();
            cells.add(cell);
            for (var step : STEPS)
            {
                int along = cell[0] + step[0];
                int out = cell[1] + step[1];
                int up = cell[2] + step[2];
                if (Math.abs(along) > half || out < 0 || out > reach || up < -drop || up > rise || !open.test(along, out, up))
                    continue;
                visit(new int[] { along, out, up }, seen, queue);
            }
        }
        return cells;
    }

    private static void visit(int[] cell, Set<Long> seen, ArrayDeque<int[]> queue)
    {
        if (seen.add(((long) cell[0] & 0xFFFF) << 32 | ((long) cell[1] & 0xFFFF) << 16 | (long) cell[2] & 0xFFFF))
            queue.add(cell);
    }
}
