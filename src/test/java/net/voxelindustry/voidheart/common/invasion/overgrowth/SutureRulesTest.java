package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** What a Monstrance's wound costs, how fast it drinks and how many eyes are left looking out of it. */
class SutureRulesTest
{
    @Test
    void eachStageReachedCostsAsMuchMore()
    {
        assertThat(SutureRules.cost(OvergrowthStage.BLOOM)).isEqualTo(2000);
        assertThat(SutureRules.cost(OvergrowthStage.EDEN)).isEqualTo(10000);
        assertThat(SutureRules.leak(OvergrowthStage.EDEN)).isEqualTo(5 * SutureRules.leak(OvergrowthStage.BLOOM));
    }

    @Test
    void itTakesAHundredASecondHoweverItIsPoured()
    {
        for (int every : new int[] { 1, 3, 20 })
        {
            int left = 0, taken = 0;
            long fed = 0;
            for (long now = 1; now <= 1200; now++)
                if (now % every == 0)
                {
                    int may = SutureRules.may(left, now - fed);
                    taken += may;
                    left = 0;
                    fed = now;
                }
            assertThat(taken).as("poured every " + every).isEqualTo(6000);
        }
        assertThat(SutureRules.may(0, 100_000)).as("after a long wait").isEqualTo(SutureRules.BURST);
        assertThat(SutureRules.may(40, 2)).as("what it left before counts").isEqualTo(50);
        assertThat(SutureRules.may(10, -5)).isEqualTo(10);
    }

    @Test
    void anEyeGoesOutForEachStretchPaid()
    {
        assertThat(SutureRules.eyes(0)).isEqualTo(SutureRules.EYES);
        assertThat(SutureRules.eyes(0.99F)).isEqualTo(1);
        assertThat(SutureRules.eyes(1)).isZero();
        int before = SutureRules.EYES;
        for (int paid = 0; paid <= 4000; paid += 10)
        {
            int left = SutureRules.eyes(SutureRules.share(paid, OvergrowthStage.values()[1]));
            assertThat(before - left).isBetween(0, 1);
            before = left;
        }
        assertThat(before).isZero();
    }
}
