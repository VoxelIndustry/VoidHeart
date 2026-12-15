package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Note;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PassacagliaTest
{
    private static final OrganScore SCORE = OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "earth"));

    private static final int SMALL  = AbominationBalance.hymnTicks(FrameSize.SMALL);
    private static final int MEDIUM = AbominationBalance.hymnTicks(FrameSize.MEDIUM);
    private static final int LARGE  = AbominationBalance.hymnTicks(FrameSize.LARGE);
    private static final int TONIC  = 36 - 6 - Voice.PEDAL.lowestMidi();

    private record Timed(int tick, Note note)
    {
    }

    private static List<Timed> whole(int total, int ranks)
    {
        var notes = new ArrayList<Timed>();
        for (int tick = 0; tick < total; tick++)
            for (var note : SCORE.at(tick, total, ranks))
                notes.add(new Timed(tick, note));
        return notes;
    }

    private static List<Timed> of(List<Timed> notes, Voice voice)
    {
        return notes.stream().filter(timed -> timed.note().voice() == voice).toList();
    }

    @Test
    void wayFor_givenEachFrameSize_thenTheLastTwoOrFourVariationsOrTheThemeAndAllFive()
    {
        assertThat(SCORE.wayFor(SMALL)).containsExactly(new Span(753, 1137, 23));
        assertThat(SCORE.wayFor(MEDIUM)).containsExactly(new Span(384, 1137, 23));
        assertThat(SCORE.wayFor(LARGE)).containsExactly(new Span(0, 1137, 23));
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            double quarter = (double) total / OrganScore.length(SCORE.wayFor(total)) * 8 / 20;
            assertThat(quarter).as("seconds a quarter note lasts over %d ticks", total).isBetween(0.55, 0.7);
        }
    }

    @Test
    void at_givenEverySizeAndRanks_thenEveryNoteInItsVoicesTwoOctaves()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
            for (int ranks = 1; ranks <= OrganLayout.MAX_RANKS; ranks++)
                assertThat(whole(total, ranks)).isNotEmpty().allSatisfy(timed -> assertThat(timed.note().semitone()).isBetween(0, 24));
    }

    @Test
    void at_givenMoreRanks_thenTheLowerVoicesThenTheAltoJoin()
    {
        assertThat(of(whole(MEDIUM, 1), Voice.BASS)).as("the soprano's two low Bs").hasSize(2);
        int lower = of(whole(MEDIUM, 2), Voice.BASS).size();
        int all = of(whole(MEDIUM, 3), Voice.BASS).size();
        assertThat(lower).isGreaterThan(2);
        assertThat(all).isGreaterThan(lower);
        assertThat(of(whole(MEDIUM, 3), Voice.FLUTE).size()).as("the alto's highest notes").isGreaterThan(of(whole(MEDIUM, 2), Voice.FLUTE).size());
    }

    @Test
    void at_givenEachSize_thenThePedalStatesTheThemeOncePerVariationAndBreaksItUpInTheFifth()
    {
        assertThat(of(whole(SMALL, 1), Voice.PEDAL)).hasSize(15 + 22);
        assertThat(of(whole(MEDIUM, 1), Voice.PEDAL)).hasSize(3 * 15 + 22);
        assertThat(of(whole(LARGE, 1), Voice.PEDAL)).hasSize(5 * 15 + 22);
    }

    @Test
    void at_givenTheLargeHymn_thenThePedalOpensAloneFromCToG()
    {
        var notes = whole(LARGE, 3);
        var pedal = of(notes, Voice.PEDAL);
        assertThat(pedal.get(0).tick()).isZero();
        assertThat(pedal.get(0).note().semitone()).isEqualTo(TONIC + 12);
        assertThat(pedal.get(1).note().semitone() - pedal.get(0).note().semitone()).as("C rising to G").isEqualTo(7);
        assertThat(notes.stream().filter(timed -> timed.note().voice() != Voice.PEDAL).findFirst().orElseThrow().tick())
                .as("the hands entering in the first variation").isEqualTo(196 * LARGE / 1160);
    }

    @Test
    void at_givenAnySize_thenItClosesOnTheTonicChordAndHoldsIt()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            var notes = whole(total, 3);
            var pedal = of(notes, Voice.PEDAL).getLast();
            var soprano = of(notes, Voice.FLUTE).getLast();
            assertThat(pedal.note().semitone()).isEqualTo(TONIC);
            assertThat(soprano.note().semitone() % 12).isEqualTo(TONIC % 12);
            assertThat(notes.getLast().tick()).isEqualTo(soprano.tick()).isLessThan(total - total / 60);
            assertThat(SCORE.at(total, total, 3)).isEmpty();
        }
    }
}
