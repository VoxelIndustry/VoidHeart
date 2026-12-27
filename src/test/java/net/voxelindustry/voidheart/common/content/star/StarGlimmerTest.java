package net.voxelindustry.voidheart.common.content.star;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StarGlimmerTest
{
    @Test
    void aStarWithACastOrTwoLeftShowsAsSpent()
    {
        assertThat(StarGlimmer.of(0, 0).brightness()).isZero();
        assertThat(StarGlimmer.of(-0.2, 0).brightness()).isZero();
        assertThat(StarGlimmer.of(2 / 40.0, 0).brightness()).isZero();
        assertThat(StarGlimmer.of(0.1, 0).brightness()).isEqualTo(1);
        assertThat(StarGlimmer.of(1, 0).brightness()).isEqualTo(StarGlimmer.STEPS);
    }

    @Test
    void itsHeatGoesFromColdToHotInSteps()
    {
        assertThat(StarGlimmer.of(1, -1).heat()).isEqualTo(-StarGlimmer.HEAT_STEPS);
        assertThat(StarGlimmer.of(1, 0.05).heat()).isZero();
        assertThat(StarGlimmer.of(1, 1).heat()).isEqualTo(StarGlimmer.HEAT_STEPS);
    }
}
