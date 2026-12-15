package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class KeepClockTest
{
    @Test
    void stagesFollowOneAnotherInOrder()
    {
        double previous = -1;
        for (var stage : KeepStage.values())
        {
            assertThat(stage.fromMinutes()).isGreaterThan(previous);
            previous = stage.fromMinutes();
            assertThat(KeepClock.stage(stage.fromMinutes())).isEqualTo(stage);
        }
        assertThat(KeepClock.stage(0)).isEqualTo(KeepStage.KEEP);
        assertThat(KeepClock.stage(KeepBalance.CITY_MINUTES - 0.01)).isEqualTo(KeepStage.ARMAMENT);
        assertThat(KeepClock.stage(10_000)).isEqualTo(KeepStage.HANGAR);
    }

    @Test
    void loadedRunsAtFullPace()
    {
        assertThat(KeepClock.advance(10, 5, true, 0)).isCloseTo(15, within(1e-9));
    }

    @Test
    void unloadedRunsSlowerButStillRuns()
    {
        double unloaded = KeepClock.advance(10, 8, false, 0);

        assertThat(unloaded).isGreaterThan(10).isLessThan(18);
        assertThat(unloaded).isCloseTo(10 + 8 * KeepBalance.UNLOADED_PACE, within(1e-9));
    }

    @Test
    void outpostsQuickenTheClock()
    {
        assertThat(KeepClock.advance(0, 10, true, 3)).isCloseTo(10 * (1 + 3 * KeepBalance.OUTPOST_QUICKENING), within(1e-9));
        assertThat(KeepClock.advance(0, 10, true, 3)).isGreaterThan(KeepClock.advance(0, 10, true, 0));
    }

    @Test
    void noTimeChangesNothing()
    {
        assertThat(KeepClock.advance(12, 0, true, 2)).isEqualTo(12);
        assertThat(KeepClock.advance(12, -3, true, 2)).isEqualTo(12);
    }

    @Test
    void theHangarStandsAboutWhereTheFleshHarvestDoes()
    {
        // Ruled: the hangar and outposts at about 3.5 to 4 hours loaded
        assertThat(KeepBalance.HANGAR_MINUTES).isBetween(210D, 240D);
        assertThat(KeepBalance.CITY_MINUTES).isCloseTo(120, within(1e-9));
    }
}
