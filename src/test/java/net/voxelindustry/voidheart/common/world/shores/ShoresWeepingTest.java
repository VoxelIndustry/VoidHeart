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
