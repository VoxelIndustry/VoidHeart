package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FoldReliefTest
{
    @Test
    void cellsSpanTheWholeReachAndStayInsideIt()
    {
        int radius = CradleBalance.RECORD_RADIUS;
        int first = FoldRelief.column(0, 0), last = FoldRelief.column(0, FoldRelief.CELLS - 1);
        assertThat(first).isGreaterThanOrEqualTo(-radius).isLessThan(-radius + 4);
        assertThat(last).isLessThanOrEqualTo(radius).isGreaterThan(radius - 4);
        assertThat(FoldRelief.column(100, 0)).isEqualTo(first + 100);
    }

    @Test
    void theDiscKeepsOnlyColumnsWithinTheReach()
    {
        var center = new BlockPos(10, 64, -10);
        int radius = CradleBalance.RECORD_RADIUS;
        assertThat(FoldRelief.inDisc(center, 10 + radius, -10)).isTrue();
        assertThat(FoldRelief.inDisc(center, 10 + radius, -10 + radius)).isFalse();
    }

    @Test
    void theLandRestsOnItsMedianHeightIgnoringEmptyCells()
    {
        int none = FoldRelief.NONE;
        assertThat(FoldRelief.surfaceOf(new int[]{ none, 70, 65, none, 66, 90, 65 }, 0)).isEqualTo(66);
        assertThat(FoldRelief.surfaceOf(new int[]{ none, none }, 42)).isEqualTo(42);
    }
}
