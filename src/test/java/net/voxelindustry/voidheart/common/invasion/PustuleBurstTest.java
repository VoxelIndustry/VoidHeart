package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PustuleBurstTest
{
    @Test
    void aBurstHitsHardestAtItsHeartAndNothingPastItsReach()
    {
        assertThat(PustuleBurst.damageAt(0)).isEqualTo(InvasionBalance.PUSTULE_DAMAGE_NEAR);
        assertThat(PustuleBurst.damageAt(InvasionBalance.PUSTULE_BURST_RADIUS)).isCloseTo(InvasionBalance.PUSTULE_DAMAGE_FAR, within(1.0E-4F));
        assertThat(PustuleBurst.damageAt(InvasionBalance.PUSTULE_BURST_RADIUS + 0.01)).isZero();
        float last = Float.MAX_VALUE;
        for (double distance = 0; distance <= InvasionBalance.PUSTULE_BURST_RADIUS; distance += 0.25)
        {
            float damage = PustuleBurst.damageAt(distance);
            assertThat(damage).isLessThanOrEqualTo(last).isPositive();
            last = damage;
        }
    }

    @Test
    void aClusterFeelsOnlyWhatComesNear()
    {
        double reach = InvasionBalance.PUSTULE_TRIGGER;
        assertThat(PustuleBurst.senses(0)).isTrue();
        assertThat(PustuleBurst.senses(reach * reach)).isTrue();
        assertThat(PustuleBurst.senses(reach * reach + 0.01)).isFalse();
        // Something set off near it is caught in the burst
        assertThat(InvasionBalance.PUSTULE_BURST_RADIUS).isGreaterThan(reach);
        // And the burst sets off clusters close enough to catch it
        assertThat(InvasionBalance.PUSTULE_CHAIN).isGreaterThan(InvasionBalance.PUSTULE_BUNCH_RADIUS);
    }
}
