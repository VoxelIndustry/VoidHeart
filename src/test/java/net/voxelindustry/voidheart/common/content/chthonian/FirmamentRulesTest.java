package net.voxelindustry.voidheart.common.content.chthonian;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FirmamentRulesTest
{
    @Test
    void theWholeSetHalvesCorruption()
    {
        assertThat(FirmamentRules.corruptionFactor(0)).isEqualTo(1F);
        assertThat(FirmamentRules.corruptionFactor(1)).isCloseTo(0.875F, within(1e-6F));
        assertThat(FirmamentRules.corruptionFactor(4)).isCloseTo(0.5F, within(1e-6F));
        assertThat(FirmamentRules.corruptionFactor(9)).isCloseTo(0.5F, within(1e-6F));
    }

    @Test
    void runesFillWithinTheirTimeAndNeverPastFull()
    {
        assertThat(FirmamentRules.runeRefill(0, 0)).isZero();
        assertThat(FirmamentRules.runeRefill(400, 400)).isZero();
        assertThat(FirmamentRules.runeRefill(399, 400)).isEqualTo(1);
        assertThat(FirmamentRules.runeRefill(0, 6000)).isEqualTo(10);
        assertThat(FirmamentRules.runeRefill(5995, 6000)).isEqualTo(5);

        for (int capacity : new int[]{400, 1000, 6000})
        {
            int charge = 0;
            int seconds = 0;
            while (charge < capacity)
            {
                charge += FirmamentRules.runeRefill(charge, capacity);
                seconds++;
            }
            assertThat(charge).isEqualTo(capacity);
            assertThat(seconds).as("seconds to fill %d", capacity).isLessThanOrEqualTo(ChthonianBalance.RUNE_FILL_SECONDS);
        }
    }

    /** 26.3's armour rule, as CombatRules.getDamageAfterAbsorb applies it, then Protection IV on every piece. */
    private static double felt(double damage, double armor, double toughness)
    {
        double realArmor = Math.clamp(armor - damage / (2 + toughness / 4), armor * 0.2, 20);
        return damage * (1 - realArmor / 25) * (1 - 0.64);
    }

    @Test
    void chthonianTurnsTheUnderwaysHeavyBlows()
    {
        double armor = ChthonianBalance.HELMET_ARMOR + ChthonianBalance.CHESTPLATE_ARMOR + ChthonianBalance.LEGGINGS_ARMOR + ChthonianBalance.BOOTS_ARMOR;
        double toughness = ChthonianBalance.TOUGHNESS * 4;
        assertThat(armor).isEqualTo(24);
        assertThat(toughness).isEqualTo(16);

        // A refitted cart on Hard, and the Convoy's bite on Hard, through netherite then Chthonian
        assertThat(felt(66, 20, 12)).isCloseTo(17.3, within(0.1));
        assertThat(felt(66, armor, toughness)).isCloseTo(11.4, within(0.1));
        assertThat(felt(75, armor, toughness)).isCloseTo(14.6, within(0.1));
        // An automaton's lance on Normal lands about half as hard
        assertThat(felt(32, armor, toughness) / felt(32, 20, 12)).isLessThan(0.6);
    }
}
