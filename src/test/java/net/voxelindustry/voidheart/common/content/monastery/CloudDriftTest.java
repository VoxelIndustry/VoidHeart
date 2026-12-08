package net.voxelindustry.voidheart.common.content.monastery;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CloudDriftTest
{
    @Test
    void density_staysInRange_andReachesBothEnds()
    {
        double low = 1, high = 0;
        for (int t = 0; t < 20000; t += 7)
        {
            double d = CloudDrift.density(t, 13, -40);
            assertThat(d).isBetween(0D, 1D);
            low = Math.min(low, d);
            high = Math.max(high, d);
        }
        assertThat(low).as("thinnest").isLessThan(0.08);
        assertThat(high).as("thickest").isGreaterThan(0.92);
    }

    @Test
    void density_changesSlowly()
    {
        // A tick never moves the fog's end by more than a fraction of a block, so it drifts rather than pulses
        double steepest = 0;
        for (int t = 0; t < 20000; t++)
            steepest = Math.max(steepest, Math.abs(CloudDrift.density(t + 1, 5, 5) - CloudDrift.density(t, 5, 5)));
        assertThat(steepest * (CloudDrift.OPEN_END - CloudDrift.THICK_END) * 56).as("blocks of fog end per tick").isLessThan(0.6);
    }

    @Test
    void banks_takeTheirTime()
    {
        // From a thick bank, the fog stays thick for a while, then opens within a minute or two
        double start = CloudDrift.density(0, 0, 0);
        int changed = 0;
        while (changed < 6000 && Math.abs(CloudDrift.density(changed, 0, 0) - start) < 0.5)
            changed++;
        assertThat(changed).as("ticks until the cloud turns").isBetween(60, 2400);
    }

    @Test
    void banks_travelAcrossTheCube()
    {
        // The same moment differs between two ends of a long bridge
        double spread = 0;
        for (int t = 0; t < 3000; t += 50)
            spread = Math.max(spread, Math.abs(CloudDrift.density(t, 0, 0) - CloudDrift.density(t, 40, 40)));
        assertThat(spread).isGreaterThan(0.4);
    }

    @Test
    void scales_thickenTowardsDensity()
    {
        assertThat(CloudDrift.endScale(0)).isCloseTo(CloudDrift.OPEN_END, within(1e-5F));
        assertThat(CloudDrift.endScale(1)).isCloseTo(CloudDrift.THICK_END, within(1e-5F));
        assertThat(CloudDrift.endScale(0.7)).isLessThan(CloudDrift.endScale(0.3));
        assertThat(CloudDrift.startScale(0.7)).isLessThan(CloudDrift.startScale(0.3));
    }

    @Test
    void sameInputs_sameCloud()
    {
        assertThat(CloudDrift.density(1234.5, 67, -89)).isEqualTo(CloudDrift.density(1234.5, 67, -89));
    }
}
