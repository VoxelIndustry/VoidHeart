package net.voxelindustry.voidheart.common.content.mycosis;

import net.voxelindustry.voidheart.common.content.mycosis.CapSowing.Stage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CapSowingTest
{
    @Test
    void aSprout_roots_grows_ripens_thenBurstsEightSecondsAfterLanding()
    {
        assertThat(CapSowing.stage(0)).isEqualTo(Stage.ROOTING);
        assertThat(CapSowing.stage(CapSowing.ROOT_TICKS)).isEqualTo(Stage.GROWING);
        assertThat(CapSowing.stage(CapSowing.RIPE_AT - 1)).isEqualTo(Stage.GROWING);
        assertThat(CapSowing.stage(CapSowing.RIPE_AT)).isEqualTo(Stage.RIPE);
        assertThat(CapSowing.stage(CapSowing.BURST_AT - 1)).isEqualTo(Stage.RIPE);
        assertThat(CapSowing.stage(CapSowing.BURST_AT)).isEqualTo(Stage.BURST);
        assertThat(CapSowing.BURST_AT).isEqualTo(160);
    }

    @Test
    void growth_andSwell_runFromZeroToOne()
    {
        assertThat(CapSowing.growth(0)).isZero();
        assertThat(CapSowing.growth(CapSowing.RIPE_AT)).isEqualTo(1);
        assertThat(CapSowing.growth(CapSowing.BURST_AT)).isEqualTo(1);
        assertThat(CapSowing.swell(CapSowing.RIPE_AT)).isZero();
        assertThat(CapSowing.swell(CapSowing.BURST_AT)).isEqualTo(1);
        assertThat(CapSowing.swell(0)).isZero();
    }

    @Test
    void itSowsFasterAndMore_asItIsHurt()
    {
        assertThat(CapSowing.interval(1)).isEqualTo(CapSowing.SOW_INTERVAL_WHOLE);
        assertThat(CapSowing.interval(0)).isEqualTo(CapSowing.SOW_INTERVAL_SPENT);
        assertThat(CapSowing.interval(0.5F)).isBetween(CapSowing.SOW_INTERVAL_SPENT, CapSowing.SOW_INTERVAL_WHOLE);
        assertThat(CapSowing.volley(1)).isEqualTo(2);
        assertThat(CapSowing.volley(0.5F)).isEqualTo(3);
        assertThat(CapSowing.volley(0.2F)).isEqualTo(4);
    }

    @Test
    void aVolley_neverRaisesItsSproutsPastTheMost()
    {
        assertThat(CapSowing.thrown(0.2F, 0)).isEqualTo(4);
        assertThat(CapSowing.thrown(0.2F, CapSowing.MOST_SPROUTS - 1)).isEqualTo(1);
        assertThat(CapSowing.thrown(0.2F, CapSowing.MOST_SPROUTS)).isZero();
        assertThat(CapSowing.thrown(1, CapSowing.MOST_SPROUTS + 3)).isZero();
    }

    @Test
    void aVolley_landsInTheRing_spreadRoundIt()
    {
        int count = 4;
        double[][] spots = new double[count][];
        for (int i = 0; i < count; i++)
        {
            spots[i] = CapSowing.landing(i, count, 0.3, i / 3.0);
            double distance = Math.hypot(spots[i][0], spots[i][1]);
            assertThat(distance).isBetween(CapSowing.LAND_NEAR - 1e-9, CapSowing.LAND_FAR + 1e-9);
        }
        // Each a quarter turn from the last
        for (int i = 1; i < count; i++)
        {
            double turn = Math.atan2(spots[i][1], spots[i][0]) - Math.atan2(spots[i - 1][1], spots[i - 1][0]);
            assertThat(Math.cos(turn)).isCloseTo(0, within(1e-9));
        }
    }

    @Test
    void itGoesHungry_belowThreeQuartersOfItsHealth()
    {
        assertThat(CapSowing.hungry(120, 120)).isFalse();
        assertThat(CapSowing.hungry(91, 120)).isFalse();
        assertThat(CapSowing.hungry(89, 120)).isTrue();
    }

    @Test
    void theSlam_landsBeforeIt_notBehind()
    {
        // Facing +z
        assertThat(CapSowing.slams(0, 2, 0, 1)).isTrue();
        assertThat(CapSowing.slams(2, 0.2, 0, 1)).isTrue();
        assertThat(CapSowing.slams(0, -2, 0, 1)).isFalse();
        assertThat(CapSowing.slams(0, CapSowing.SLAM_REACH + 0.1, 0, 1)).isFalse();
        assertThat(CapSowing.slams(0.1, -0.1, 0, 1)).isTrue();
    }
}
