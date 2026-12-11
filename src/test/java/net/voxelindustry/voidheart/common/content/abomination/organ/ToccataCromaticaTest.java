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

class ToccataCromaticaTest
{
    private static final int SMALL  = AbominationBalance.hymnTicks(FrameSize.SMALL);
    private static final int MEDIUM = AbominationBalance.hymnTicks(FrameSize.MEDIUM);
    private static final int LARGE  = AbominationBalance.hymnTicks(FrameSize.LARGE);
    private static final int BAR    = 64;

    private record Timed(int tick, Note note)
    {
    }

    private static List<Timed> whole(int total, int ranks)
    {
        var notes = new ArrayList<Timed>();
        for (int tick = 0; tick < total; tick++)
            for (var note : ToccataCromatica.SCORE.at(tick, total, ranks))
                notes.add(new Timed(tick, note));
        return notes;
    }

    private static List<Timed> of(List<Timed> notes, Voice voice)
    {
        return notes.stream().filter(timed -> timed.note().voice() == voice).toList();
    }

    private static int midi(Note note)
    {
        return note.semitone() + note.voice().lowestMidi();
    }

    @Test
    void wayFor_givenEachFrameSize_thenTheOpeningJoinedToEverMoreOfTheClose()
    {
        assertThat(ToccataCromatica.SCORE.wayFor(SMALL)).containsExactly(new Span(0, 6 * BAR), new Span(24 * BAR, 26 * BAR, BAR / 2));
        assertThat(ToccataCromatica.SCORE.wayFor(MEDIUM)).containsExactly(new Span(0, 10 * BAR), new Span(20 * BAR, 26 * BAR, BAR / 2));
        assertThat(ToccataCromatica.SCORE.wayFor(LARGE)).containsExactly(new Span(0, 26 * BAR, BAR / 2));
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            double bar = (double) total / OrganScore.length(ToccataCromatica.SCORE.wayFor(total)) * BAR / 20;
            assertThat(bar).as("seconds a bar lasts over %d ticks", total).isBetween(3.3, 3.8);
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
        assertThat(whole(LARGE, 1)).extracting(timed -> timed.note().voice()).containsOnly(Voice.FLUTE, Voice.PEDAL);
        int tenor = of(whole(LARGE, 2), Voice.BASS).size();
        assertThat(tenor).isPositive();
        assertThat(of(whole(LARGE, 3), Voice.BASS).size()).isGreaterThan(tenor);
    }

    @Test
    void at_givenAnySize_thenItOpensOnAFifthOverTheBassAFifthUp()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            var first = ToccataCromatica.SCORE.at(0, total, 1);
            assertThat(first).extracting(ToccataCromaticaTest::midi).containsExactlyInAnyOrder(71 + 7, 52 - 5);
        }
    }

    @Test
    void at_givenAnySize_thenTheTenorLastRisesToTheThirdOverThePedalsTonic()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            var notes = whole(total, 3);
            var last = notes.getLast();
            var pedal = of(notes, Voice.PEDAL).getLast();
            assertThat(midi(pedal.note())).isEqualTo(52 - 5);
            assertThat(last.note().voice()).isEqualTo(Voice.BASS);
            assertThat(midi(last.note()) - midi(pedal.note())).as("G sharp over E, raised a fifth").isEqualTo(16);
            assertThat(last.tick()).isLessThan(total - total / 20);
        }
    }

    @Test
    void at_givenASmallOrMediumHymn_thenItsCutLeadsOnToAC()
    {
        assertThat(ToccataCromatica.SCORE.at(6 * BAR * SMALL / (8 * BAR + BAR / 2), SMALL, 1)).extracting(ToccataCromaticaTest::midi)
                .as("the soprano's C sharp").contains(73 + 7);
        assertThat(ToccataCromatica.SCORE.at(10 * BAR * MEDIUM / (16 * BAR + BAR / 2), MEDIUM, 1)).extracting(ToccataCromaticaTest::midi)
                .as("the bass's C sharp").contains(49 - 5);
    }
}
