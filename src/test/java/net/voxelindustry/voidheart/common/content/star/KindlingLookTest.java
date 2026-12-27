package net.voxelindustry.voidheart.common.content.star;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class KindlingLookTest
{
    private static final float SEED = 0.4F;
    private static final float STAR = 1;

    @Test
    void aSeedShrinksToNothingHoldsABeatAndOpensIntoAStar()
    {
        assertThat(StarIgnition.radius(0, SEED, STAR)).isEqualTo(SEED);
        for (double age = 0.5; age < StarIgnition.TICKS; age += 0.5)
        {
            float before = StarIgnition.radius(age - 0.5, SEED, STAR);
            float now = StarIgnition.radius(age, SEED, STAR);
            assertThat(now).isBetween(0F, STAR * 1.25F);
            assertThat(Math.abs(now - before)).as("jump at %s", age).isLessThan(0.16F);
            if (age >= StarIgnition.SHRUNK && age < StarIgnition.OPENS)
                assertThat(now).isZero();
        }
        assertThat(StarIgnition.radius(StarIgnition.TICKS, SEED, STAR)).isCloseTo(STAR, within(0.001F));
        assertThat(StarIgnition.white(StarIgnition.TICKS)).isZero();
        assertThat(StarIgnition.climb(StarIgnition.OPENS)).isZero();
        assertThat(StarIgnition.climb(StarIgnition.TICKS)).isEqualTo(1);
    }

    @Test
    void aBeamGrowsAndLetsGoFromTheLanceDown()
    {
        assertThat(KindlingBeam.up(0).stands()).isFalse();
        assertThat(KindlingBeam.up(KindlingBeam.FORMS)).isEqualTo(new KindlingBeam(0, 1));
        var cut = KindlingBeam.cut(KindlingBeam.SPUTTERS + KindlingBeam.LETS_GO / 2.0, 1, true);
        assertThat(cut.from()).isEqualTo(0.5F);
        assertThat(cut.to()).isEqualTo(1);
        assertThat(KindlingBeam.cut(KindlingBeam.SPUTTERS + KindlingBeam.LETS_GO, 1, true).stands()).isFalse();
        assertThat(KindlingBeam.cut(1, 1, true).stands()).as("sputtering").isFalse();
        assertThat(KindlingBeam.cut(2, 1, true).stands()).isTrue();
        // Cut before it reached the seed, it never does
        assertThat(KindlingBeam.cut(3, 0.2F, false).stands()).isFalse();
    }

    @Test
    void itIsWiderAsTheSeedKindles()
    {
        assertThat(KindlingBeam.width(0)).isEqualTo(2);
        assertThat(KindlingBeam.width(0.5F)).isEqualTo(4);
        assertThat(KindlingBeam.width(1)).isEqualTo(6);
    }
}
