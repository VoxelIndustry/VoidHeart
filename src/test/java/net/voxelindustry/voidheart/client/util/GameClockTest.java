package net.voxelindustry.voidheart.client.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GameClockTest
{
    /** A fresh world, the ages a plain float loses parts of a tick and whole ticks at, and one far older. */
    private static final long[] AGES = { 0, 8_400_000, 15_120_000, 16_800_000, 2_000_000_000L };

    @Test
    void everyPartOfATickIsToldApartAtAnyAge()
    {
        for (long age : AGES)
            for (long tick = age; tick < age + 40; tick++)
                for (int part = 0; part < 32; part++)
                {
                    float before = GameClock.looping(tick, part / 32F);
                    float after = GameClock.looping(tick, (part + 1) / 32F);
                    assertThat(after - before).isEqualTo(1 / 32F);
                    assertThat(GameClock.exact(tick, (part + 1) / 32F) - GameClock.exact(tick, part / 32F)).isEqualTo(1 / 32D);
                }
    }

    @Test
    void theLoopingTimeRunsOnFromTickToTickUntilItWraps()
    {
        for (long tick = 15_120_000; tick < 15_120_200; tick++)
            assertThat(GameClock.looping(tick, 1)).isEqualTo(GameClock.looping(tick + 1, 0));
        assertThat(GameClock.looping(GameClock.WRAP - 1, 0.5F)).isEqualTo(GameClock.WRAP - 0.5F);
        assertThat(GameClock.looping(GameClock.WRAP, 0.5F)).isEqualTo(0.5F);
    }

    @Test
    void aTurnRunsThroughTheWrap()
    {
        assertThat(GameClock.WRAP % 360).isZero();
        assertThat(GameClock.WRAP % 1200).isZero();
    }

    @Test
    void aLoopOfAKnownPeriodComesRoundToItsStart()
    {
        for (long age : AGES)
            for (int period : new int[] { 25, 140, 30_000 })
            {
                long start = age - Math.floorMod(age, period);
                assertThat(GameClock.looping(start, 0, period)).isZero();
                assertThat(GameClock.looping(start + 7, 0.25F, period)).isEqualTo(7.25F);
                assertThat(GameClock.looping(start + period - 1, 0.5F, period)).isEqualTo(period - 0.5F);
                assertThat(GameClock.looping(start + period, 0, period)).isZero();
            }
        // A loop whose start the client's clock has yet to reach is near its end
        assertThat(GameClock.looping(-2, 0.5F, 25)).isEqualTo(23.5F);
    }
}
