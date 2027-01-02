package net.voxelindustry.voidheart.common.content.conquest.haul;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class HaulClockTest
{
    @ParameterizedTest
    @ValueSource(ints = { 0, 7, 19 })
    void itRunsOnWithoutAStutterWhateverTickItIsToldOn(int late)
    {
        var clock = new HaulClock();
        var steps = new ArrayList<Double>();
        for (int tick = 0; tick < 600; tick++)
        {
            // Told late now and then, as a busy server does
            if (tick % 20 == (tick / 20 % 5 == 4 ? Math.min(19, late + 3) : late))
                clock.hear(tick / 20, 1);
            clock.tick(false, 1);
            if (clock.was() >= 1)
                steps.add(clock.now() - clock.was());
        }
        assertThat(clock.now()).isBetween(28D, 31.5);
        for (int step = 1; step < steps.size(); step++)
            assertThat(steps.get(step)).as("step %d", step).isBetween(0.02, 0.09);
    }

    @Test
    void oneFirstSeenMidwayStartsThere()
    {
        var clock = new HaulClock();
        assertThat(clock.begun()).isFalse();
        clock.hear(90, 1);
        assertThat(clock.at(0.5F)).isEqualTo(90);
        assertThat(clock.begun()).isTrue();
    }

    @Test
    void itStopsWhereItsChainsHold()
    {
        var clock = new HaulClock();
        clock.hear(40, 1);
        for (int tick = 0; tick < 100; tick++)
            clock.tick(true, 1);
        assertThat(clock.now()).isEqualTo(40);
    }

    @Test
    void leftUntoldItWaitsRatherThanRunAway()
    {
        var clock = new HaulClock();
        clock.hear(40, 1);
        for (int tick = 0; tick < 400; tick++)
            clock.tick(false, 1);
        assertThat(clock.now()).isBetween(41D, 43D);
    }

    @Test
    void broughtOnByHandItJumps()
    {
        var clock = new HaulClock();
        clock.hear(3, 1);
        clock.hear(150, 1);
        assertThat(clock.at(0)).isEqualTo(150);
    }
}
