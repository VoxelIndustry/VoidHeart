package net.voxelindustry.voidheart.common.content.mycosis;

import it.unimi.dsi.fastutil.HashCommon;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How an ember carpet burns: a woken cell smoulders a moment, then burns a while and wakes the cells beside it, so the fire creeps through a patch one cell
 * per smoulder, slower than a player walks; burnt out, a cell lies as ash and grows back. Pure, so the block and its tests share one rule.
 */
public final class EmberCreep
{
    /** The smoke and crackle before a cell catches, the warning; it is also how long the fire takes to cross from one cell to the next. */
    public static final int SMOULDER_TICKS = 20;
    public static final int BURN_TICKS = 80;
    /** How long a burning cell sets alight whatever stands on it. */
    public static final int FIRE_SECONDS = 4;
    /** Burnt out, a cell grows back between these, about two minutes. */
    public static final int MIN_REGROW_TICKS = 2000;
    public static final int REGROW_SPREAD_TICKS = 800;
    /** A player's walking pace, in blocks a second, which the fire must never match. */
    public static final double WALKING_SPEED = 4.317;

    /** The cells a burning cell wakes: beside it on its own level, and a step up or down, where the floor rises or sags. */
    public static final List<int[]> NEIGHBOURS = List.of(
            new int[] { 1, 0, 0 }, new int[] { -1, 0, 0 }, new int[] { 0, 0, 1 }, new int[] { 0, 0, -1 },
            new int[] { 1, 1, 0 }, new int[] { -1, 1, 0 }, new int[] { 0, 1, 1 }, new int[] { 0, 1, -1 },
            new int[] { 1, -1, 0 }, new int[] { -1, -1, 0 }, new int[] { 0, -1, 1 }, new int[] { 0, -1, -1 });

    private EmberCreep()
    {
    }

    /** How fast the fire crosses a patch, in blocks a second. */
    public static double creepSpeed()
    {
        return 20.0 / SMOULDER_TICKS;
    }

    public static int regrowTicks(long position, long burntAt)
    {
        return MIN_REGROW_TICKS + (int) Math.floorMod(HashCommon.murmurHash3(position ^ burntAt), REGROW_SPREAD_TICKS);
    }

    /**
     * When each cell of a patch catches after the first is woken at tick 0: a cell catches as its smoulder ends, and wakes its neighbours as it does, so a
     * cell catches one smoulder later for every step from the first. Cells the fire can't reach are left out.
     *
     * @param cells each cell as x, y and z packed by {@link #pack}
     */
    public static Map<Long, Integer> catchTimes(Set<Long> cells, long first)
    {
        var times = new HashMap<Long, Integer>();
        if (!cells.contains(first))
            return times;
        var queue = new ArrayDeque<Long>();
        times.put(first, SMOULDER_TICKS);
        queue.add(first);
        while (!queue.isEmpty())
        {
            long cell = queue.poll();
            int x = unpackX(cell), y = unpackY(cell), z = unpackZ(cell);
            for (var step : NEIGHBOURS)
            {
                long next = pack(x + step[0], y + step[1], z + step[2]);
                if (cells.contains(next) && !times.containsKey(next))
                {
                    times.put(next, times.get(cell) + SMOULDER_TICKS);
                    queue.add(next);
                }
            }
        }
        return times;
    }

    public static long pack(int x, int y, int z)
    {
        return ((long) (x & 0x3FFFFF) << 42) | ((long) (y & 0xFFFFF) << 22) | (z & 0x3FFFFF);
    }

    public static int unpackX(long packed)
    {
        return (int) (packed << 0 >> 42);
    }

    public static int unpackY(long packed)
    {
        return (int) (packed << 22 >> 44);
    }

    public static int unpackZ(long packed)
    {
        return (int) (packed << 42 >> 42);
    }
}
