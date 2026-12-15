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

class AdamsFallTest
{
    private static final OrganScore SCORE = OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "flesh"));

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
            for (var note : SCORE.at(tick, total, ranks))
                notes.add(new Timed(tick, note));
        return notes;
    }

    private static List<Timed> of(List<Timed> notes, Voice voice)
    {
        return notes.stream().filter(timed -> timed.note().voice() == voice).toList();
    }

    @Test
    void wayFor_givenEachFrameSize_thenTheWholeOnceOrRepeatedAndThenTheAbgesangOrTwiceAndThenTheAbgesang()
    {
        assertThat(SCORE.wayFor(SMALL)).containsExactly(new Span(0, 112), new Span(144, 424));
        assertThat(SCORE.wayFor(MEDIUM)).containsExactly(new Span(0, 144), new Span(16, 112), new Span(144, 424, 8), new Span(160, 424));
        assertThat(SCORE.wayFor(LARGE)).containsExactly(new Span(0, 144), new Span(16, 112), new Span(144, 424, 8), new Span(0, 112),
                new Span(144, 424, 8), new Span(160, 424));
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
        assertThat(chorale.tick()).isEqualTo(8 * MEDIUM / 792);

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
            assertThat(SCORE.at(total, total, 3)).isEmpty();
            assertThat(SCORE.at(-1, total, 3)).isEmpty();
        }
    }

    @Test
    void at_givenAMediumHymn_thenItsFirstPartPlaysTwice()
    {
        var chorale = of(whole(MEDIUM, 1), Voice.FLUTE).stream().map(timed -> timed.note().semitone()).toList();
        assertThat(chorale.subList(16, 28)).as("the three bars after the upbeat, again after the first ending").isEqualTo(chorale.subList(1, 13));
    }

    @Test
    void at_givenALargeHymn_thenItPlaysTheMediumsAndTheSmallsNotes()
    {
        assertThat(of(whole(LARGE, 1), Voice.FLUTE)).hasSize(of(whole(MEDIUM, 1), Voice.FLUTE).size() + of(whole(SMALL, 1), Voice.FLUTE).size());
    }
}
