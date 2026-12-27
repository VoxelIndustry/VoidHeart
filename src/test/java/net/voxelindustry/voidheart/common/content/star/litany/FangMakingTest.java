package net.voxelindustry.voidheart.common.content.star.litany;

import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FangMakingTest
{
    private static Star star()
    {
        var star = new Star();
        star.kindleTo(1, 0);
        return star;
    }

    private static FangMaking of(StarTrait trait, double at)
    {
        var star = star();
        star.setTrait(trait, at);
        return FangMaking.of(star);
    }

    private static FangMaking of(Sin sin, int step)
    {
        var star = star();
        star.feedSin(sin, StarBalance.SIN_STEPS[step - 1]);
        return FangMaking.of(star);
    }

    @Test
    void anEvenStarMakesSevenAndForcesNothingMore()
    {
        var even = FangMaking.of(star());
        assertThat(even.fangs()).isEqualTo(7);
        assertThat(even.damage()).isEqualTo(2);
        assertThat(even.slowTicks()).isZero();
        assertThat(even.bleeds()).isFalse();
        assertThat(even.mends()).isZero();
        assertThat(even.draws()).isEqualTo(StarBalance.BRILLIANCE / 40);
        assertThat(even.givesBack()).isZero();
        assertThat(even.damageFor(0.1, 100_000)).isEqualTo(2);
    }

    @Test
    void weightChangesHowManyButNotHowStrongACastIs()
    {
        var even = FangMaking.of(star());
        var dense = of(StarTrait.WEIGHT, 1);
        var swollen = of(StarTrait.WEIGHT, -1);
        assertThat(dense.fangs()).isLessThan(even.fangs());
        assertThat(swollen.fangs()).isGreaterThan(even.fangs());
        for (var making : new FangMaking[] { dense, swollen })
            assertThat(making.fangs() * making.damage()).isCloseTo(even.fangs() * even.damage(), within(0.001F));
    }

    @Test
    void heatAndVoiceEachAddTheirOwn()
    {
        float burns = FangMaking.of(star()).burnSeconds();
        assertThat(of(StarTrait.HEAT, 1).burnSeconds()).isGreaterThan(burns);
        assertThat(of(StarTrait.HEAT, -1).slowTicks()).isPositive();
        assertThat(of(StarTrait.HEAT, -1).burnSeconds()).isEqualTo(burns);
        assertThat(of(StarTrait.VOICE, 1).bleeds()).isTrue();
        assertThat(of(StarTrait.VOICE, 1).mends()).isZero();
        assertThat(of(StarTrait.VOICE, -1).mends()).isPositive();
        // Not yet far enough out to count
        assertThat(of(StarTrait.HEAT, StarBalance.FAR - 0.01)).isEqualTo(FangMaking.of(star()));
    }

    @Test
    void prideStrikesHarderTheLongerItsCasterGoesUnhurt()
    {
        var proud = of(Sin.PRIDE, 3);
        assertThat(proud.damageFor(1, 0)).isEqualTo(proud.damage());
        assertThat(proud.damageFor(1, 600)).isBetween(proud.damage(), proud.damageFor(1, 1200));
        assertThat(proud.damageFor(1, 1200)).isCloseTo(proud.damage() * 1.45F, within(0.001F));
        assertThat(proud.damageFor(1, 100_000)).isEqualTo(proud.damageFor(1, 1200));
    }

    @Test
    void wrathStrikesHarderTheNearerItsCasterIsToDeath()
    {
        var wroth = of(Sin.WRATH, 3);
        assertThat(wroth.damageFor(1, 0)).isEqualTo(wroth.damage());
        assertThat(wroth.damageFor(0.5, 0)).isCloseTo(wroth.damage() * 1.3F, within(0.001F));
        assertThat(wroth.damageFor(0, 0)).isCloseTo(wroth.damage() * 1.6F, within(0.001F));
    }

    @Test
    void eachStepOfGluttonyAndSlothTakesAsItGives()
    {
        var even = FangMaking.of(star());
        FangMaking hungry = even, idle = even;
        for (int step = 1; step <= 3; step++)
        {
            var hungrier = of(Sin.GLUTTONY, step);
            assertThat(hungrier.draws()).isGreaterThan(hungry.draws());
            assertThat(hungrier.givesBack()).isGreaterThan(hungry.givesBack()).isLessThan(hungrier.draws());
            hungry = hungrier;
            var idler = of(Sin.SLOTH, step);
            assertThat(idler.lifeTicks()).isGreaterThan(idle.lifeTicks());
            assertThat(idler.riseEvery()).isGreaterThan(idle.riseEvery());
            idle = idler;
        }
    }
}
