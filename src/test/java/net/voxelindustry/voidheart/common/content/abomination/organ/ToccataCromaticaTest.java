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
    void wayFor_givenEachFrameSize_thenFromTheTwentyFirstBarOrTheTenthsCadenceOrTheStart()
    {
        assertThat(ToccataCromatica.SCORE.wayFor(SMALL)).containsExactly(new Span(20 * BAR, 32 * BAR, BAR / 2));
        assertThat(ToccataCromatica.SCORE.wayFor(MEDIUM)).containsExactly(new Span(9 * BAR + BAR / 2, 32 * BAR, BAR / 2));
        assertThat(ToccataCromatica.SCORE.wayFor(LARGE)).containsExactly(new Span(0, 32 * BAR, BAR / 2));
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            double bar = (double) total / OrganScore.length(ToccataCromatica.SCORE.wayFor(total)) * BAR / 20;
            assertThat(bar).as("seconds a bar lasts over %d ticks", total).isBetween(2.3, 2.9);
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
        assertThat(of(whole(LARGE, 1), Voice.BASS)).as("the soprano's low B flat").hasSize(1);
        int tenor = of(whole(LARGE, 2), Voice.BASS).size();
        assertThat(tenor).isGreaterThan(1);
        assertThat(of(whole(LARGE, 3), Voice.BASS).size()).isGreaterThan(tenor);
    }

    @Test
    void at_givenEachSize_thenItOpensOnItsOwnBarRaisedAFifth()
    {
        assertThat(ToccataCromatica.SCORE.at(0, LARGE, 1)).extracting(ToccataCromaticaTest::midi).as("B over E")
                .containsExactlyInAnyOrder(71 + 7, 52 - 5);
        assertThat(ToccataCromatica.SCORE.at(0, SMALL, 1)).extracting(ToccataCromaticaTest::midi).as("A over F")
                .containsExactlyInAnyOrder(69 + 7, 53 - 5);
        assertThat(ToccataCromatica.SCORE.at(0, MEDIUM, 1)).extracting(ToccataCromaticaTest::midi).as("B").containsExactly(71 + 7);
        assertThat(ToccataCromatica.SCORE.at(BAR / 4 * MEDIUM / (22 * BAR + BAR), MEDIUM, 1)).extracting(ToccataCromaticaTest::midi)
                .as("the bass falling onto E").contains(52 - 5);
    }

    @Test
    void at_givenAnySize_thenItClosesOnAnAChordAndLetsItRing()
    {
        for (int total : new int[] { SMALL, MEDIUM, LARGE })
        {
            var notes = whole(total, 3);
            int last = notes.getLast().tick();
            assertThat(midi(of(notes, Voice.PEDAL).getLast().note())).isEqualTo(45 - 5);
            assertThat(notes.stream().filter(timed -> timed.tick() == last).map(timed -> midi(timed.note())).toList())
                    .as("the alto's C sharp and the tenor's E").containsExactlyInAnyOrder(61 + 7, 52 + 7);
            assertThat(last).as("the chord ringing on").isLessThan(total - 30);
        }
    }
}
