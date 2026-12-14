package net.voxelindustry.voidheart.common.energy.distil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DistillPaceTest
{
    @Test
    void stepsUpAndDownAndWraps()
    {
        assertThat(DistillPace.STEADY.cycle(1)).isEqualTo(DistillPace.BRISK);
        assertThat(DistillPace.FRANTIC.cycle(1)).isEqualTo(DistillPace.STEADY);
        assertThat(DistillPace.STEADY.cycle(-1)).isEqualTo(DistillPace.FRANTIC);
        assertThat(DistillPace.FORCED.cycle(-1)).isEqualTo(DistillPace.BRISK);
    }

    @Test
    void drawsAtFullMatchTheBrief()
    {
        assertThat(DistillPace.STEADY.draw()).isEqualTo(1);
        assertThat(DistillPace.BRISK.draw()).isCloseTo(1.875, within(1e-9));
        assertThat(DistillPace.FORCED.draw()).isCloseTo(3.2, within(1e-9));
        assertThat(DistillPace.FRANTIC.draw()).isCloseTo(6.6, within(1e-9));
    }

    @Test
    void catalystsLastLongerTheMoreTheySave()
    {
        assertThat(DistillCatalyst.SALT.ticks()).isEqualTo(5 * 60 * 20);
        assertThat(DistillCatalyst.FRACTAL_SEED.ticks()).isEqualTo(2 * 60 * 60 * 20);
        assertThat(DistillCatalyst.FRACTAL_SEED.costFactor()).isCloseTo(0.6, within(1e-9));
        assertThat(DistillCatalyst.costFactorOf(null)).isEqualTo(1);
    }

    @Test
    void aSavingMultipliesWithThePace()
    {
        var forcedWithSeed = new DistillStep.Band(DistillRung.FIERY, 8, DistillPace.FORCED, DistillCatalyst.FRACTAL_SEED.costFactor(), 1);
        assertThat(forcedWithSeed.unitEnergy()).isCloseTo(4 * 0.96, within(1e-9));
    }
}
