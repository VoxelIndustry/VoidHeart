package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.BAR;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.BEAT;
import static org.assertj.core.api.Assertions.assertThat;

class OrganHymnTest
{
    private static final int TOTAL = AbominationBalance.hymnTicks(FrameSize.MEDIUM);

    private static List<OrganHymn.Note> whole(long seed, int ranks, int total)
    {
        var notes = new ArrayList<OrganHymn.Note>();
        for (int tick = 0; tick < total; tick++)
            notes.addAll(OrganHymn.at(tick, total, seed, ranks));
        return notes;
    }

    @Test
    void at_givenTicksBetweenBeatsOrOutside_thenSilent()
    {
        for (int tick = 0; tick < TOTAL; tick++)
            if (tick % BEAT != 0)
                assertThat(OrganHymn.at(tick, TOTAL, 7, 3)).isEmpty();
        assertThat(OrganHymn.at(-BEAT, TOTAL, 7, 3)).isEmpty();
        assertThat(OrganHymn.at(TOTAL, TOTAL, 7, 3)).isEmpty();
    }

    @Test
    void at_givenEveryBeat_thenAMelodyNote()
    {
        for (int tick = 0; tick < TOTAL; tick += BEAT)
            assertThat(OrganHymn.at(tick, TOTAL, 7, 1)).extracting(OrganHymn.Note::voice).contains(OrganHymn.Voice.FLUTE);
    }

    @Test
    void at_givenMoreRanks_thenMoreVoices()
    {
        var one = whole(7, 1, TOTAL);
        var two = whole(7, 2, TOTAL);
        var three = whole(7, 3, TOTAL);

        assertThat(one).extracting(OrganHymn.Note::voice).doesNotContain(OrganHymn.Voice.BASS);
        assertThat(two).extracting(OrganHymn.Note::voice).contains(OrganHymn.Voice.BASS);
        assertThat(one.size()).isLessThan(two.size());
        assertThat(two.size()).isLessThan(three.size());
        // The pedal sounds once a bar from the first rank
        assertThat(one).filteredOn(note -> note.voice() == OrganHymn.Voice.PEDAL).hasSize(TOTAL / (BEAT * BAR));
    }

    @Test
    void at_givenSameSeed_thenSameHymn()
    {
        assertThat(whole(42, 3, TOTAL)).isEqualTo(whole(42, 3, TOTAL));
        assertThat(whole(42, 3, TOTAL)).isNotEqualTo(whole(43, 3, TOTAL));
    }

    @Test
    void at_givenAnySeed_thenEveryNoteANoteBlockCanPlay()
    {
        for (long seed = 0; seed < 50; seed++)
            for (var size : FrameSize.values())
                assertThat(whole(seed, 3, AbominationBalance.hymnTicks(size))).extracting(OrganHymn.Note::semitone)
                        .allMatch(semitone -> semitone >= 0 && semitone <= 24);
    }

    @Test
    void at_givenLastBeat_thenTheMelodyRestsOnTheTonic()
    {
        int lastBeat = TOTAL - BEAT;
        int firstBeat = 0;
        for (long seed = 0; seed < 20; seed++)
        {
            var closing = OrganHymn.at(lastBeat, TOTAL, seed, 1).getLast();
            var pedal = OrganHymn.at(firstBeat, TOTAL, seed, 1).getFirst();
            // The pedal starts on the tonic an octave down, and the melody ends on it
            assertThat(pedal.voice()).isEqualTo(OrganHymn.Voice.PEDAL);
            assertThat(OrganHymn.wrap(closing.semitone() - pedal.semitone())).isZero();
        }
    }

    @Test
    void chordOf_givenAnySeed_thenOpensAndClosesOnTheTonicAndNeverRepeats()
    {
        int bars = TOTAL / (BEAT * BAR);
        for (long seed = 0; seed < 50; seed++)
        {
            var tonic = OrganHymn.chordOf(0, bars, seed);
            assertThat(OrganHymn.chordOf(bars - 1, bars, seed)).isSameAs(tonic);
            for (int bar = 1; bar < bars - 1; bar++)
            {
                var chord = OrganHymn.chordOf(bar, bars, seed);
                assertThat(chord).as("seed %d bar %d", seed, bar).isNotSameAs(tonic);
                assertThat(Arrays.equals(chord, OrganHymn.chordOf(bar - 1, bars, seed))).as("seed %d bar %d", seed, bar).isFalse();
            }
        }
    }

    @Test
    void wrap_givenAnySemitone_thenFoldsIntoTwoOctaves()
    {
        assertThat(OrganHymn.wrap(-6)).isEqualTo(18);
        assertThat(OrganHymn.wrap(24)).isZero();
        assertThat(OrganHymn.wrap(30)).isEqualTo(6);
        assertThat(OrganHymn.wrap(13)).isEqualTo(13);
    }

    @Test
    void pitch_givenMiddleSemitone_thenUnchanged()
    {
        assertThat(new OrganHymn.Note(OrganHymn.Voice.FLUTE, 12, 1).pitch()).isEqualTo(1F);
        assertThat(new OrganHymn.Note(OrganHymn.Voice.FLUTE, 0, 1).pitch()).isEqualTo(0.5F);
        assertThat(new OrganHymn.Note(OrganHymn.Voice.FLUTE, 24, 1).pitch()).isEqualTo(2F);
    }
}
