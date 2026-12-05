package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CocoonGrowthTest
{
    @Test
    void aCocoonRipensOverItsGrowingTimeAndNoFurther()
    {
        assertThat(CocoonGrowth.growth(0, InvasionBalance.COCOON_GROW_TICKS / 2)).isCloseTo(0.5F, within(1e-4F));
        assertThat(CocoonGrowth.growth(0.9F, InvasionBalance.COCOON_GROW_TICKS)).isEqualTo(1);
        assertThat(CocoonGrowth.isRipe(CocoonGrowth.growth(0, InvasionBalance.COCOON_GROW_TICKS))).isTrue();
        assertThat(CocoonGrowth.isRipe(0.99F)).isFalse();
    }

    @Test
    void itSwellsAndToughensAsItGrows()
    {
        assertThat(CocoonGrowth.maxHealth(0)).isEqualTo(InvasionBalance.COCOON_HEALTH_YOUNG);
        assertThat(CocoonGrowth.maxHealth(1)).isEqualTo(InvasionBalance.COCOON_HEALTH_RIPE);
        assertThat(CocoonGrowth.scale(0)).isEqualTo(InvasionBalance.COCOON_SCALE_YOUNG);
        assertThat(CocoonGrowth.scale(1)).isEqualTo(InvasionBalance.COCOON_SCALE_RIPE);
        assertThat(CocoonGrowth.scale(0.5F)).isBetween(InvasionBalance.COCOON_SCALE_YOUNG, InvasionBalance.COCOON_SCALE_RIPE);
    }

    @Test
    void itHoldsAShoggothFromAFifthGrownAsStrongAsItIsGrown()
    {
        assertThat(CocoonGrowth.shoggothShare(0.19F)).isZero();
        assertThat(CocoonGrowth.shoggothShare(InvasionBalance.COCOON_HATCHABLE)).isEqualTo(InvasionBalance.COCOON_HATCHABLE);
        assertThat(CocoonGrowth.shoggothShare(0.6F)).isEqualTo(0.6F);
        assertThat(CocoonGrowth.shoggothShare(1)).isEqualTo(1);
    }

    @Test
    void enoughNoiseWakesOnlyACocoonThatHoldsAShoggoth()
    {
        assertThat(CocoonGrowth.wakes(InvasionBalance.COCOON_WAKE * 10, 0.1F)).as("A young cocoon sleeps on whatever it hears").isFalse();
        assertThat(CocoonGrowth.wakes(InvasionBalance.COCOON_WAKE, 0.5F)).isTrue();
        assertThat(CocoonGrowth.wakes(InvasionBalance.COCOON_WAKE - 0.01F, 0.5F)).isFalse();
    }

    @Test
    void walkingNearWakesItInAFewSecondsAndQuietLetsItSettle()
    {
        // A footstep every eight ticks, as a walking player makes them
        float noise = 0;
        int ticks = 0;
        while (!CocoonGrowth.wakes(noise, 0.5F) && ticks < 400)
        {
            noise = CocoonGrowth.calmed(noise, 1);
            if (ticks % 8 == 0)
                noise += CocoonGrowth.noiseOf(1);
            ticks++;
        }
        assertThat(ticks).as("Ticks of walking before it wakes").isBetween(40, 160);

        // Loud work, a block broken, counts for much more than a step
        assertThat(CocoonGrowth.noiseOf(13)).isGreaterThan(CocoonGrowth.noiseOf(1) * 2);
        assertThat(CocoonGrowth.calmed(InvasionBalance.COCOON_WAKE, 400)).isZero();
        // Two blows in a row from silence don't wake it, so a quiet hunter can kill a young enough one
        assertThat(CocoonGrowth.wakes(InvasionBalance.COCOON_BLOW_NOISE * 2, 0.5F)).isFalse();
    }
}
