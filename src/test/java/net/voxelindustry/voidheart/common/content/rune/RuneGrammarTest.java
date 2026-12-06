package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar.Flaw;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneGrammarTest
{
    private static Rune rune(SlateSize slate, Placement... placements)
    {
        return new Rune(slate, List.of(placements));
    }

    // Fiery touch, struck, searing:
    //   F F T S
    //   s F F .
    //   s s . .
    //   . . . .
    private static final Rune FIERY_TOUCH = rune(SlateSize.LESSER,
            new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(STRIKE, 3, 0, 0), new Placement(SEARING, 0, 1, 0));

    @Test
    void aSlatesDigestChangesWithAnyGlyphLiftedOrSwapped()
    {
        var graved = rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0));
        int digest = graved.digest();
        assertThat(digest).isBetween(0, 255);
        assertThat(rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0)).digest())
                .as("the same slate digests the same").isEqualTo(digest);
        for (var placement : graved.placements())
            assertThat(graved.without(placement).digest()).as("lifting " + placement.glyph()).isNotEqualTo(digest);
        assertThat(rune(SlateSize.LESSER, new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SEARING, 0, 1, 0)).digest())
                .as("Fiery swapped for Stillness").isNotEqualTo(digest);
        assertThat(rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(STILL, 0, 1, 0)).digest())
                .as("Searing swapped for Still").isNotEqualTo(digest);
        assertThat(rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 1), new Placement(SEARING, 0, 1, 0)).digest())
                .as("Touch turned").isNotEqualTo(digest);
    }

    @Test
    void aWholeRuneReadsOnItsCarrier()
    {
        assertThat(RuneGrammar.flaws(FIERY_TOUCH, RuneCarrier.WEAPON)).isEmpty();
    }

    @Test
    void aTriggerTheCarrierDoesNotOfferIsRefused()
    {
        assertThat(RuneGrammar.flaws(FIERY_TOUCH, RuneCarrier.ARMOR)).containsExactly(Flaw.FOREIGN_TRIGGER);
    }

    @Test
    void aStaffNeedsNoTriggerGlyphButAWeaponDoes()
    {
        var untriggered = FIERY_TOUCH.without(FIERY_TOUCH.placements().get(2));
        assertThat(RuneGrammar.reads(untriggered, RuneCarrier.STAFF)).isTrue();
        assertThat(RuneGrammar.flaws(untriggered, RuneCarrier.WEAPON)).containsExactly(Flaw.NO_TRIGGER);
    }

    @Test
    void aRuneNeedsExactlyOneElementAndOneForm()
    {
        assertThat(RuneGrammar.flaws(rune(SlateSize.LESSER, new Placement(TOUCH, 0, 0, 0)), RuneCarrier.STAFF)).containsExactly(Flaw.NO_ELEMENT);
        assertThat(RuneGrammar.flaws(rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0)), RuneCarrier.STAFF)).containsExactly(Flaw.NO_FORM);
        var twice = rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(STILLNESS, 2, 2, 0), new Placement(TOUCH, 3, 0, 0),
                new Placement(BOLT, 0, 1, 1));
        assertThat(RuneGrammar.flaws(twice, RuneCarrier.STAFF)).containsExactlyInAnyOrder(Flaw.SECOND_ELEMENT, Flaw.SECOND_FORM);
    }

    @Test
    void aTemperMustTouchTheElementOrTheForm()
    {
        // Searing in the lower corner, clear of the Fiery and the Touch
        var loose = rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(STRIKE, 3, 0, 0),
                new Placement(SEARING, 0, 2, 0));
        assertThat(RuneGrammar.flaws(loose, RuneCarrier.WEAPON)).containsExactly(Flaw.LOOSE_TEMPER);

        // Scoured only meets the Stillness at a corner
        var diagonal = rune(SlateSize.LESSER, new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(SCOURED, 2, 2, 0));
        assertThat(RuneGrammar.flaws(diagonal, RuneCarrier.STAFF)).containsExactly(Flaw.LOOSE_TEMPER);
    }

    @Test
    void aTemperIsLaidOnlyOnce()
    {
        var twice = FIERY_TOUCH.with(new Placement(SEARING, 2, 2, 0));
        assertThat(RuneGrammar.flaws(twice, RuneCarrier.WEAPON)).containsExactly(Flaw.REPEATED_TEMPER);
    }

    @Test
    void aSlateLargerThanTheCarrierTakesIsRefused()
    {
        var supreme = new Rune(SlateSize.SUPREME, FIERY_TOUCH.placements());
        assertThat(RuneGrammar.flaws(supreme, RuneCarrier.STAFF)).doesNotContain(Flaw.SLATE_TOO_LARGE);
        assertThat(RuneGrammar.flaws(supreme, RuneCarrier.WEAPON)).containsExactly(Flaw.SLATE_TOO_LARGE);
    }

    @Test
    void editedDataWithGlyphsOffOrOverlappingTheSlateIsFlawed()
    {
        var off = FIERY_TOUCH.with(new Placement(BOLT, 2, 3, 0));
        assertThat(RuneGrammar.flaws(off, RuneCarrier.WEAPON)).contains(Flaw.OUTSIDE_SLATE);
        var stacked = FIERY_TOUCH.with(new Placement(CLEAR, 0, 0, 0));
        assertThat(RuneGrammar.flaws(stacked, RuneCarrier.WEAPON)).contains(Flaw.OVERLAPPING);
    }

    @Test
    void theSlateRefusesGlyphsOutsideItOrOnAnother()
    {
        assertThat(FIERY_TOUCH.refusal(SCOURED, 2, 2, 0)).isNull();
        assertThat(FIERY_TOUCH.refusal(SCOURED, 3, 2, 0)).isEqualTo(Rune.Refusal.OUTSIDE);
        assertThat(FIERY_TOUCH.refusal(BEAM, 0, 2, 0)).isEqualTo(Rune.Refusal.OVERLAPS);
        assertThat(FIERY_TOUCH.refusal(BEAM, 3, 0, 1)).isEqualTo(Rune.Refusal.OVERLAPS);
    }

    @Test
    void onlyOneTarget()
    {
        var both = new Rune(SlateSize.GREATER, FIERY_TOUCH.placements()).with(new Placement(BLOCK, 3, 1, 0)).with(new Placement(ITEM, 0, 3, 0));
        assertThat(RuneGrammar.flaws(both, RuneCarrier.WEAPON)).containsExactly(Flaw.SECOND_TARGET);
    }

    @Test
    void complexNodesAnswerByDefault()
    {
        var node = rune(SlateSize.LESSER, new Placement(CONTRAVOID, 0, 0, 0), new Placement(TOUCH, 1, 0, 0), new Placement(BLOCK, 0, 2, 0));
        assertThat(RuneGrammar.reads(node, RuneCarrier.COMPLEX_NODE)).isTrue();
        assertThat(RuneGrammar.flaws(node.with(new Placement(TIDE, 2, 2, 0)), RuneCarrier.FACE)).contains(Flaw.FOREIGN_TRIGGER);
    }

    @Test
    void weightIsTheSumOfItsGlyphs()
    {
        assertThat(FIERY_TOUCH.weight()).isEqualTo(5 + 0 + 0 + 5);
    }

    @Test
    void aFreshHeartBearsAFieryTouchOrAStillnessBolt()
    {
        int heartTolerance = 10;
        assertThat(rune(SlateSize.LESSER, new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)).weight()).isLessThanOrEqualTo(heartTolerance);
        assertThat(rune(SlateSize.LESSER, new Placement(STILLNESS, 0, 0, 0), new Placement(BOLT, 0, 2, 0)).weight()).isLessThanOrEqualTo(heartTolerance);
    }

    @Test
    void everyGlyphFitsALesserSlate()
    {
        for (var glyph : Glyph.values())
            assertThat(Rune.blank(SlateSize.LESSER).refusal(glyph, 0, 0, 0)).as(glyph.name()).isNull();
    }

    @Test
    void onlyWeightlessGlyphsTakeASingleCell()
    {
        for (var glyph : Glyph.values())
            if (glyph.shape().size() == 1)
                assertThat(glyph.weight()).as(glyph.name()).isZero();
    }

    @Test
    void everyLeyTemperIsPaidInItsHabitAndNothingElseIs()
    {
        // The profane Teeth is paid in corruption instead
        for (var glyph : Glyph.values())
            assertThat(glyph.habit() != null).as(glyph.name()).isEqualTo(glyph.role() == GlyphRole.TEMPER && glyph.counterpart() == null);
    }

    @Test
    void aRuneSurvivesSaving()
    {
        var saved = Rune.CODEC.encodeStart(JavaOps.INSTANCE, FIERY_TOUCH.with(new Placement(SCOURED, 2, 2, 0))).getOrThrow();
        assertThat(Rune.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow()).isEqualTo(FIERY_TOUCH.with(new Placement(SCOURED, 2, 2, 0)));
    }
}
