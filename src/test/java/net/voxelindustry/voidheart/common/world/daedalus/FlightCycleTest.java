package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FlightCycleTest
{
    @Test
    void eachCycleRests_thenWarns_thenSwings_forTheirSetLengths()
    {
        for (int index = 0; index < 50; index++)
        {
            var cycle = new FlightCycle(FlightCycle.seed(index * 37, 40 + index, -index * 11));
            int rest = 0, warn = 0, swing = 0;
            long start = 1000L * index;
            long first = cycle.cycle(start) + 1;
            long from = start;
            while (cycle.cycle(from) < first)
                from++;
            for (long t = from; cycle.cycle(t) == first; t++)
            {
                switch (cycle.phase(t))
                {
                    case REST -> rest++;
                    case WARN -> warn++;
                    case SWING -> swing++;
                }
            }
            assertThat(rest).isBetween(FlightCycle.REST_MIN, FlightCycle.REST_MAX);
            assertThat(warn).isEqualTo(FlightCycle.WARN_TICKS);
            assertThat(swing).isEqualTo(FlightCycle.SWING_TICKS);
            assertThat(rest + warn + swing).isEqualTo(cycle.period());
            // Phases come in order: never a warning after the swing in one cycle
            assertThat(cycle.phase(from)).isEqualTo(FlightCycle.Phase.REST);
            assertThat(cycle.phase(from + cycle.period() - 1)).isEqualTo(FlightCycle.Phase.SWING);
        }
    }

    @Test
    void shiftingTheClockStartsAPhaseNow()
    {
        var cycle = new FlightCycle(FlightCycle.seed(5, 9, 13));
        for (long t = 0; t < 600; t += 37)
        {
            for (var phase : FlightCycle.Phase.values())
            {
                long shifted = t + cycle.shiftTo(t, phase);
                assertThat(cycle.phase(shifted)).isEqualTo(phase);
                assertThat(phase == FlightCycle.Phase.REST || cycle.phase(shifted - 1) != phase).isTrue();
            }
        }
        assertThat(cycle.warning(t(cycle, FlightCycle.Phase.WARN))).isZero();
    }

    private static long t(FlightCycle cycle, FlightCycle.Phase phase)
    {
        return cycle.shiftTo(0, phase);
    }

    @Test
    void theSwingStartsAndStopsSlowly()
    {
        assertThat(FlightCycle.swung(0)).isZero();
        assertThat(FlightCycle.swung(1)).isEqualTo(1);
        assertThat(FlightCycle.swung(0.5F)).isEqualTo(0.5F);
        assertThat(FlightCycle.swung(-1)).isZero();
        assertThat(FlightCycle.swung(2)).isEqualTo(1);
        float last = 0;
        for (int step = 1; step <= 20; step++)
        {
            float now = FlightCycle.swung(step / 20F);
            assertThat(now).isGreaterThan(last);
            last = now;
        }
        assertThat(FlightCycle.swung(0.1F)).isLessThan(0.1F);
    }

    @Test
    void aSwingIsDrawnWhereItHasGotTo_byTheClockItLandsBy()
    {
        var cycle = new FlightCycle(FlightCycle.seed(4, 30, -12));
        long start = 0;
        while (cycle.phase(start) != FlightCycle.Phase.SWING)
            start++;
        long swingCycle = cycle.cycle(start);
        assertThat(cycle.swingProgress(start, 0, swingCycle)).isZero();
        assertThat(cycle.swingProgress(start + FlightCycle.SWING_TICKS / 2, 0, swingCycle)).as("come upon halfway").isEqualTo(0.5F);
        assertThat(cycle.swingProgress(start - 3, 0, swingCycle)).as("a clock trailing the swing").isZero();
        assertThat(cycle.swingProgress(start + FlightCycle.SWING_TICKS, 0, swingCycle)).as("past it, in the next cycle").isEqualTo(1);
    }
}
