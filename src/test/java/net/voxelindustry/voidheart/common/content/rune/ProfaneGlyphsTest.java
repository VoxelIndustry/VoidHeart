package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The profane glyphs the Deities teach: each doubles a ley glyph of its own part, is paid in corruption when laid, and corrupts its user every time its rune
 * answers.
 */
class ProfaneGlyphsTest
{
    private static final List<Glyph> DEITIES = List.of(HUNGER, TEETH, GULLET, GLUT);

    @Test
    void eachDoublesALeyGlyphOfItsOwnPart()
    {
        for (var glyph : DEITIES)
        {
            var counterpart = glyph.counterpart();
            assertThat(counterpart).as("%s doubles a glyph", glyph).isNotNull();
            assertThat(counterpart.role()).as("%s doubles a glyph of its part", glyph).isEqualTo(glyph.role());
            assertThat(counterpart.profane()).as("%s doubles a ley glyph", glyph).isFalse();
            assertThat(glyph.ley()).isEqualTo(counterpart);
            assertThat(glyph.profane()).isTrue();
        }
        assertThat(List.of(HUNGER, GULLET, GLUT, TEETH).stream().map(Glyph::counterpart)).containsExactly(SUFFERING, BURST, KILL, SEARING);
    }

    @Test
    void leyGlyphsStandForThemselves()
    {
        for (var glyph : Glyph.values())
        {
            if (DEITIES.contains(glyph))
                continue;
            assertThat(glyph.counterpart()).as("%s doubles nothing", glyph).isNull();
            assertThat(glyph.ley()).isEqualTo(glyph);
            assertThat(glyph.profane()).as("%s is profane", glyph).isEqualTo(glyph == FOULED);
        }
    }

    @Test
    void theyAreLaidInCorruptionAndWeighNoMoreThanTheirDoubles()
    {
        for (var glyph : DEITIES)
        {
            assertThat(RuneBalance.cost(glyph)).as("%s's price", glyph).isEqualTo(new RuneBalance.Cost(RuneBalance.Payment.CORRUPTION, RuneBalance.PROFANE_LAYING));
            assertThat(glyph.weight()).as("%s's weight", glyph).isLessThanOrEqualTo(glyph.counterpart().weight());
            // Each has a shape of its own, wider than a single cell
            assertThat(glyph.shape().size()).as("%s's cells", glyph).isGreaterThan(1);
        }
        assertThat(RuneBalance.cost(FOULED).payment()).isEqualTo(RuneBalance.Payment.SHARD);
    }

    @Test
    void everyProfaneGlyphInARuneCorruptsItsUser()
    {
        var plain = new Rune(SlateSize.GREATER, List.of(new Placement(SUFFERING, 0, 0, 0), new Placement(BURST, 2, 1, 0)));
        assertThat(RuneBalance.corruption(plain)).isZero();
        var fouled = plain.with(new Placement(FOULED, 0, 3, 0));
        assertThat(RuneBalance.corruption(fouled)).isEqualTo(RuneBalance.FOULED_CORRUPTION);
        var hunger = new Rune(SlateSize.GREATER, List.of(new Placement(HUNGER, 0, 0, 0), new Placement(GULLET, 2, 2, 0)));
        assertThat(RuneBalance.corruption(hunger)).isEqualTo(2 * RuneBalance.PROFANE_CORRUPTION);
    }

    @Test
    void teethBitesHarderThanSearingWithoutRestingLonger()
    {
        var teeth = RuneTempering.of(Set.of(TEETH), false);
        assertThat(teeth.strength()).isEqualTo(RuneBalance.TEETH_STRENGTH).isGreaterThan(RuneBalance.SEARING_STRENGTH);
        assertThat(teeth.bites()).isTrue();
        assertThat(teeth.rest()).isEqualTo(1);
        assertThat(teeth.duration()).isEqualTo(1);
        assertThat(teeth.corruption()).isEqualTo(RuneBalance.PROFANE_CORRUPTION);
        assertThat(RuneTempering.PLAIN.bites()).isFalse();
        assertThat(RuneTempering.of(Set.of(TEETH, FOULED), false).corruption()).isEqualTo(RuneBalance.PROFANE_CORRUPTION + RuneBalance.FOULED_CORRUPTION);

        var bitten = new Rune(SlateSize.LESSER, List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(TEETH, 0, 1, 0)));
        var searing = new Rune(SlateSize.LESSER, List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0)));
        assertThat(RuneGrammar.reads(bitten, RuneCarrier.STAFF)).isTrue();
        assertThat(RuneBalance.cooldown(bitten)).isLessThan(RuneBalance.cooldown(searing));
    }

    @Test
    void glutGrowsWithEachKillOfASpreeUpToItsCap()
    {
        assertThat(RuneBalance.glutStrength(1)).isEqualTo(1);
        assertThat(RuneBalance.glutStrength(2)).isEqualTo(1 + RuneBalance.GLUT_STEP);
        assertThat(RuneBalance.glutStrength(3)).isGreaterThan(RuneBalance.glutStrength(2));
        float most = 1 + RuneBalance.GLUT_STEP * RuneBalance.GLUT_MAX_STEPS;
        assertThat(RuneBalance.glutStrength(RuneBalance.GLUT_MAX_STEPS + 1)).isEqualTo(most);
        assertThat(RuneBalance.glutStrength(100)).isEqualTo(most);
    }

    @Test
    void glutAnswersOnlyOnBlades()
    {
        for (var carrier : RuneCarrier.values())
            assertThat(carrier.triggers().contains(GLUT)).as("%s offers Glut", carrier).isEqualTo(carrier == RuneCarrier.WEAPON);
        var blade = new Rune(SlateSize.GREATER, List.of(new Placement(HUNGER, 0, 0, 0), new Placement(TOUCH, 3, 0, 0), new Placement(GLUT, 2, 1, 0)));
        assertThat(RuneGrammar.reads(blade, RuneCarrier.WEAPON)).isTrue();
        assertThat(RuneHolders.meantFor(blade)).isEqualTo(RuneCarrier.WEAPON);
    }
}
