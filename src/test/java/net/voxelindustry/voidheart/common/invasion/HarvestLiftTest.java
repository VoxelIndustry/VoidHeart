package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HarvestLiftTest
{
    @Test
    void itDrawsAcrossTowardTheTentacleAndUp()
    {
        var far = HarvestLift.pull(30, 0, 60);
        assertThat(far.x).isCloseTo(HarvestLift.ACROSS_SPEED, within(1e-9));
        assertThat(far.z).isZero();
        assertThat(far.y).isCloseTo(HarvestLift.RISE_SPEED, within(1e-9));
        var near = HarvestLift.pull(0.5, -0.5, 0.2);
        assertThat(Math.hypot(near.x, near.z)).isLessThan(HarvestLift.ACROSS_SPEED);
        assertThat(near.z).isNegative();
    }

    @Test
    void atTheTopItStopsRising()
    {
        assertThat(HarvestLift.pull(5, 5, 0).y).isZero();
        assertThat(HarvestLift.pull(5, 5, -3).y).isZero();
        assertThat(HarvestLift.pull(0, 0, 10).x).isZero();
    }

    @Test
    void duringTheHarvestSwallowsFollowOneAnother()
    {
        var swallows = TentacleDescent.harvestSwallows(TentacleDescent.HARVEST_SWALLOW_TICKS * 5 + 4);
        long running = 0;
        for (float swallow : swallows)
            if (swallow >= 0)
            {
                running++;
                assertThat(swallow).isBetween(0F, 1F);
            }
        assertThat(running).isGreaterThanOrEqualTo(1);
        assertThat(TentacleDescent.harvestSwallows(-1)).isEmpty();
    }
}
