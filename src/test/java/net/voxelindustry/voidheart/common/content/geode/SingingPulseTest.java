package net.voxelindustry.voidheart.common.content.geode;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SingingPulseTest
{
    @Test
    void phase_wrapsOncePerPeriod()
    {
        assertThat(SingingPulse.phase(0, 0)).isZero();
        assertThat(SingingPulse.phase(SingingPulse.PERIOD_TICKS, 0)).isZero();
        assertThat(SingingPulse.phase(SingingPulse.PERIOD_TICKS / 2, 0)).isCloseTo(0.5F, within(0.02F));
    }

    @Test
    void humsAt_onceEveryPeriod_atItsOwnOffset()
    {
        long seed = 123456789L;
        int hums = 0;
        for (long tick = 0; tick < SingingPulse.PERIOD_TICKS * 4L; tick++)
        {
            if (SingingPulse.humsAt(tick, seed))
            {
                hums++;
                assertThat(SingingPulse.phase(tick, seed)).isZero();
            }
        }
        assertThat(hums).isEqualTo(4);
    }

    @Test
    void intensity_swellsFromSilenceToFullAndBack()
    {
        assertThat(SingingPulse.intensity(0)).isCloseTo(0, within(0.001F));
        assertThat(SingingPulse.intensity(0.5F)).isCloseTo(1, within(0.001F));
        assertThat(SingingPulse.intensity(0.25F)).isBetween(0.5F, 1F);
        assertThat(SingingPulse.level(0)).isZero();
        assertThat(SingingPulse.level(1)).isEqualTo(SingingPulse.LEVELS - 1);
    }

    @Test
    void sway_fadesWithDistance_andNeverReachesPastItsRange()
    {
        assertThat(SingingPulse.sway(SingingPulse.SWAY_RANGE, 1)).isZero();
        assertThat(SingingPulse.sway(SingingPulse.SWAY_RANGE + 3, 1)).isZero();
        assertThat(SingingPulse.sway(1, 1)).isGreaterThan(SingingPulse.sway(5, 1));
        assertThat(SingingPulse.sway(1, 0)).as("swaying even between hums").isPositive().isLessThan(SingingPulse.sway(1, 1));
        assertThat(SingingPulse.SWAY_RANGE).as("sways only where it already sings").isLessThan(SingingPulse.SING_RANGE);
    }

    @Test
    void volume_mufflesToAboutHalfUpClose()
    {
        assertThat(SingingPulse.volume(0)).isEqualTo(1);
        assertThat(SingingPulse.volume(1)).isCloseTo(SingingPulse.MUFFLED_VOLUME, within(0.001F));
    }
}
