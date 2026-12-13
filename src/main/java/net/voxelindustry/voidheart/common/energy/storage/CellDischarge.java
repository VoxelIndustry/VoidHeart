package net.voxelindustry.voidheart.common.energy.storage;

import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;

/**
 * How a held rubrum cell gives to the field: as stored energy the grid draws on only once its sources fall short, so a cell never starves an Azurium
 * Spike or any other source. A Searing cell lets go in a burst instead, pushed into the field whether anything draws or not. Pure.
 */
public final class CellDischarge
{
    private CellDischarge()
    {
    }

    /**
     * What a cell may give the grid in a tick as stored energy: its rate while its socket lets it discharge, and nothing while it charges, idles or
     * bursts.
     */
    public static long rate(CrystalHabit habit, boolean powered, long charge, long rate)
    {
        if (habit == CrystalHabit.SEARING || CellHabits.way(habit, powered, charge) != CellHabits.Way.DISCHARGE)
            return 0;
        return Math.max(0, Math.min(rate, charge));
    }

    /**
     * Shares a draw between several cells as evenly as each one's room allows.
     *
     * @param room   what each cell may still give this tick
     * @param amount what is drawn
     * @return what each cell gives, never above its room, together at most amount
     */
    public static long[] split(long[] room, long amount)
    {
        var taken = new long[room.length];
        var left = Math.max(0, amount);
        while (left > 0)
        {
            int open = 0;
            for (int i = 0; i < room.length; i++)
                if (room[i] - taken[i] > 0)
                    open++;
            if (open == 0)
                break;

            long share = Math.max(1, left / open);
            for (int i = 0; i < room.length && left > 0; i++)
            {
                long give = Math.min(Math.min(share, room[i] - taken[i]), left);
                if (give <= 0)
                    continue;
                taken[i] += give;
                left -= give;
            }
        }
        return taken;
    }
}
