package net.voxelindustry.voidheart.common.energy.distil;

import net.voxelindustry.voidheart.common.ley.taint.LeyTaintMath;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DistillTaintTest
{
    @Test
    void nothingUntilTaintedFullOnceFestering()
    {
        assertThat(DistillTaint.factor(0)).isZero();
        assertThat(DistillTaint.factor(20)).isZero();
        assertThat(DistillTaint.factor(35)).isCloseTo(0.5, within(1e-6));
        assertThat(DistillTaint.factor(50)).isEqualTo(1);
        assertThat(DistillTaint.factor(100)).isEqualTo(1);
    }

    @Test
    void aFullBandAtSteadyAddsATaintAMinute()
    {
        assertThat(DistillTaint.perMinute(50, 8, DistillPace.STEADY)).isCloseTo(1, within(1e-9));
    }

    @Test
    void forcingFoulsFasterThanItMakes()
    {
        // Twice the Contravoid, each at 1.6 times the taint
        assertThat(DistillTaint.perMinute(50, 8, DistillPace.FORCED)).isCloseTo(3.2, within(1e-9));
    }

    @Test
    void aSteadyBandCantFoulALightlyTaintedNodeOnItsOwn()
    {
        // Just tainted, the node heals faster than the band fouls it, so the band dies out
        assertThat(DistillTaint.perMinute(25, 8, DistillPace.STEADY)).isLessThan(LeyTaintMath.healPerMinute(25));
    }

    @Test
    void pushedPastTheTippingPointASteadyBandRunsAway()
    {
        // From about 29 taint the band outruns the healing all the way to Breached
        for (float taint = 30; taint <= 100; taint += 5)
            assertThat(DistillTaint.perMinute(taint, 8, DistillPace.STEADY)).as("taint " + taint).isGreaterThan(LeyTaintMath.healPerMinute(taint));
    }

    @Test
    void aCatalystDoesntLowerTheTaint()
    {
        assertThat(DistillTaint.perUnit(DistillPace.STEADY)).isEqualTo(DistillBalance.TAINT_PER_CONTRAVOID);
        assertThat(DistillTaint.perUnit(DistillPace.FRANTIC)).isCloseTo(DistillBalance.TAINT_PER_CONTRAVOID * 2.2, within(1e-12));
    }
}
