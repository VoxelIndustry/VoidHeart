package net.voxelindustry.voidheart.common.content.atelier;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class OrreryBrakeTest
{
    @Test
    void bringsItToAStandAndLetsItGo()
    {
        assertThat(OrreryBrake.bite(0, true, OrreryBrake.BRAKE_TICKS)).isEqualTo(1);
        assertThat(OrreryBrake.bite(0, true, OrreryBrake.BRAKE_TICKS / 2F)).isEqualTo(0.5F);
        assertThat(OrreryBrake.bite(1, false, OrreryBrake.RELEASE_TICKS)).isZero();
    }

    /** What it loses is its bite added up tick by tick, so it never turns back, however it is braked. */
    @Test
    void losesWhatItsBiteAddsUpTo()
    {
        for (boolean on : new boolean[] { true, false })
            for (float from : new float[] { 0, 0.3F, 1 })
            {
                double summed = 0;
                for (int tick = 0; tick < 300; tick++)
                {
                    float lost = OrreryBrake.lost(from, on, tick);
                    assertThat((double) lost).as("from %s, on %s, tick %d", from, on, tick).isCloseTo(summed, within(0.6));
                    assertThat(OrreryBrake.lost(from, on, tick + 1) - lost).isBetween(-1E-3F, 1.001F);
                    summed += (OrreryBrake.bite(from, on, tick) + OrreryBrake.bite(from, on, tick + 1)) / 2;
                }
            }
    }
}
