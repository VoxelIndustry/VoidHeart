package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SporeRainTest
{
    @Test
    void theCapRisesFromTheCall()
    {
        assertThat(SporeRain.cap(HarvestStage.GATHERING)).isEqualTo(InvasionBalance.INFESTATIONS_MAX);
        assertThat(SporeRain.cap(HarvestStage.CALL)).isEqualTo(InvasionBalance.INFESTATIONS_MAX + 4);
        assertThat(SporeRain.cap(HarvestStage.DESCENT)).isEqualTo(InvasionBalance.INFESTATIONS_MAX + 8);
        assertThat(SporeRain.cap(HarvestStage.HARVEST)).isEqualTo(InvasionBalance.INFESTATIONS_MAX + 12);
    }

    @Test
    void itGustsHeavyAThirdOfTheTimeWithoutSteps()
    {
        int heavy = 0;
        float last = SporeRain.gust(0, 0);
        for (int tick = 0; tick < SporeRain.GUST_TICKS; tick++)
        {
            float now = SporeRain.gust(tick, 0);
            assertThat(now).isBetween(SporeRain.THIN, 1F);
            assertThat(Math.abs(now - last)).isLessThan(0.05F);
            if (now > 0.9F)
                heavy++;
            last = now;
        }
        assertThat(heavy).isBetween(SporeRain.GUST_TICKS / 5, SporeRain.GUST_TICKS / 3);
    }

    @Test
    void eachBreachGustsOnItsOwnBeat()
    {
        assertThat(SporeRain.gust(300, 1)).isNotEqualTo(SporeRain.gust(300, 700));
        assertThat(SporeRain.gust(300, 5)).isEqualTo(SporeRain.gust(300 + SporeRain.GUST_TICKS, 5));
    }
}
