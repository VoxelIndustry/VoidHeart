package net.voxelindustry.voidheart.common.world.overworld;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class RuinGroundTest
{
    private static final int RELIEF = 4;
    private static final IntBinaryOperator DRY = (x, z) -> Integer.MIN_VALUE;

    @Test
    void flatOrRollingLandTakesARuin()
    {
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 70, (x, z) -> 70, RELIEF)).isTrue();
        // A gentle swell, four blocks over the whole footprint
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 70 + (x + RuinGround.REACH) / 6, (x, z) -> 70 + (x + RuinGround.REACH) / 6, RELIEF)).isTrue();
    }

    @Test
    void slopeIsPassedOver()
    {
        // One block of rise every two, as on a hillside
        IntBinaryOperator hillside = (x, z) -> 70 + x / 2;
        assertThat(RuinGround.accepts(0, 0, hillside, hillside, RELIEF)).isFalse();
    }

    @Test
    void slopeOnAnyTurnedFootprintIsSeen()
    {
        // Steep only west of the start, where a ruin turned half round would stand
        IntBinaryOperator westCliff = (x, z) -> x < -4 ? 80 : 70;
        assertThat(RuinGround.accepts(0, 0, westCliff, westCliff, RELIEF)).isFalse();
        IntBinaryOperator northCliff = (x, z) -> z < -4 ? 80 : 70;
        assertThat(RuinGround.accepts(0, 0, northCliff, northCliff, RELIEF)).isFalse();
    }

    @Test
    void waterIsPassedOver()
    {
        // A pond: its surface sits above the ground under it
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 63, (x, z) -> Math.abs(x) < 3 && Math.abs(z) < 3 ? 60 : 63, RELIEF)).isFalse();
    }

    @Test
    void narrowWaterBetweenSamplesIsFound()
    {
        // One column of water at the start, which the coarse grid never samples
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 70, (x, z) -> x == 1 && z == 1 ? 69 : 70, RELIEF)).isFalse();
    }

    @Test
    void cliffBetweenSamplesOrJustPastTheFootprintIsFound()
    {
        // A one-column rise the coarse grid steps over
        assertThat(RuinGround.accepts(0, 0, (x, z) -> x == 1 ? 80 : 70, (x, z) -> x == 1 ? 80 : 70, RELIEF)).isFalse();
        // A wall right beside where a ruin turned east would end
        IntBinaryOperator rim = (x, z) -> x == RuinGround.REACH + RuinGround.RIM ? 80 : 70;
        assertThat(RuinGround.accepts(0, 0, rim, rim, RELIEF)).isFalse();
        // Past the rim, the land is the slope's own business
        IntBinaryOperator beyond = (x, z) -> x > RuinGround.REACH + RuinGround.RIM ? 80 : 70;
        assertThat(RuinGround.accepts(0, 0, beyond, beyond, RELIEF)).isTrue();
    }

    @Test
    void groundUnderTheSurfaceOnlyMattersWhereItIsLower()
    {
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 70, DRY, RELIEF)).isFalse();
        assertThat(RuinGround.accepts(0, 0, (x, z) -> 70, (x, z) -> 70, RELIEF)).isTrue();
    }

    @Test
    void samplesStayFewForTheNoiseTheyCost()
    {
        assertThat(RuinGround.samplesPerSide() * RuinGround.samplesPerSide()).isLessThanOrEqualTo(36);
    }
}
