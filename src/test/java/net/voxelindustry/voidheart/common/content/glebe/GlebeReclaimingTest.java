package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GlebeReclaimingTest
{
    @Test
    void columnsWaitForABudgetThatHoldsThemWhole()
    {
        var waiting = new LongLinkedOpenHashSet(new long[] { 7, 3, 9, 1, 5, 8 });
        var taken = new java.util.ArrayList<Long>();
        // The second finds no flesh and costs nothing
        GlebeReclaiming.drain(waiting, 3 * GlebeReclaiming.COLUMN + 1, cell ->
        {
            taken.add(cell);
            return cell == 3 ? 0 : GlebeReclaiming.COLUMN;
        });
        assertThat(taken).containsExactly(7L, 3L, 9L, 1L);
        assertThat(waiting).containsExactly(5L, 8L);

        GlebeReclaiming.drain(waiting, GlebeReclaiming.COLUMN - 1, cell -> GlebeReclaiming.COLUMN);
        assertThat(waiting).as("a budget too small for a column").containsExactly(5L, 8L);
        assertThat(GlebeBalance.CHANGES_PER_TICK).isGreaterThanOrEqualTo(GlebeReclaiming.COLUMN);
    }
}
