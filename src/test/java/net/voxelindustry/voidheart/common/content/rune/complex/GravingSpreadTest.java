package net.voxelindustry.voidheart.common.content.rune.complex;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GravingSpreadTest
{
    @Test
    void runesSpreadOneAfterAnotherAndTheComplexLightsWhenTheLastIsDone()
    {
        assertThat(GravingSpread.progress(0, 0)).isZero();
        assertThat(GravingSpread.progress(0, GravingSpread.SPREAD_TICKS)).isEqualTo(1);
        assertThat(GravingSpread.progress(1, GravingSpread.SPREAD_TICKS)).isLessThan(1);
        assertThat(GravingSpread.progress(2, GravingSpread.done(3))).isEqualTo(1);
    }

    @Test
    void aRuneIsBareBeforeItSpreadsAndWholeOnceDone()
    {
        for (float x = 0; x <= 1; x += 0.25F)
            for (float y = 0; y <= 1; y += 0.25F)
            {
                assertThat(GravingSpread.inked(x, y, 0, 7)).isZero();
                assertThat(GravingSpread.inked(x, y, 1, 7)).isEqualTo(1);
            }
    }

    @Test
    void halfwayItSpreadsFromItsSeedsWithAGlowingFront()
    {
        int inked = 0, bare = 0, front = 0;
        for (int i = 0; i <= 20; i++)
            for (int j = 0; j <= 20; j++)
            {
                float value = GravingSpread.inked(i / 20F, j / 20F, 0.35F, 7);
                if (value >= 1)
                    inked++;
                else if (value <= 0)
                    bare++;
                if (GravingSpread.front(value) > 0)
                    front++;
            }
        assertThat(inked).isPositive();
        assertThat(bare).isPositive();
        assertThat(front).isPositive();
        assertThat(GravingSpread.front(0)).isZero();
        assertThat(GravingSpread.front(1)).isZero();
        assertThat(GravingSpread.front(0.5F)).isEqualTo(1);
    }
}
