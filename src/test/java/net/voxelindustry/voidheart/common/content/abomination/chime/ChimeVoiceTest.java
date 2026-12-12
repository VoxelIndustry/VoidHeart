package net.voxelindustry.voidheart.common.content.abomination.chime;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class ChimeVoiceTest
{
    private static final int CLUSTERS = 2000;

    @Test
    void cluster_givenAnySeed_thenNeverEndsOnTheLowestTube()
    {
        var random = new Random(7);
        for (int index = 0; index < CLUSTERS; index++)
        {
            var notes = ChimeVoice.cluster(random, index % 2 == 0);
            assertThat(notes.getLast().tube()).isNotZero();
        }
    }

    @Test
    void cluster_givenAnySeed_thenNoTubeStruckTwiceInARow()
    {
        var random = new Random(11);
        for (int index = 0; index < CLUSTERS; index++)
        {
            var notes = ChimeVoice.cluster(random, index % 2 == 0);
            for (int note = 1; note < notes.size(); note++)
                assertThat(notes.get(note).tube()).isNotEqualTo(notes.get(note - 1).tube());
        }
    }

    @Test
    void cluster_givenQuiet_thenTwoToFourNotesSpreadOut()
    {
        var random = new Random(13);
        for (int index = 0; index < CLUSTERS; index++)
        {
            var notes = ChimeVoice.cluster(random, false);
            assertThat(notes.size()).isBetween(2, 4);
            assertThat(notes.getFirst().delay()).isZero();
            for (int note = 1; note < notes.size(); note++)
                assertThat(notes.get(note).delay() - notes.get(note - 1).delay()).isBetween(ChimeVoice.QUIET_STEP_MIN, ChimeVoice.QUIET_STEP_MAX);
        }
    }

    @Test
    void cluster_givenAlarmed_thenMoreNotesCloserAndLouder()
    {
        var random = new Random(17);
        for (int index = 0; index < CLUSTERS; index++)
        {
            var quiet = ChimeVoice.cluster(random, false);
            var alarmed = ChimeVoice.cluster(random, true);
            assertThat(alarmed.size()).isBetween(3, 5);
            for (int note = 1; note < alarmed.size(); note++)
                assertThat(alarmed.get(note).delay() - alarmed.get(note - 1).delay()).isBetween(ChimeVoice.ALARM_STEP_MIN, ChimeVoice.ALARM_STEP_MAX);
            float loudestQuiet = (float) quiet.stream().mapToDouble(ChimeVoice.Note::volume).max().orElseThrow();
            float softestAlarmed = (float) alarmed.stream().mapToDouble(ChimeVoice.Note::volume).min().orElseThrow();
            assertThat(softestAlarmed).isGreaterThan(loudestQuiet);
        }
    }

    @Test
    void cluster_givenAnySeed_thenEveryPitchPlaysWithinTheSoundRange()
    {
        var random = new Random(19);
        for (int index = 0; index < CLUSTERS; index++)
            for (var note : ChimeVoice.cluster(random, index % 2 == 0))
            {
                assertThat(note.pitch()).isBetween(0.5F, 1F);
                assertThat(note.pitch() * (1 + ChimeVoice.DETUNE)).isLessThan(1F);
            }
    }

    @Test
    void gap_givenAlarmed_thenAlwaysShorterThanQuiet()
    {
        var random = new Random(23);
        for (int index = 0; index < CLUSTERS; index++)
            assertThat(ChimeVoice.gap(random, true)).isLessThan(ChimeVoice.gap(random, false));
    }

    @Test
    void pitch_givenTubes_thenRisesThroughDissonantSteps()
    {
        assertThat(ChimeVoice.pitch(0)).isEqualTo(ChimeVoice.ROOT_PITCH);
        IntStream.range(1, ChimeVoice.TUBES).forEach(tube -> assertThat(ChimeVoice.pitch(tube)).isGreaterThan(ChimeVoice.pitch(tube - 1)));
        // No perfect fifth or major or minor third above the root, which would let a cluster settle
        for (int step : ChimeVoice.TUBE_STEPS)
            assertThat(step).isNotIn(3, 4, 7);
    }

    @Test
    void length_givenTubes_thenShorterAsTheyRiseAndEveryOneDiffers()
    {
        var lengths = IntStream.range(0, ChimeVoice.TUBES).mapToObj(ChimeVoice::length).toList();
        assertThat(lengths.getFirst()).isEqualTo(ChimeVoice.ROOT_LENGTH);
        for (int tube = 1; tube < ChimeVoice.TUBES; tube++)
            assertThat(lengths.get(tube)).isLessThan(lengths.get(tube - 1));
        // Cut to whole or half pixels
        lengths.forEach(length -> assertThat(length * 2).isEqualTo((float) Math.round(length * 2)));
    }
}
