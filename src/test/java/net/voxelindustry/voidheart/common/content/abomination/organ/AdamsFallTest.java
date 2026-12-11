package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Note;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdamsFallTest
{
    private static final int SMALL  = AbominationBalance.hymnTicks(FrameSize.SMALL);
    private static final int MEDIUM = AbominationBalance.hymnTicks(FrameSize.MEDIUM);
    private static final int LARGE  = AbominationBalance.hymnTicks(FrameSize.LARGE);

    private record Timed(int tick, Note note)
    {
    }

    private static List<Timed> whole(int total, int ranks)
    {
        var notes = new ArrayList<Timed>();
        for (int tick = 0; tick < total; tick++)
            for (var note : AdamsFall.SCORE.at(tick, total, ranks))
                notes.add(new Timed(tick, note));
        return notes;
    }

    private static List<Timed> of(List<Timed> notes, Voice voice)
    {
        return notes.stream().filter(timed -> timed.note().voice() == voice).toList();
    }

    @Test
    void wayFor_givenEachFrameSize_thenTheReturnOrTheWholeOrItRepeated()
    {
        assertThat(AdamsFall.SCORE.wayFor(SMALL)).containsExactly(new Span(232, 424));
        assertThat(AdamsFall.SCORE.wayFor(MEDIUM)).containsExactly(new Span(0, 112), new Span(144, 424));
        assertThat(AdamsFall.SCORE.wayFor(LARGE)).containsExactly(new Span(0, 144), new Span(16, 112), new Span(144, 424));
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            double quarter = (double) total / OrganScore.length(AdamsFall.SCORE.wayFor(total)) * 8 / 20;
            assertThat(quarter).as("seconds a quarter note lasts over %d ticks", total).isBetween(1.2, 1.4);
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
    void at_givenMoreRanks_thenTheTenorThenTheAltoJoin()
    {
        assertThat(whole(MEDIUM, 1)).extracting(timed -> timed.note().voice()).containsOnly(Voice.FLUTE, Voice.PEDAL);
        int tenor = of(whole(MEDIUM, 2), Voice.BASS).size();
        int both = of(whole(MEDIUM, 3), Voice.BASS).size();
        assertThat(tenor).isPositive();
        assertThat(both).isGreaterThan(tenor);
    }

    @Test
    void at_givenTheMediumHymn_thenTheChoraleEntersOnItsUpbeatAndThePedalFallsADiminishedSeventh()
    {
        var notes = whole(MEDIUM, 3);
        var chorale = of(notes, Voice.FLUTE).getFirst();
        assertThat(chorale.note().semitone()).as("A, raised a tritone into the flute").isEqualTo(69 + 6 - Voice.FLUTE.lowestMidi());
        assertThat(chorale.tick()).isEqualTo(8 * MEDIUM / 392);

        var pedal = of(notes, Voice.PEDAL);
        assertThat(pedal.get(0).note().semitone()).isEqualTo(60 - 6 - Voice.PEDAL.lowestMidi());
        assertThat(pedal.get(0).note().semitone() - pedal.get(1).note().semitone()).as("C falling to D sharp").isEqualTo(9);
    }

    @Test
    void at_givenAnySize_thenTheChoraleAndPedalCloseOnTheTonicBeforeTheHymnEnds()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            var notes = whole(total, 3);
            var pedal = of(notes, Voice.PEDAL).getLast();
            var chorale = of(notes, Voice.FLUTE).getLast();
            assertThat(pedal.note().semitone()).isEqualTo(45 - 6 - Voice.PEDAL.lowestMidi());
            assertThat(chorale.note().semitone() % 12).isEqualTo(pedal.note().semitone() % 12);
            assertThat(pedal.tick()).isEqualTo(chorale.tick()).isLessThan(total);
            assertThat(AdamsFall.SCORE.at(total, total, 3)).isEmpty();
            assertThat(AdamsFall.SCORE.at(-1, total, 3)).isEmpty();
        }
    }

    @Test
    void at_givenALargeHymn_thenItsFirstPartPlaysTwice()
    {
        assertThat(of(whole(LARGE, 1), Voice.FLUTE)).hasSize(of(whole(MEDIUM, 1), Voice.FLUTE).size() + 15);
    }

    @Test
    void hymn_givenAFrameNotOfFlesh_thenTheSeededHymn()
    {
        for (int tick = 0; tick < MEDIUM; tick++)
        {
            assertThat(OrganHymn.at(tick, MEDIUM, 7, 3, FrameForm.EARTH)).isEqualTo(OrganHymn.at(tick, MEDIUM, 7, 3));
            assertThat(OrganHymn.at(tick, MEDIUM, 7, 3, FrameForm.FLESH)).isEqualTo(AdamsFall.SCORE.at(tick, MEDIUM, 3));
        }
    }

    @Test
    void midi_givenLilyPondPitches_thenMidiNotes()
    {
        assertThat(OrganScore.midi("c", "'")).isEqualTo(60);
        assertThat(OrganScore.midi("fis", "")).isEqualTo(54);
        assertThat(OrganScore.midi("bes", ",")).isEqualTo(46);
        assertThat(OrganScore.midi("ees", "''")).isEqualTo(75);
    }

    @Test
    void score_givenAMisplacedBarLineOrShortLine_thenRefused()
    {
        var way = List.of(List.of(new Span(0, 32)));
        assertThatThrownBy(() -> new OrganScore(0, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'4 | c'2.")), way))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrganScore(0, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'2")), way))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrganScore(0, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'2 x2")), way))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
