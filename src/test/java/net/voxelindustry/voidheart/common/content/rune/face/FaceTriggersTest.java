package net.voxelindustry.voidheart.common.content.rune.face;

import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class FaceTriggersTest
{
    private static Rune rune(Placement... placements)
    {
        return new Rune(SlateSize.LESSER, List.of(placements));
    }

    @Test
    void aGazeAnswersOnlyOnceHeldLongEnough()
    {
        int gazed = 0;
        int looks = 0;
        while (!FaceTriggers.gazeHeld(gazed))
        {
            gazed = FaceTriggers.gazed(gazed, true, RuneBalance.FACE_SCAN_TICKS);
            looks++;
        }
        assertThat(looks * RuneBalance.FACE_SCAN_TICKS).isGreaterThanOrEqualTo(RuneBalance.GAZE_TICKS);
        assertThat(FaceTriggers.gazed(gazed, false, RuneBalance.FACE_SCAN_TICKS)).isZero();
    }

    @Test
    void aSignalAnswersAsItRisesNotWhileItHolds()
    {
        assertThat(FaceTriggers.signalRose(false, true)).isTrue();
        assertThat(FaceTriggers.signalRose(true, true)).isFalse();
        assertThat(FaceTriggers.signalRose(true, false)).isFalse();
        assertThat(FaceTriggers.signalRose(false, false)).isFalse();
    }

    @Test
    void harmAnswersTheOtherSideAndGiftsTheOwnersOwn()
    {
        assertThat(FaceTriggers.answers(false, false, false)).isTrue();
        assertThat(FaceTriggers.answers(false, true, false)).isFalse();
        assertThat(FaceTriggers.answers(true, true, false)).isTrue();
        assertThat(FaceTriggers.answers(true, false, false)).isFalse();
    }

    @Test
    void aRuneActingOnTheWorldAlsoAnswersItsOwnersSide()
    {
        assertThat(FaceTriggers.answers(false, true, true)).isTrue();
        assertThat(FaceTriggers.answers(false, false, true)).isTrue();
        assertThat(FaceTriggers.answers(true, true, true)).isTrue();
        assertThat(FaceTriggers.answers(true, false, true)).isFalse();
    }

    @Test
    void aSearingRuneRestsLonger()
    {
        var plain = rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(TREAD, 3, 0, 0));
        var searing = plain.with(new Placement(SEARING, 0, 1, 0));

        assertThat(FaceTriggers.rest(plain)).isEqualTo(RuneBalance.FACE_REST_TICKS);
        assertThat(FaceTriggers.rest(searing)).isGreaterThan(RuneBalance.FACE_REST_TICKS);
        assertThat(FaceTriggers.rested(100, 100)).isTrue();
        assertThat(FaceTriggers.rested(99, 100)).isFalse();
    }

    @Test
    void aSlateWithAFaceTriggerIsMeantForAFaceAndReadsThere()
    {
        var tread = rune(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(TREAD, 3, 0, 0));
        var gaze = new Rune(SlateSize.GREATER, List.of(new Placement(STILLNESS, 0, 0, 0), new Placement(BOLT, 0, 2, 0), new Placement(GAZE, 2, 3, 0)));

        assertThat(RuneHolders.meantFor(tread)).isEqualTo(RuneCarrier.FACE);
        assertThat(RuneGrammar.flaws(gaze, RuneCarrier.FACE)).isEmpty();
        assertThat(RuneEffects.resolve(tread, RuneCarrier.FACE)).isNotNull();
        var onBlocks = tread.with(new Placement(BLOCK, 2, 2, 0));
        assertThat(RuneEffects.resolve(onBlocks, RuneCarrier.FACE)).as("a target never answers on creatures").isNull();
        assertThat(RuneEffects.resolveLaid(onBlocks, RuneCarrier.FACE)).isEqualTo(RuneEffects.resolve(tread, RuneCarrier.FACE));
    }

    @Test
    void aSupremeSlateIsTooLargeForAFace()
    {
        var supreme = new Rune(SlateSize.SUPREME, List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(TREAD, 3, 0, 0)));

        assertThat(RuneGrammar.flaws(supreme, RuneCarrier.FACE)).contains(RuneGrammar.Flaw.SLATE_TOO_LARGE);
    }

    @Test
    void concordAnswersOnlyOnceEveryRuneUpstreamActedTogether()
    {
        var upstream = java.util.Set.of(0, 2);
        long now = 1_000;
        int window = RuneBalance.CONCORD_WINDOW;

        assertThat(FaceTriggers.concord(upstream, java.util.Map.of(0, now), now, window)).isFalse();
        assertThat(FaceTriggers.concord(upstream, java.util.Map.of(0, now - window, 2, now), now, window)).isTrue();
        assertThat(FaceTriggers.concord(upstream, java.util.Map.of(0, now - window - 1, 2, now), now, window)).isFalse();
        assertThat(FaceTriggers.concord(java.util.Set.of(), java.util.Map.of(), now, window)).isFalse();
    }

    @Test
    void anItemRestsOnlyOnTheGroundAndStill()
    {
        assertThat(FaceTriggers.atRest(true, 0)).isTrue();
        assertThat(FaceTriggers.atRest(false, 0)).isFalse();
        assertThat(FaceTriggers.atRest(true, 0.01)).isFalse();
    }
}
