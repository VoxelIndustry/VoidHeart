package net.voxelindustry.voidheart.common.content.star.litany;

import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MouthMakingTest
{
    private static Star star()
    {
        var star = new Star();
        star.kindleTo(1, 0);
        return star;
    }

    private static MouthMaking of(StarTrait trait, double at)
    {
        var star = star();
        star.setTrait(trait, at);
        return MouthMaking.of(star);
    }

    private static MouthMaking of(Sin sin, int step)
    {
        var star = star();
        star.feedSin(sin, StarBalance.SIN_STEPS[step - 1]);
        return MouthMaking.of(star);
    }

    @Test
    void anEvenStarOpensInTwoSecondsAndPoursForSix()
    {
        var even = MouthMaking.of(star());
        assertThat(even.opensFor()).isEqualTo(40);
        assertThat(even.pours()).isEqualTo(120);
        assertThat(even.draws()).isCloseTo(StarBalance.BRILLIANCE / 6, within(0.001));
        assertThat(even.slowTicks()).isZero();
        assertThat(even.bleeds()).isFalse();
        assertThat(even.mends()).isZero();
        assertThat(even.givesBack()).isZero();
        assertThat(even.damageFor(0.1, 100_000)).isEqualTo(even.damage());
    }

    @Test
    void aDenseStarPoursNarrowAndStrongAndASwollenOneWideAndLight()
    {
        var even = MouthMaking.of(star());
        var dense = of(StarTrait.WEIGHT, 1);
        var swollen = of(StarTrait.WEIGHT, -1);
        assertThat(dense.radius()).isLessThan(even.radius());
        assertThat(dense.damage()).isGreaterThan(even.damage());
        assertThat(swollen.radius()).isGreaterThan(even.radius());
        assertThat(swollen.damage()).isLessThan(even.damage());
    }

    @Test
    void heatAndVoiceEachAddTheirOwn()
    {
        float burns = MouthMaking.of(star()).burnSeconds();
        assertThat(of(StarTrait.HEAT, 1).burnSeconds()).isGreaterThan(burns);
        assertThat(of(StarTrait.HEAT, -1).slowTicks()).isPositive();
        assertThat(of(StarTrait.VOICE, 1).bleeds()).isTrue();
        assertThat(of(StarTrait.VOICE, -1).mends()).isPositive();
    }

    @Test
    void prideAndWrathBurnHarder()
    {
        var proud = of(Sin.PRIDE, 3);
        assertThat(proud.damageFor(1, 0)).isEqualTo(proud.damage());
        assertThat(proud.damageFor(1, 1200)).isCloseTo(proud.damage() * 1.45F, within(0.001F));
        var wroth = of(Sin.WRATH, 3);
        assertThat(wroth.damageFor(1, 0)).isEqualTo(wroth.damage());
        assertThat(wroth.damageFor(0, 0)).isCloseTo(wroth.damage() * 1.6F, within(0.001F));
    }

    @Test
    void eachStepOfGluttonyAndSlothTakesAsItGives()
    {
        MouthMaking hungry = MouthMaking.of(star()), idle = hungry;
        for (int step = 1; step <= 3; step++)
        {
            var hungrier = of(Sin.GLUTTONY, step);
            assertThat(hungrier.draws()).isGreaterThan(hungry.draws()).isLessThan(StarBalance.BRILLIANCE);
            assertThat(hungrier.givesBack()).isGreaterThan(hungry.givesBack()).isLessThan(hungrier.draws());
            hungry = hungrier;
            var idler = of(Sin.SLOTH, step);
            assertThat(idler.pours()).isGreaterThan(idle.pours());
            assertThat(idler.opensFor()).isGreaterThan(idle.opensFor());
            idle = idler;
        }
    }

    @Test
    void itRestsLongerThanItPours()
    {
        var idlest = of(Sin.SLOTH, 3);
        assertThat(idlest.opensFor() + idlest.pours()).isLessThan(FuriousSunMouthLitany.COOLDOWN);
        assertThat(MouthMaking.BURNS_EVERY).isGreaterThanOrEqualTo(10);
    }

    @Test
    void itTurnsAsFastHoweverFarItHasToGo()
    {
        var south = new Vec3(0, 0, 1);
        for (var to : new Vec3[] {new Vec3(1, 0, 0), new Vec3(1, 0, 1).normalize(), new Vec3(0.1, 0, -1).normalize(), new Vec3(0, 0, -1), new Vec3(0, 1, 0)})
        {
            var turned = MouthMaking.turned(south, to, MouthMaking.TURN);
            assertThat(Math.acos(turned.dot(south))).isCloseTo(MouthMaking.TURN, within(1e-4));
            assertThat(turned.length()).isCloseTo(1, within(1e-4));
        }
        // From straight down to straight up, where turning round the upright leads nowhere
        for (var from : new Vec3[] {new Vec3(0, -1, 0), new Vec3(0, 1, 0), new Vec3(0.6, 0.8, 0)})
        {
            var turned = MouthMaking.turned(from, from.scale(-1), MouthMaking.TURN);
            assertThat(Math.acos(turned.dot(from))).isCloseTo(MouthMaking.TURN, within(1e-4));
            assertThat(turned.length()).isCloseTo(1, within(1e-4));
        }
        var near = new Vec3(0.01, 0, 1).normalize();
        assertThat(MouthMaking.turned(south, near, MouthMaking.TURN)).isEqualTo(near);
    }
}
