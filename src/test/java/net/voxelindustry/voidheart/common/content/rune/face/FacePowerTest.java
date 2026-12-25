package net.voxelindustry.voidheart.common.content.rune.face;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class FacePowerTest
{
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-00000000beef");

    private static final Rune FIERY_TREAD = new Rune(SlateSize.LESSER,
            List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(TREAD, 3, 0, 0)));

    @Test
    void anAnswerDrawsItsCastCostAndAShortChargeDrawsNothing()
    {
        int cost = RuneBalance.castCost(FIERY_TREAD);
        var power = new FacePower(3, OWNER, Map.of(FIERY, cost + 1));

        assertThat(power.pay(FIERY_TREAD)).isTrue();
        assertThat(power.charge(FIERY)).isEqualTo(1);
        assertThat(power.canPay(FIERY_TREAD)).isFalse();
        assertThat(power.pay(FIERY_TREAD)).isFalse();
        assertThat(power.charge(FIERY)).isEqualTo(1);
    }

    @Test
    void chargeOfAnotherElementPaysNothing()
    {
        var power = new FacePower(0, OWNER, Map.of(STILLNESS, RuneBalance.FACE_CHARGE));

        assertThat(power.canPay(FIERY_TREAD)).isFalse();
    }

    @Test
    void fillingStopsAtCapacity()
    {
        var power = new FacePower(0, OWNER, Map.of(FIERY, RuneBalance.FACE_CHARGE - 10));

        assertThat(power.spaceFor(FIERY, FacePower.capacity(1))).isEqualTo(10);
        assertThat(power.fill(FIERY, 25, FacePower.capacity(1))).isEqualTo(10);
        assertThat(power.charge(FIERY)).isEqualTo(RuneBalance.FACE_CHARGE);
        assertThat(FacePower.capacity(3)).isEqualTo(3 * RuneBalance.FACE_CHARGE);
    }

    @Test
    void onlyElementsHoldCharge()
    {
        var power = new FacePower(0, OWNER, Map.of(TOUCH, 50, FIERY, 0, VOID, 20));

        assertThat(power.charge(TOUCH)).isZero();
        assertThat(power.charge(VOID)).isEqualTo(20);
    }

    @Test
    void aRuinsPaysForEverythingAndTakesNothingIn()
    {
        var power = FacePower.ruin();

        assertThat(power.ruined()).isTrue();
        assertThat(power.pay(FIERY_TREAD)).isTrue();
        assertThat(power.canPay(FIERY_TREAD)).isTrue();
        assertThat(power.spaceFor(FIERY, FacePower.capacity(1))).isZero();
        assertThat(power.fill(FIERY, 25, FacePower.capacity(1))).isZero();
        assertThat(power.fillInk(25, FacePower.inkCapacity(1))).isZero();
        assertThat(power.withComplex(4).ruined()).isTrue();
        assertThat(new FacePower(0, OWNER, Map.of()).ruined()).isFalse();
    }

    @Test
    void itKeepsItsOwnerAndChargeWhenSaved()
    {
        var power = new FacePower(7, OWNER, Map.of(FIERY, 120, OFFERING, 30));
        var saved = FacePower.CODEC.encodeStart(JavaOps.INSTANCE, power).getOrThrow();
        var loaded = FacePower.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow();

        assertThat(loaded.complex()).isEqualTo(7);
        assertThat(loaded.owner()).isEqualTo(OWNER);
        assertThat(loaded.charge(FIERY)).isEqualTo(120);
        assertThat(loaded.charge(OFFERING)).isEqualTo(30);
        assertThat(loaded.withComplex(9).complex()).isEqualTo(9);
    }

    @Test
    void inkPaysFirstAndLeavesTheChargeUntilItRunsShort()
    {
        int cost = RuneBalance.castCost(FIERY_TREAD);
        var power = new FacePower(0, OWNER, Map.of(FIERY, cost), cost + 3);

        assertThat(power.inked()).isTrue();
        assertThat(power.pay(FIERY_TREAD)).isTrue();
        assertThat(power.ink()).isEqualTo(3);
        assertThat(power.charge(FIERY)).isEqualTo(cost);
        assertThat(power.pay(FIERY_TREAD)).isTrue();
        assertThat(power.ink()).isEqualTo(3);
        assertThat(power.charge(FIERY)).isZero();
        assertThat(power.canPay(FIERY_TREAD)).isFalse();
    }

    @Test
    void inkPaysARuneOfAnyElementAndStopsAtCapacity()
    {
        var power = new FacePower(0, OWNER, Map.of(STILLNESS, RuneBalance.FACE_CHARGE));

        assertThat(power.inked()).isFalse();
        assertThat(power.fillInk(RuneBalance.BLOOD_INK, FacePower.inkCapacity(1))).isEqualTo(RuneBalance.BLOOD_INK);
        assertThat(power.fillInk(RuneBalance.BLOOD_INK, FacePower.inkCapacity(1))).isZero();
        assertThat(power.canPay(FIERY_TREAD)).isTrue();
        assertThat(FacePower.inkCapacity(3)).isEqualTo(3 * RuneBalance.BLOOD_INK);
    }

    @Test
    void itKeepsItsInkWhenSavedAndMoved()
    {
        var power = new FacePower(7, OWNER, Map.of(FIERY, 120), 450);
        var loaded = FacePower.CODEC.parse(JavaOps.INSTANCE, FacePower.CODEC.encodeStart(JavaOps.INSTANCE, power).getOrThrow()).getOrThrow();

        assertThat(loaded.ink()).isEqualTo(450);
        assertThat(loaded.withComplex(9).ink()).isEqualTo(450);
        assertThat(FacePower.CODEC.parse(JavaOps.INSTANCE, FacePower.CODEC.encodeStart(JavaOps.INSTANCE, new FacePower(1, OWNER, Map.of())).getOrThrow())
                .getOrThrow().ink()).isZero();
    }
}
