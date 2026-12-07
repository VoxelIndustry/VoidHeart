package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneTemperingTest
{
    @Test
    void anUntemperedRuneIsPlain()
    {
        assertThat(RuneTempering.of(Set.of(), false)).isEqualTo(RuneTempering.PLAIN);
        assertThat(RuneTempering.of(Set.of(), true)).isEqualTo(RuneTempering.PLAIN);
    }

    @Test
    void searingIsStrongerAndShorterAndRestsLonger()
    {
        var searing = RuneTempering.of(Set.of(SEARING), false);
        assertThat(searing.strength()).isGreaterThan(1);
        assertThat(searing.duration()).isLessThan(1);
        assertThat(searing.rest()).isGreaterThan(1);
        assertThat(searing.ticks(100)).isLessThan(100);
    }

    @Test
    void stillLingersAndIsSlowerToLand()
    {
        var still = RuneTempering.of(Set.of(STILL), false);
        assertThat(still.duration()).isGreaterThan(1);
        assertThat(still.speed()).isLessThan(1);
        assertThat(still.strength()).isEqualTo(1);
    }

    @Test
    void wrungDrinksBackHarm()
    {
        assertThat(RuneTempering.PLAIN.wrung()).isZero();
        assertThat(RuneTempering.of(Set.of(WRUNG), false).wrung()).isEqualTo(RuneBalance.WRUNG_CHARGE_PER_HARM);
    }

    @Test
    void deepReachesFurtherAndIsAGiftAndAFlaw()
    {
        var inVoid = RuneTempering.of(Set.of(DEEP), true);
        var outside = RuneTempering.of(Set.of(DEEP), false);
        assertThat(inVoid.range()).isGreaterThan(1).isEqualTo(outside.range());
        assertThat(inVoid.reach(10)).isGreaterThan(10);
        assertThat(inVoid.strength()).isGreaterThan(1);
        assertThat(outside.strength()).isLessThan(1);
    }

    @Test
    void scouredDoesNoHarmAndClearSpares()
    {
        assertThat(RuneTempering.of(Set.of(SCOURED), false).harms()).isFalse();
        assertThat(RuneTempering.PLAIN.harms()).isTrue();
        assertThat(RuneTempering.of(Set.of(CLEAR), false).spares()).isTrue();
        assertThat(RuneTempering.PLAIN.spares()).isFalse();
    }

    @Test
    void fouledIsStrongerAndCorrupts()
    {
        var fouled = RuneTempering.of(Set.of(FOULED), false);
        assertThat(fouled.strength()).isGreaterThan(1);
        assertThat(fouled.corruption()).isEqualTo(RuneBalance.FOULED_CORRUPTION);
        assertThat(RuneTempering.PLAIN.corruption()).isZero();
    }

    @Test
    void tempersCombine()
    {
        var both = RuneTempering.of(Set.of(SEARING, FOULED), false);
        assertThat(both.strength()).isEqualTo(RuneBalance.SEARING_STRENGTH * RuneBalance.FOULED_STRENGTH);
        var lingering = RuneTempering.of(Set.of(SEARING, STILL), false);
        assertThat(lingering.duration()).isEqualTo(RuneBalance.SEARING_DURATION * RuneBalance.STILL_DURATION);
    }

    @Test
    void aSearingRuneRestsTheStaffLonger()
    {
        var plain = new Rune(SlateSize.LESSER, java.util.List.of(new Rune.Placement(FIERY, 0, 0, 0), new Rune.Placement(TOUCH, 2, 0, 0)));
        var searing = plain.with(new Rune.Placement(SEARING, 0, 1, 0));
        int base = RuneBalance.COOLDOWN_BASE + RuneBalance.COOLDOWN_PER_WEIGHT * searing.weight();
        assertThat(RuneBalance.cooldown(searing)).isEqualTo(Math.round(base * RuneBalance.SEARING_REST));
        assertThat(RuneBalance.cooldown(plain)).isEqualTo(RuneBalance.COOLDOWN_BASE + RuneBalance.COOLDOWN_PER_WEIGHT * plain.weight());
    }

    @Test
    void anOfferingCostsExperienceForTheChargeOthersDraw()
    {
        assertThat(RunePayment.experience(0)).isZero();
        assertThat(RunePayment.experience(25)).isEqualTo((int) Math.ceil(25 * RuneBalance.OFFERING_POINTS_PER_CHARGE));
        assertThat(RunePayment.experience(25)).isPositive();
    }
}
