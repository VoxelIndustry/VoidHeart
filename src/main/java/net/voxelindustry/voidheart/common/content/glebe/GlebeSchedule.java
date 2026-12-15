package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.function.IntUnaryOperator;

/**
 * When each planting steps, sharing one budget of cell checks per tick across every glebe. A planting is due {@link GlebeBalance#STEP_TICKS} after its last
 * step; the most overdue go first, and those the budget can't reach wait for a later tick, so every glebe grows a little slower rather than the server
 * lagging. A planting costing more than the whole budget still steps when it's first in line.
 */
public final class GlebeSchedule
{
    private final Int2LongLinkedOpenHashMap due = new Int2LongLinkedOpenHashMap();

    /** Starts counting a planting, its first step one interval from now. */
    public void add(int planting, long tick)
    {
        due.putIfAbsent(planting, tick + GlebeBalance.STEP_TICKS);
    }

    public void remove(int planting)
    {
        due.remove(planting);
    }

    public boolean contains(int planting)
    {
        return due.containsKey(planting);
    }

    public int size()
    {
        return due.size();
    }

    /**
     * The plantings to step this tick, most overdue first, each rescheduled one interval on.
     *
     * @param cost cell checks a planting's step will take
     */
    public int[] take(long tick, IntUnaryOperator cost)
    {
        var ready = new IntArrayList();
        for (var entry : due.int2LongEntrySet())
        {
            if (entry.getLongValue() <= tick)
                ready.add(entry.getIntKey());
        }
        ready.sort((a, b) ->
        {
            int byDue = Long.compare(due.get(a), due.get(b));
            return byDue != 0 ? byDue : Integer.compare(a, b);
        });

        var taken = new IntArrayList();
        int spent = 0;
        for (int planting : ready)
        {
            int checks = cost.applyAsInt(planting);
            if (!taken.isEmpty() && spent + checks > GlebeBalance.CHECKS_PER_TICK)
                break;
            spent += checks;
            taken.add(planting);
            due.put(planting, tick + GlebeBalance.STEP_TICKS);
        }
        return taken.toIntArray();
    }
}
