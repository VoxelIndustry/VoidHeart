package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.ALARM_TICKS;
import static org.assertj.core.api.Assertions.assertThat;

class MessAlarmTest
{
    @Test
    void wakesItOnlyOnceTheChartWasTroddenThroughout()
    {
        int count = 0;
        for (int tick = 0; tick < ALARM_TICKS - 1; tick++)
            count = MessAlarm.next(count, true);
        assertThat(MessAlarm.isOver(count)).isFalse();
        assertThat(MessAlarm.isOver(MessAlarm.next(count, true))).isTrue();
    }

    @Test
    void runsBackToNothingOnceTheChartIsLeft()
    {
        int count = ALARM_TICKS - 1;
        for (int tick = 0; tick < ALARM_TICKS; tick++)
            count = MessAlarm.next(count, false);
        assertThat(count).isZero();
        assertThat(MessAlarm.grilleSteps(count)).isZero();
    }

    /** The first grilles show at once, each step follows the one before, and the last only drops as it wakes, so there is a way out until then. */
    @Test
    void bringsTheGrillesDownAStepAtATimeAndShutsAtTheEnd()
    {
        assertThat(MessAlarm.grilleSteps(1)).isEqualTo(1);
        for (int count = 1; count < ALARM_TICKS; count++)
        {
            assertThat(MessAlarm.grilleSteps(count + 1) - MessAlarm.grilleSteps(count)).isBetween(0, 1);
            assertThat(MessAlarm.grilleSteps(count)).isLessThan(AtelierPlan.GRILLE_STEPS);
        }
        assertThat(MessAlarm.grilleSteps(ALARM_TICKS)).isEqualTo(AtelierPlan.GRILLE_STEPS);
    }

    @Test
    void tollsFromTheStartAndQuickensTowardsTheEnd()
    {
        assertThat(MessAlarm.tolls(0)).isFalse();
        assertThat(MessAlarm.tolls(1)).isTrue();
        int early = 0, late = 0;
        for (int count = 1; count <= 40; count++)
            early += MessAlarm.tolls(count) ? 1 : 0;
        for (int count = ALARM_TICKS - 39; count <= ALARM_TICKS; count++)
            late += MessAlarm.tolls(count) ? 1 : 0;
        assertThat(late).isGreaterThan(early);
    }
}
