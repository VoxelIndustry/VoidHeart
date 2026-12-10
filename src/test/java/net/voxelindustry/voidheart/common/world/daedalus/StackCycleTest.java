package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class StackCycleTest
{
    @Test
    void aCycle_restsThenWarnsAboutASecond_thenRolls_aBlockEveryFewTicks()
    {
        for (int lead = 0; lead < 40; lead++)
        {
            var cycle = new StackCycle(StackCycle.seed(lead * 7, 2, -lead * 3));
            assertThat(cycle.period()).isBetween(StackCycle.REST_MIN + StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS,
                    StackCycle.REST_MAX + StackCycle.WARN_TICKS + StackCycle.ROLL_TICKS);
            long warn = cycle.shiftTo(0, StackCycle.Phase.WARN);
            assertThat(cycle.phase(warn)).isEqualTo(StackCycle.Phase.WARN);
            assertThat(cycle.phase(warn - 1)).isEqualTo(StackCycle.Phase.REST);
            assertThat(cycle.warning(warn)).isZero();
            assertThat(cycle.stepsDue(warn)).isZero();
            long roll = warn + StackCycle.WARN_TICKS;
            assertThat(cycle.phase(roll - 1)).isEqualTo(StackCycle.Phase.WARN);
            assertThat(cycle.phase(roll)).isEqualTo(StackCycle.Phase.ROLL);
            assertThat(cycle.cycle(roll)).isEqualTo(cycle.cycle(warn));
            for (int step = 0; step < DaedalusStacks.AISLE; step++)
            {
                assertThat(cycle.stepsDue(roll + (long) step * StackCycle.STEP_TICKS)).isEqualTo(step + 1);
                assertThat(cycle.stepsDue(roll + (long) (step + 1) * StackCycle.STEP_TICKS - 1)).isEqualTo(step + 1);
            }
            long rest = roll + StackCycle.ROLL_TICKS;
            assertThat(cycle.phase(rest)).isEqualTo(StackCycle.Phase.REST);
            assertThat(cycle.cycle(rest)).isEqualTo(cycle.cycle(warn) + 1);
            assertThat(cycle.stepsDue(rest)).isZero();
        }
    }

    @Test
    void theNextAisle_isAnotherNearby_neverAtAnEdge_andHangsOnTheCycle()
    {
        var cycle = new StackCycle(StackCycle.seed(5, 10, 15));
        for (int carriages = 3; carriages <= 17; carriages++)
        {
            for (int from = 1; from < carriages; from++)
            {
                var seen = new HashSet<Integer>();
                for (long index = 0; index < 400; index++)
                {
                    int next = cycle.next(index, from, carriages);
                    assertThat(next).isNotEqualTo(from).isBetween(1, carriages - 1);
                    assertThat(Math.abs(next - from)).isLessThanOrEqualTo(StackCycle.MAX_ROLL);
                    assertThat(cycle.next(index, from, carriages)).isEqualTo(next);
                    seen.add(next);
                }
                int choices = Math.min(carriages - 1, from + StackCycle.MAX_ROLL) - Math.max(1, from - StackCycle.MAX_ROLL);
                assertThat(seen).hasSize(choices);
            }
        }
    }

    @Test
    void twoBays_keepTheirOwnClocks()
    {
        var periods = new HashSet<Integer>();
        for (int lead = 0; lead < 30; lead++)
            periods.add(new StackCycle(StackCycle.seed(lead, 2, 0)).period());
        assertThat(periods.size()).isGreaterThan(10);
    }
}
