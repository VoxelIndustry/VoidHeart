package net.voxelindustry.voidheart.common.content.cathedral;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A censer's swing must clear its whole swept arc, not only the angles it is sampled at, and a broken lancet's patch of light must fit on the open floor
 * in front of it.
 */
class CathedralSwingAndLightTest
{
    private static final int FLOOR_TOP = 82;
    private static final double PIVOT_Y = 100;

    @Test
    void aClearHallLetsTheCenserSwingItsWidest()
    {
        CenserSwing.Solid solid = (x, y, z) -> y < FLOOR_TOP;
        double length = PIVOT_Y - (FLOOR_TOP + CenserSwing.BOB_HEIGHT);

        assertThat(CenserSwing.clearAmplitude(solid, 0.5, PIVOT_Y, 0.5, 1, 0, length)).isEqualTo(CenserSwing.AMPLITUDES[0]);
    }

    @Test
    void aBlockBetweenTwoSampledAnglesStillNarrowsTheSwing()
    {
        // The bob passes through this block near 42.8 degrees, between the 42.5 and 45 degree samples
        CenserSwing.Solid solid = (x, y, z) -> y < FLOOR_TOP || x == 12 && y == 87 && z == 0;
        double length = PIVOT_Y - (FLOOR_TOP + CenserSwing.BOB_HEIGHT);

        assertThat(CenserSwing.clearAmplitude(solid, 0.5, PIVOT_Y, 0.5, 1, 0, length)).isEqualTo(40);
    }

    @Test
    void aBlockBesideTheSwingDoesNotNarrowIt()
    {
        // Only the plane the censer swings in widens with the sweep, so a wall a cell to its side leaves it free
        CenserSwing.Solid solid = (x, y, z) -> y < FLOOR_TOP || z == 1 || z == -1;
        double length = PIVOT_Y - (FLOOR_TOP + CenserSwing.BOB_HEIGHT);

        assertThat(CenserSwing.clearAmplitude(solid, 0.5, PIVOT_Y, 0.5, 1, 0, length)).isEqualTo(CenserSwing.AMPLITUDES[0]);
    }

    @Test
    void floorTooShortForThePatchLightsNothing()
    {
        long seed = LightShaft.seed(net.minecraft.core.BlockPos.ZERO);

        assertThat(LightShaft.distance(seed, 0, 4, 1)).isNaN();
        assertThat(LightShaft.distance(seed, 0, 4, 2 * LightShaft.HALF_DEPTH - 0.01)).isNaN();
    }

    @Test
    void thePatchNeverReachesPastTheOpenFloor()
    {
        long seed = LightShaft.seed(net.minecraft.core.BlockPos.ZERO);
        for (double reach = 2 * LightShaft.HALF_DEPTH; reach <= 12; reach += 1)
        {
            for (int time = 0; time < LightShaft.PERIOD_TICKS; time += 97)
            {
                double distance = LightShaft.distance(seed, time, 6, reach);
                assertThat(distance + LightShaft.HALF_DEPTH).as("patch end for reach %s at %s", reach, time).isLessThanOrEqualTo(reach + 1.0E-9);
            }
        }
    }
}
