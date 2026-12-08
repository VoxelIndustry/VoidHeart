package net.voxelindustry.voidheart.common.content.geode;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * How a Geode Reliquary's resonant crystal goes off. A struck crystal shatters into a burst of shards and sets off every resonant crystal within
 * {@link #REACH} of it {@link #DELAY_TICKS} later, so a dense cluster goes off in a chain while a lone point only breaks itself. Each crystal shatters
 * once. Pure, so the chain can be worked out and tested without a world; the blocks follow the same rule with scheduled ticks.
 */
public final class ResonanceChain
{
    /** How far a shattering sets off the next crystal, in blocks between their centres. */
    public static final int REACH = 3;
    public static final int DELAY_TICKS = 4;
    /** How far a burst's shards cut, and how deep. */
    public static final double BURST_RADIUS = 2;
    public static final float BURST_DAMAGE = 5;
    /** A blow landed, or an explosion, this close to a crystal is loud enough to shatter it. */
    public static final int DISTURB_RADIUS = 4;

    private ResonanceChain()
    {
    }

    public static boolean inReach(int dx, int dy, int dz)
    {
        return dx * dx + dy * dy + dz * dz <= REACH * REACH;
    }

    public static boolean disturbs(double dx, double dy, double dz)
    {
        return dx * dx + dy * dy + dz * dz <= DISTURB_RADIUS * DISTURB_RADIUS;
    }

    /**
     * When each crystal shatters once the first is struck, in ticks after the strike, for every crystal the chain reaches. Crystals are packed
     * positions as {@link #pack} makes them.
     */
    public static Map<Long, Integer> spread(Set<Long> crystals, long first)
    {
        var when = new HashMap<Long, Integer>();
        if (!crystals.contains(first))
            return when;

        when.put(first, 0);
        var queue = new ArrayDeque<Long>();
        queue.add(first);
        while (!queue.isEmpty())
        {
            long at = queue.poll();
            int time = when.get(at);
            for (long other : crystals)
            {
                if (when.containsKey(other) || !inReach(x(other) - x(at), y(other) - y(at), z(other) - z(at)))
                    continue;
                when.put(other, time + DELAY_TICKS);
                queue.add(other);
            }
        }
        return when;
    }

    private static final int BITS = 21;
    private static final long MASK = (1L << BITS) - 1;
    private static final int OFFSET = 1 << (BITS - 1);

    public static long pack(int x, int y, int z)
    {
        return ((long) (x + OFFSET) & MASK) << (BITS * 2) | ((long) (y + OFFSET) & MASK) << BITS | ((long) (z + OFFSET) & MASK);
    }

    public static int x(long packed)
    {
        return (int) ((packed >>> (BITS * 2)) & MASK) - OFFSET;
    }

    public static int y(long packed)
    {
        return (int) ((packed >>> BITS) & MASK) - OFFSET;
    }

    public static int z(long packed)
    {
        return (int) (packed & MASK) - OFFSET;
    }
}
