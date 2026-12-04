package net.voxelindustry.voidheart.common.content.sin;

import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuneTemperamentTest
{
    @Test
    void eachSinHasItsKindredElement()
    {
        assertThat(RuneTemperament.kindred(Sin.WRATH)).isEqualTo(Glyph.FIERY);
        assertThat(RuneTemperament.kindred(Sin.SLOTH)).isEqualTo(Glyph.STILLNESS);
        assertThat(RuneTemperament.kindred(Sin.GLUTTONY)).isEqualTo(Glyph.SUFFERING);
        assertThat(RuneTemperament.kindred(Sin.GREED)).isEqualTo(Glyph.CONTRAVOID);
        assertThat(RuneTemperament.kindred(Sin.PRIDE)).isEqualTo(Glyph.VOID);
    }

    @Test
    void prideGrowsWithTheStreakUpToTheBladesStacks()
    {
        assertThat(RuneTemperament.prideStrength(0, 1)).isEqualTo(1);
        assertThat(RuneTemperament.prideStrength(3, 1)).isGreaterThan(RuneTemperament.prideStrength(2, 1));
        int cap = SinTemperament.prideMaxStacks(1);
        assertThat(RuneTemperament.prideStrength(cap + 10, 1)).isEqualTo(RuneTemperament.prideStrength(cap, 1));
        // A devoted wielder gets more from each answer
        assertThat(RuneTemperament.prideStrength(3, 1)).isGreaterThan(RuneTemperament.prideStrength(3, 0));
    }

    @Test
    void prideFaltersOnlyOnceDevoted()
    {
        assertThat(RuneTemperament.prideFalterTicks(0)).isZero();
        assertThat(RuneTemperament.prideFalterTicks(SinBalance.PRIDE_RUNE_FALTER_FROM - 0.01F)).isZero();
        assertThat(RuneTemperament.prideFalterTicks(SinBalance.PRIDE_RUNE_FALTER_FROM)).isEqualTo(SinBalance.PRIDE_RUNE_FALTER_NOVICE);
        assertThat(RuneTemperament.prideFalterTicks(1)).isEqualTo(SinBalance.PRIDE_RUNE_FALTER_DEVOTED);
    }

    @Test
    void wrathAnswersHarderTheLowerTheHealth()
    {
        assertThat(RuneTemperament.wrathStrength(20, 20, 1)).isEqualTo(1);
        assertThat(RuneTemperament.wrathStrength(4, 20, 1)).isGreaterThan(RuneTemperament.wrathStrength(10, 20, 1));
        assertThat(RuneTemperament.wrathKindredBurn(1)).isGreaterThan(RuneTemperament.wrathKindredBurn(0)).isGreaterThan(1);
    }

    @Test
    void slothCostsMoreWhileSprintingAndRefillsMoreWhenDevoted()
    {
        assertThat(RuneTemperament.slothCost(10, false, 1)).isEqualTo(10);
        assertThat(RuneTemperament.slothCost(10, true, 0)).isGreaterThan(10);
        assertThat(RuneTemperament.slothCost(10, true, 1)).isEqualTo(20);
        assertThat(RuneTemperament.slothRefill(1)).isGreaterThan(RuneTemperament.slothRefill(0));
        assertThat(RuneTemperament.slothKindredHold(1)).isEqualTo(2);
    }

    @Test
    void devotionGetsMoreAndPaysMoreForGluttonyAndGreed()
    {
        assertThat(RuneTemperament.gluttonyFood(1)).isGreaterThan(RuneTemperament.gluttonyFood(0));
        assertThat(RuneTemperament.greedCreditCooldown(1)).isLessThan(RuneTemperament.greedCreditCooldown(0));
        assertThat(RuneTemperament.greedDebtTicks(1)).isGreaterThan(RuneTemperament.greedDebtTicks(0));
    }

    @Test
    void aColourScalesBurnHoldAndDamage()
    {
        var colour = new RuneColour(1.5F, 2, 1);
        assertThat(colour.burnSeconds(4)).isEqualTo(12);
        assertThat(colour.holdTicks(100)).isEqualTo(150);
        assertThat(colour.damage(2)).isEqualTo(3);
        assertThat(RuneColour.PLAIN.holdTicks(30)).isEqualTo(30);
    }
}
