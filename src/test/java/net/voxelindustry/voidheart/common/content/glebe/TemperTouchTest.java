package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class TemperTouchTest
{
    @Test
    void eachTemperDoesItsOwnThing()
    {
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var touch = new TemperTouch(temper, true, false);
            assertThat(touch.prick() > 0).as(temper + " pricks").isEqualTo(temper == THORNED);
            assertThat(touch.gnaw() > 0).as(temper + " gnaws").isEqualTo(temper == HUNGRY);
            assertThat(touch.starves()).as(temper + " starves").isEqualTo(temper == HUNGRY);
            assertThat(touch.slowness() > 0).as(temper + " slows").isEqualTo(temper == SNARING || temper == SOPORIFIC);
            assertThat(touch.weakens()).as(temper + " weakens").isEqualTo(temper == SOPORIFIC);
            assertThat(touch.drowses()).as(temper + " drowses").isEqualTo(temper == SOPORIFIC);
            assertThat(touch.mends()).as(temper + " mends").isEqualTo(temper == NOURISHING);
        }
    }

    @Test
    void ripeningSharpensTheTouch()
    {
        assertThat(new TemperTouch(THORNED, true, false).prick()).isGreaterThan(TemperTouch.grown(THORNED, false).prick());
        assertThat(new TemperTouch(SNARING, true, false).slowness()).isGreaterThan(TemperTouch.grown(SNARING, false).slowness());
        assertThat(TemperTouch.grown(HUNGRY, false).gnaw()).isZero();
        assertThat(TemperTouch.grown(SOPORIFIC, false).drowses()).isFalse();
    }

    /** One touch is always less than an Armed strike of the same temper. */
    @Test
    void aTouchIsWeakerThanAStrike()
    {
        for (boolean boss : new boolean[] { false, true })
        {
            assertThat(new TemperTouch(THORNED, true, boss).prick()).isLessThan(new HeadStrike(CARPET, THORNED, false).harm(boss));
            assertThat(new TemperTouch(HUNGRY, true, boss).gnaw()).isLessThan(new HeadStrike(CARPET, HUNGRY, false).harm(boss));
        }
    }

    @Test
    void aBossIsHardlyTouched()
    {
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var touch = new TemperTouch(temper, true, true);
            assertThat(touch.slowness()).isZero();
            assertThat(touch.weakens() || touch.drowses()).isFalse();
        }
        assertThat(new TemperTouch(THORNED, true, true).prick()).isEqualTo(GlebeBalance.THORN_PRICK_RIPE * GlebeBalance.STRIKE_BOSS_SHARE);
    }
}
