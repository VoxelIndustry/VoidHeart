package net.voxelindustry.voidheart.common.invasion;

import net.voxelindustry.voidheart.common.energy.FoundationBalance;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class BreachGrowthTest
{
    @Test
    void nothingBreaksBelowBreached()
    {
        assertThat(BreachRoll.perMinute(0)).isZero();
        assertThat(BreachRoll.perMinute(FoundationBalance.BREACHED_FROM - 0.1F)).isZero();
        assertThat(BreachRoll.perMinute(FoundationBalance.BREACHED_FROM)).isZero();
        assertThat(BreachRoll.chance(Float.NaN, 1)).isZero();
    }

    @Test
    void aNodeKeptFullBreaksInAboutHalfAnHour()
    {
        assertThat(BreachRoll.perMinute(FoundationBalance.MAX_TAINT)).isCloseTo(InvasionBalance.BREAK_PER_MINUTE_AT_FULL, within(1e-9));
        // Even odds within about 21 minutes, most likely by an hour
        assertThat(BreachRoll.chance(FoundationBalance.MAX_TAINT, 21)).isCloseTo(0.5, within(0.02));
        assertThat(BreachRoll.chance(FoundationBalance.MAX_TAINT, 60)).isGreaterThan(0.85);
    }

    @Test
    void aNodeBarelyBreachedIsAllButSafe()
    {
        // A tenth of the way past breached, an hour carries about one chance in fifty
        assertThat(BreachRoll.chance(82, 60)).isLessThan(0.025);
        assertThat(BreachRoll.perMinute(90)).isLessThan(BreachRoll.perMinute(95));
    }

    @Test
    void ribsArePaidForInOrder()
    {
        assertThat(BreachGrowth.ribsDue(0)).isZero();
        assertThat(BreachGrowth.ribsDue(InvasionBalance.RIB_MASS[0] - 0.01)).isZero();
        assertThat(BreachGrowth.ribsDue(InvasionBalance.RIB_MASS[0])).isEqualTo(1);
        assertThat(BreachGrowth.ribsDue(1e9)).isEqualTo(InvasionBalance.RIBS);
        assertThat(BreachGrowth.massToNextRib(0)).isEqualTo(InvasionBalance.RIB_MASS[0]);
        assertThat(BreachGrowth.massToNextRib(1e9)).isZero();
        for (int i = 1; i < InvasionBalance.RIBS; i++)
            assertThat(InvasionBalance.RIB_MASS[i]).isGreaterThan(InvasionBalance.RIB_MASS[i - 1]);
    }

    @Test
    void theFleshReachesNowhereUntilARibStands()
    {
        assertThat(BreachGrowth.reach(0)).isZero();
        assertThat(BreachGrowth.reach(1)).isEqualTo(InvasionBalance.REACH_FIRST);
        assertThat(BreachGrowth.reach(InvasionBalance.RIBS)).isEqualTo(InvasionBalance.REACH_LAST);
        for (int ribs = 2; ribs <= InvasionBalance.RIBS; ribs++)
            assertThat(BreachGrowth.reach(ribs)).isGreaterThan(BreachGrowth.reach(ribs - 1));
    }

    @Test
    void theTearGrowsWithItsRibs()
    {
        assertThat(BreachGrowth.tearHeight(0)).isEqualTo(InvasionBalance.TEAR_HEIGHT_FIRST);
        assertThat(BreachGrowth.tearHeight(InvasionBalance.RIBS)).isEqualTo(InvasionBalance.TEAR_HEIGHT_LAST);
        assertThat(BreachGrowth.tearWidth(InvasionBalance.RIBS / 2F)).isBetween(InvasionBalance.TEAR_WIDTH_FIRST, InvasionBalance.TEAR_WIDTH_LAST);
        assertThat(BreachGrowth.gorgerCap(InvasionBalance.RIBS)).isLessThanOrEqualTo(InvasionBalance.GORGERS_MAX);
    }
}
