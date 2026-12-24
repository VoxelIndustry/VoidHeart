package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StaffFormsTest
{
    @Test
    void everyFormStartsAndEndsAsTheStaffIsCarried()
    {
        for (var aim : new StaffForms.Aim[] { StaffForms.reap(0), StaffForms.reap(REAP_WINDUP + REAP_TICKS + REAP_REST), StaffForms.line(0), StaffForms.line(LINE_WINDUP + LINE_TICKS + LINE_REST) })
        {
            assertThat(aim.round()).isCloseTo(StaffForms.CARRIED.round(), within(1e-6));
            assertThat(aim.up()).isCloseTo(StaffForms.CARRIED.up(), within(1e-6));
        }
    }

    @Test
    void theSweepGoesOverEverybodyBeforeItOnceFromRightToLeft()
    {
        int last = 0;
        for (int round = 110; round >= -110; round -= 5)
        {
            int first = 0;
            for (int tick = 0; tick <= REAP_WINDUP + REAP_TICKS + REAP_REST && first == 0; tick++)
                first = StaffForms.reaps(tick, round) ? tick : 0;
            assertThat(first).as("somebody %d degrees round", round).isBetween(REAP_WINDUP + 1, REAP_WINDUP + REAP_TICKS);
            assertThat(first).isGreaterThanOrEqualTo(last);
            last = first;
        }
    }

    @Test
    void nobodyBehindItIsReaped()
    {
        for (int tick = 0; tick <= REAP_WINDUP + REAP_TICKS + REAP_REST; tick++)
            assertThat(StaffForms.reaps(tick, 170) || StaffForms.reaps(tick, -170)).isFalse();
    }

    @Test
    void theStaffIsDownAsItsLineStarts()
    {
        assertThat(StaffForms.line(LINE_WINDUP).up()).isLessThan(0);
        assertThat(StaffForms.line(LINE_WINDUP - 4).up()).isGreaterThan(130);
    }
}
