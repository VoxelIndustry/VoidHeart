package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresWeepingTest
{
    private static final long KEY = ShoresWeeping.key(42);

    @Test
    void aRainFallsTwoToFourMinutesFifteenToTwentyFiveAfterTheLast()
    {
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            long lastStart = Long.MIN_VALUE;
            for (long spell = 0; spell < 200; spell++)
            {
                var rain = ShoresWeeping.rain(KEY, dominion, spell);
                assertThat(rain[1] - rain[0]).isBetween((long) ShoresWeeping.LEAST, (long) ShoresWeeping.MOST);
                if (lastStart != Long.MIN_VALUE)
                    assertThat(rain[0] - lastStart).isBetween(15L * ShoresWeeping.MINUTE, 25L * ShoresWeeping.MINUTE);
                // Never runs into the next spell's rain
                assertThat(rain[1]).isLessThan(ShoresWeeping.rain(KEY, dominion, spell + 1)[0]);
                lastStart = rain[0];
            }
        }
    }

    @Test
    void itRainsExactlyWithinARainAndEasesInAndOut()
    {
        var rain = ShoresWeeping.rain(KEY, 3, 17);
        assertThat(ShoresWeeping.weeping(KEY, 3, rain[0] - 1)).isFalse();
        assertThat(ShoresWeeping.weeping(KEY, 3, rain[0])).isTrue();
        assertThat(ShoresWeeping.weeping(KEY, 3, rain[1] - 1)).isTrue();
        assertThat(ShoresWeeping.weeping(KEY, 3, rain[1])).isFalse();
        assertThat(ShoresWeeping.strength(KEY, 3, rain[0])).isZero();
        assertThat(ShoresWeeping.strength(KEY, 3, rain[0] + ShoresWeeping.EASE / 2D)).isBetween(0.4F, 0.6F);
        assertThat(ShoresWeeping.strength(KEY, 3, (rain[0] + rain[1]) / 2D)).isEqualTo(1);
        assertThat(ShoresWeeping.strength(KEY, 3, rain[1] + 5)).isZero();
    }

    @Test
    void aCalledRainFallsInPlaceOfTheClocksAndAStoppedOneStaysStopped()
    {
        var rain = ShoresWeeping.rain(KEY, 3, 17);
        long middle = (rain[0] + rain[1]) / 2;

        // Called between two of the clock's rains, it eases in and falls through its window
        long dry = rain[1] + 2 * ShoresWeeping.MINUTE;
        long until = dry + 3 * ShoresWeeping.MINUTE;
        assertThat(ShoresWeeping.strength(KEY, 3, dry, dry, until)).isZero();
        assertThat(ShoresWeeping.strength(KEY, 3, dry + ShoresWeeping.EASE, dry, until)).isEqualTo(1);
        assertThat(ShoresWeeping.strength(KEY, 3, until, dry, until)).isZero();

        // Stopped mid-rain, it eases out from where it stands and the clock's rain does not come back
        var stop = ShoresWeeping.stop(middle, 1);
        assertThat(ShoresWeeping.strength(KEY, 3, middle, stop[0], stop[1])).isEqualTo(1);
        assertThat(ShoresWeeping.strength(KEY, 3, middle + ShoresWeeping.EASE / 2D, stop[0], stop[1])).isBetween(0.4F, 0.6F);
        for (long time = stop[1]; time < rain[1] + ShoresWeeping.EASE; time += 20)
            assertThat(ShoresWeeping.strength(KEY, 3, time, stop[0], stop[1])).isZero();

        // A stop while dry ends nothing new, and the next spell's rain still falls
        var dryStop = ShoresWeeping.stop(dry, 0);
        assertThat(ShoresWeeping.strength(KEY, 3, dry, dryStop[0], dryStop[1])).isZero();
        var next = ShoresWeeping.rain(KEY, 3, 18);
        assertThat(ShoresWeeping.strength(KEY, 3, (next[0] + next[1]) / 2D, dryStop[0], dryStop[1])).isEqualTo(1);

        // Without a window the clock alone decides
        assertThat(ShoresWeeping.strength(KEY, 3, middle, 0, 0)).isEqualTo(1);
    }

    @Test
    void aCalmHoldsTheClocksRainOffButNotACalledOne()
    {
        var rain = ShoresWeeping.rain(KEY, 3, 17);
        long middle = (rain[0] + rain[1]) / 2;
        assertThat(ShoresWeeping.strength(KEY, 3, middle, 0, 0, middle + 1)).isZero();
        assertThat(ShoresWeeping.strength(KEY, 3, middle, 0, 0, middle)).isEqualTo(1);
        long called = middle - ShoresWeeping.EASE;
        assertThat(ShoresWeeping.strength(KEY, 3, middle, called, called + 3 * ShoresWeeping.MINUTE, middle + 1)).isEqualTo(1);
    }

    @Test
    void dominionsWeepOnClocksOfTheirOwn()
    {
        int differ = 0;
        for (long spell = 0; spell < 50; spell++)
        {
            if (ShoresWeeping.rain(KEY, 0, spell)[0] != ShoresWeeping.rain(KEY, 1, spell)[0])
                differ++;
        }
        assertThat(differ).isGreaterThan(40);
        assertThat(ShoresWeeping.key(42)).isNotEqualTo(42L);
    }
}
