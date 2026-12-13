package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TentacleDescentTest
{
    @Test
    void nothingBeforeItBegins()
    {
        assertThat(TentacleDescent.at(-1).phase()).isEqualTo(TentacleDescent.Phase.NONE);
        assertThat(TentacleDescent.at(Double.NaN).phase()).isEqualTo(TentacleDescent.Phase.NONE);
        assertThat(TentacleDescent.docked(-1)).isFalse();
    }

    @Test
    void itLowersFastThenSlowsNeverPassingTheSearch()
    {
        float last = -1;
        float firstMinute = TentacleDescent.at(1200).reached();
        float lastMinute = TentacleDescent.at(TentacleDescent.LOWER_TICKS - 1).reached() - TentacleDescent.at(TentacleDescent.LOWER_TICKS - 1201).reached();
        assertThat(firstMinute).isGreaterThan(lastMinute * 5);
        for (int tick = 0; tick < TentacleDescent.LOWER_TICKS; tick += 20)
        {
            var moment = TentacleDescent.at(tick);
            assertThat(moment.phase()).isEqualTo(TentacleDescent.Phase.LOWERING);
            assertThat(moment.reached()).isGreaterThanOrEqualTo(last).isLessThanOrEqualTo(1 - TentacleDescent.SEARCH_SHORT);
            last = moment.reached();
        }
    }

    @Test
    void itSearchesThenPlungesHomeAndDocks()
    {
        var search = TentacleDescent.at(TentacleDescent.LOWER_TICKS + 10);
        assertThat(search.phase()).isEqualTo(TentacleDescent.Phase.SEARCHING);
        assertThat(search.reached()).isCloseTo(1 - TentacleDescent.SEARCH_SHORT, within(1e-5F));
        var plunge = TentacleDescent.at(TentacleDescent.LOWER_TICKS + TentacleDescent.SEARCH_TICKS + TentacleDescent.DOCK_TICKS / 2D);
        assertThat(plunge.phase()).isEqualTo(TentacleDescent.Phase.DOCKING);
        assertThat(plunge.reached()).isBetween(1 - TentacleDescent.SEARCH_SHORT, 1F);
        var docked = TentacleDescent.at(TentacleDescent.TOTAL_TICKS + 5);
        assertThat(docked.phase()).isEqualTo(TentacleDescent.Phase.DOCKED);
        assertThat(docked.reached()).isEqualTo(1);
        assertThat(docked.within()).isCloseTo(5, within(1e-4F));
        assertThat(TentacleDescent.docked(TentacleDescent.TOTAL_TICKS)).isTrue();
        assertThat(TentacleDescent.docked(TentacleDescent.TOTAL_TICKS - 1)).isFalse();
    }

    @Test
    void itTakesAboutFiveAndAHalfMinutes()
    {
        assertThat(TentacleDescent.TOTAL_TICKS / 20 / 60D).isBetween(5D, 6D);
    }

    @Test
    void swallowsRunUpOnABeat()
    {
        assertThat(TentacleDescent.swallow(0)).isZero();
        assertThat(TentacleDescent.swallow(TentacleDescent.SWALLOW_RISE / 2D)).isCloseTo(0.5F, within(1e-5F));
        assertThat(TentacleDescent.swallow(TentacleDescent.SWALLOW_RISE + 1)).isNegative();
        assertThat(TentacleDescent.swallow(TentacleDescent.SWALLOW_TICKS)).isZero();
        assertThat(TentacleDescent.swallow(-3)).isNegative();
    }
}
