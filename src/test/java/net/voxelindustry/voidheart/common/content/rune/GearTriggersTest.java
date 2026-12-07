package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class GearTriggersTest
{
    @Test
    void aBowStrikesOnlyAtFullDrawACrossbowAlways()
    {
        assertThat(GearTriggers.shotStrikes(true, true)).isTrue();
        assertThat(GearTriggers.shotStrikes(true, false)).isFalse();
        assertThat(GearTriggers.shotStrikes(false, false)).isTrue();
    }

    @Test
    void brinkAnswersOnlyOnTheStepBelowAThird()
    {
        assertThat(GearTriggers.crossesBrink(10, 5, 20)).isTrue();
        // Already below it, or just reaching it, doesn't answer again
        assertThat(GearTriggers.crossesBrink(6, 4, 20)).isFalse();
        assertThat(GearTriggers.crossesBrink(10, 7, 20)).isFalse();
        // A killing blow is past answering
        assertThat(GearTriggers.crossesBrink(10, 0, 20)).isFalse();
    }

    @Test
    void piecesRestBetweenAnswersBrinkLongest()
    {
        assertThat(GearTriggers.rested(100, 100)).isTrue();
        assertThat(GearTriggers.rested(99, 100)).isFalse();
        assertThat(GearTriggers.rest(BRINK)).isGreaterThan(GearTriggers.rest(WOUND));
        assertThat(GearTriggers.rest(FALL)).isEqualTo(GearTriggers.rest(WOUND));
    }

    @Test
    void aBareSlateIsReadForTheCarrierOfItsTrigger()
    {
        assertThat(RuneHolders.meantFor(rune(new Placement(STRIKE, 3, 3, 0)))).isEqualTo(RuneCarrier.WEAPON);
        assertThat(RuneHolders.meantFor(rune(new Placement(KILL, 2, 2, 0)))).isEqualTo(RuneCarrier.WEAPON);
        assertThat(RuneHolders.meantFor(rune(new Placement(WOUND, 3, 3, 0)))).isEqualTo(RuneCarrier.ARMOR);
        assertThat(RuneHolders.meantFor(rune(new Placement(FALL, 2, 2, 0)))).isEqualTo(RuneCarrier.ARMOR);
        assertThat(RuneHolders.meantFor(rune(new Placement(FIERY, 0, 0, 0)))).isEqualTo(RuneCarrier.STAFF);
        assertThat(RuneHolders.meantFor(rune(new Placement(TREAD, 3, 3, 0)))).isEqualTo(RuneCarrier.FACE);
        // A trigger none of them offer, such as a complex's, is judged as a staff would, which names it foreign
        assertThat(RuneHolders.meantFor(rune(new Placement(ANSWER, 3, 3, 0)))).isEqualTo(RuneCarrier.STAFF);
    }

    @Test
    void aStrikeRuneReadsOnAWeaponButNotOnArmor()
    {
        var strike = rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 0, 2, 0), new Placement(STRIKE, 2, 2, 0));
        assertThat(RuneEffects.resolve(strike, RuneCarrier.WEAPON)).isEqualTo(RuneEffects.Cast.of(FIERY, TOUCH));
        assertThat(RuneEffects.resolve(strike, RuneCarrier.ARMOR)).isNull();
        var wound = rune(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 0, 2, 0), new Placement(WOUND, 2, 2, 0));
        assertThat(RuneEffects.resolve(wound, RuneCarrier.ARMOR)).isEqualTo(RuneEffects.Cast.of(STILLNESS, TOUCH));
    }

    private static Rune rune(Placement... placements)
    {
        return new Rune(SlateSize.LESSER, List.of(placements));
    }

    @Test
    void aLandingAnswersFallFromHighEnoughHurtOrNot()
    {
        assertThat(GearTriggers.landsHard(RuneBalance.FALL_MIN_DISTANCE)).isTrue();
        assertThat(GearTriggers.landsHard(RuneBalance.FALL_MIN_DISTANCE - 0.5)).isFalse();
        assertThat(GearTriggers.landsHard(20)).isTrue();
    }
}
