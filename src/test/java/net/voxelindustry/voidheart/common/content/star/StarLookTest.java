package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.JsonOps;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StarLookTest
{
    private static final long NOW = 1_000;

    private static Star lit()
    {
        var star = new Star();
        star.kindleTo(1, NOW);
        return star;
    }

    private static float radius(int size, double weight)
    {
        var star = lit();
        star.setSize(size);
        star.setTrait(StarTrait.WEIGHT, weight);
        return StarLook.of(star, NOW).radius();
    }

    @Test
    void aLargerOrALighterStarLooksLargerAndAllFitTheirMouth()
    {
        for (int size = 0; size < StarBalance.GROWTH.length; size++)
        {
            assertThat(radius(size, 1)).isLessThan(radius(size, 0));
            assertThat(radius(size, 0)).isLessThan(radius(size, -1));
            assertThat(radius(size, -1)).isLessThan(NurseryLayout.MOUTH / 2F - 0.5F);
            if (size > 0)
                assertThat(radius(size, 0)).isGreaterThan(radius(size - 1, 0));
        }
    }

    @Test
    void aSeedIsABeadHoweverItIsKindled()
    {
        var star = new Star();
        var cold = StarLook.of(star, NOW);
        star.kindleTo(0.9, NOW);
        var hot = StarLook.of(star, NOW);
        assertThat(cold.lit()).isFalse();
        assertThat(cold.kindled()).isZero();
        assertThat(hot.kindled()).isGreaterThan(0.8F);
        assertThat(cold.radius()).isLessThan(hot.radius());
        assertThat(hot.radius()).isLessThan(radius(0, 1));
    }

    @Test
    void onlySinsPastATasteStainIt()
    {
        var star = lit();
        star.feedSin(Sin.WRATH, StarBalance.SIN_STEPS[0] - 1);
        star.feedSin(Sin.PRIDE, StarBalance.SIN_STEPS[1]);
        assertThat(StarLook.of(star, NOW).stains()).containsExactly(new StarLook.Stain(Sin.PRIDE, 2));
    }

    @Test
    void aMouthOntoItIsToldAllThatShowsOfALitStar()
    {
        var star = lit();
        star.setSize(3);
        star.setTrait(StarTrait.HEAT, 0.6);
        star.setTrait(StarTrait.VOICE, -0.4);
        star.feedSin(Sin.values()[Sin.values().length - 1], StarBalance.SIN_STEPS[2]);
        star.feedSin(Sin.values()[0], StarBalance.SIN_STEPS[0]);
        var look = StarLook.of(star, NOW);
        assertThat(look.stains()).hasSize(2);
        var told = StarLook.lit(look.heat(), look.weight(), look.voice(), look.brightness(), look.marks());
        assertThat(told.stains()).isEqualTo(look.stains());
        assertThat(told.size()).isEqualTo(look.size());
        assertThat(told.radius()).isEqualTo(look.radius());
        assertThat(told.lit()).isTrue();
    }

    @Test
    void aStarLeftAloneLooksTheSameAndComesThroughItsCodec()
    {
        var star = lit();
        star.setTrait(StarTrait.HEAT, -0.7);
        star.feedSin(Sin.GREED, StarBalance.SIN_STEPS[2]);
        var look = StarLook.of(star, NOW);
        assertThat(StarLook.of(star, NOW + 5_000)).isEqualTo(look);
        var written = StarLook.CODEC.encodeStart(JsonOps.INSTANCE, look).getOrThrow();
        assertThat(StarLook.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow()).isEqualTo(look);
    }
}
