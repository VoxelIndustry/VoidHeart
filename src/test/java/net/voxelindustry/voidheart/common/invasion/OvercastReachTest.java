package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OvercastReachTest
{
    private static final int RADIUS = InvasionBalance.OVERCAST_RADIUS;

    @Test
    void wholeOverTheBreachAndGoneFarFromIt()
    {
        assertThat(OvercastReach.at(0)).isEqualTo(1);
        assertThat(OvercastReach.at(RADIUS - OvercastReach.FADE)).isEqualTo(1);
        assertThat(OvercastReach.at(RADIUS + OvercastReach.FADE)).isZero();
        assertThat(OvercastReach.at(1e6)).isZero();
        assertThat(OvercastReach.at(Double.NaN)).isZero();
    }

    @Test
    void itThinsWithoutAnEdge()
    {
        assertThat(OvercastReach.at(RADIUS)).isBetween(0.45F, 0.55F);
        float last = 1;
        for (double distance = RADIUS - OvercastReach.FADE; distance <= RADIUS + OvercastReach.FADE; distance += 1)
        {
            float now = OvercastReach.at(distance);
            assertThat(now).isLessThanOrEqualTo(last);
            assertThat(last - now).as("a step at %s", distance).isLessThan(0.06F);
            last = now;
        }
    }

    @Test
    void itClosesInOverAMinuteAndClearsInHalfOne()
    {
        float thick = 0;
        int ticks = 0;
        while (thick < 1)
        {
            thick = OvercastReach.approach(thick, 1);
            ticks++;
        }
        assertThat(ticks).isBetween(1150, 1250);
        ticks = 0;
        while (thick > 0)
        {
            thick = OvercastReach.approach(thick, 0);
            ticks++;
        }
        assertThat(ticks).isBetween(570, 630);
        assertThat(OvercastReach.approach(0.4F, 0.4F)).isEqualTo(0.4F);
    }
}
