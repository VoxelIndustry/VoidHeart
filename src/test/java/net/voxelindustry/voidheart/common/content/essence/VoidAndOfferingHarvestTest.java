package net.voxelindustry.voidheart.common.content.essence;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VoidAndOfferingHarvestTest
{
    @Test
    void aFissureTricklesLessThanTheShallowestWay()
    {
        assertThat(VoidHarvest.fromFissure(5)).isLessThan(VoidHarvest.fromBubble(5));
        assertThat(VoidHarvest.fromFissure(1)).isLessThan(VoidHarvest.fromBubble(1));
        assertThat(VoidHarvest.fromFissure(0)).isZero();
        // A wound's fractional size still gives something
        assertThat(VoidHarvest.fromFissure(0.1F)).isPositive();
    }

    @Test
    void deeperWaysPourMoreAndTheDaedalusMost()
    {
        for (int depth = 1; depth < 5; depth++)
            assertThat(VoidHarvest.fromBubble(depth + 1)).isGreaterThan(VoidHarvest.fromBubble(depth));
        assertThat(VoidHarvest.ARMILLARY_DAEDALUS).isGreaterThan(VoidHarvest.fromBubble(5));
        // Depths out of range are held to the strata
        assertThat(VoidHarvest.fromBubble(0)).isEqualTo(VoidHarvest.fromBubble(1));
        assertThat(VoidHarvest.fromBubble(9)).isEqualTo(VoidHarvest.fromBubble(5));
    }

    @Test
    void offeringIsTakenInWholePoints()
    {
        assertThat(OfferingHarvest.essenceOf(7)).isEqualTo(7L * OfferingHarvest.PER_POINT);
        assertThat(OfferingHarvest.pointsFitting(OfferingHarvest.PER_POINT * 3 - 1)).isEqualTo(2);
        assertThat(OfferingHarvest.pointsFitting(0)).isZero();
        assertThat(OfferingHarvest.pointsFitting(-5)).isZero();
    }
}
