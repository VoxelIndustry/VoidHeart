package net.voxelindustry.voidheart.common.content.theatre;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class TheatrePhraseTest
{
    private static final int TRIALS = 500;

    @Test
    void phrases_areShortStaysInRangeAndNeverComeHome()
    {
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var phrase = TheatrePhrase.compose(new Random(trial));
            var melody = phrase.stream().filter(note -> note.instrument() != TheatrePhrase.Instrument.BASS).toList();
            assertThat(melody.size()).as("notes of phrase %d", trial).isBetween(TheatrePhrase.MIN_NOTES, TheatrePhrase.MAX_NOTES);
            assertThat(melody.stream().map(TheatrePhrase.Note::instrument).distinct()).as("one instrument carries a phrase").hasSize(1);
            assertThat(phrase).allSatisfy(note ->
            {
                assertThat(note.pitch()).isBetween(0.5F, 2.0F);
                assertThat(note.delay()).isNotNegative();
            });
            assertThat(phrase.getFirst().delay()).isZero();

            // Its last note is anything but the root, in any octave, heard against the bass when there is one
            var bass = phrase.stream().filter(note -> note.instrument() == TheatrePhrase.Instrument.BASS).findFirst();
            if (bass.isPresent())
            {
                double fromRoot = Math.floorMod(Math.round(semitones(melody.getLast()) * 2) - Math.round(semitones(bass.get()) * 2), 24) / 2.0;
                assertThat(fromRoot).as("last note of phrase %d", trial).isNotEqualTo(0.0);
            }
        }
    }

    @Test
    void everyPhrase_holdsOneSourNote()
    {
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var melody = TheatrePhrase.compose(new Random(trial)).stream().filter(note -> note.instrument() != TheatrePhrase.Instrument.BASS).toList();
            long sour = melody.stream().filter(note -> Math.abs(semitones(note) - Math.round(semitones(note))) > 0.25).count();
            assertThat(sour).as("quarter tones in phrase %d", trial).isEqualTo(1);
        }
    }

    private static double semitones(TheatrePhrase.Note note)
    {
        return 12 * Math.log(note.pitch()) / Math.log(2);
    }
}
