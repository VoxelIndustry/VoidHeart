package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GlebeScheduleTest
{
    @Test
    void aPlantingStepsOnceEachInterval()
    {
        var schedule = new GlebeSchedule();
        schedule.add(7, 0);
        assertThat(schedule.take(GlebeBalance.STEP_TICKS - 1, planting -> 1)).isEmpty();
        assertThat(schedule.take(GlebeBalance.STEP_TICKS, planting -> 1)).containsExactly(7);
        assertThat(schedule.take(GlebeBalance.STEP_TICKS + 1, planting -> 1)).isEmpty();
        assertThat(schedule.take(2L * GlebeBalance.STEP_TICKS, planting -> 1)).containsExactly(7);
    }

    @Test
    void plantingsPastTheBudgetWaitTheirTurn()
    {
        var schedule = new GlebeSchedule();
        for (int planting = 0; planting < 10; planting++)
            schedule.add(planting, 0);
        long tick = GlebeBalance.STEP_TICKS;
        var first = schedule.take(tick, planting -> 100);
        assertThat(first).containsExactly(0, 1, 2, 3, 4);
        var second = schedule.take(tick + 1, planting -> 100);
        assertThat(second).containsExactly(5, 6, 7, 8, 9);
    }

    @Test
    void aPlantingCostingMoreThanTheBudgetStillSteps()
    {
        var schedule = new GlebeSchedule();
        schedule.add(1, 0);
        schedule.add(2, 0);
        var taken = schedule.take(GlebeBalance.STEP_TICKS, planting -> GlebeBalance.CHECKS_PER_TICK * 2);
        assertThat(taken).containsExactly(1);
        assertThat(schedule.take(GlebeBalance.STEP_TICKS + 1, planting -> GlebeBalance.CHECKS_PER_TICK * 2)).containsExactly(2);
    }
}
