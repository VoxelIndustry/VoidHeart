package net.voxelindustry.voidheart.client.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Note;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.client.abomination.organ.OrganMixer.RATE;
import static net.voxelindustry.voidheart.client.abomination.organ.OrganMixer.SAMPLES_A_TICK;
import static org.assertj.core.api.Assertions.assertThat;

class OrganMixerTest
{
    private static final int A4 = 69;
    private static final int E5 = 76;

    private record Struck(int hymnTick, List<Note> notes)
    {
    }

    /** Reads a mixer as the engine does: {@link OrganMixer#QUEUED_TICKS} reads at once, then one a tick, with the keys that arrive each tick struck first. */
    private static final class Listener
    {
        private final long[]     now   = { 0 };
        private final OrganMixer mixer = new OrganMixer(() -> now[0]);
        private final float[]    heard;
        private       int        read;

        Listener(double seconds)
        {
            heard = new float[(int) (seconds * 20) * SAMPLES_A_TICK];
        }

        float[] play(int ranks, Map<Integer, Struck> arriving)
        {
            for (int tick = 0; read < heard.length; tick++)
            {
                now[0] = tick * 50_000_000L;
                var struck = arriving.get(tick);
                if (struck != null)
                    mixer.strike(struck.hymnTick(), ranks, struck.notes());
                int reads = tick == 0 ? OrganMixer.QUEUED_TICKS : 1;
                for (int chunk = 0; chunk < reads && read < heard.length; chunk++)
                {
                    var out = new float[SAMPLES_A_TICK];
                    if (mixer.render(out))
                        System.arraycopy(out, 0, heard, read, out.length);
                    read += SAMPLES_A_TICK;
                }
            }
            return heard;
        }

        float[] play(int ranks, Note... notes)
        {
            return play(ranks, Map.of(0, new Struck(0, List.of(notes))));
        }
    }

    private static Note note(Voice voice, int midi, int ticks)
    {
        return new Note(voice, midi - voice.lowestMidi(), ticks);
    }

    private static double rms(float[] samples, double from, double to)
    {
        int start = (int) (from * RATE);
        int end = (int) (to * RATE);
        double sum = 0;
        for (int at = start; at < end; at++)
            sum += samples[at] * samples[at];
        return Math.sqrt(sum / (end - start));
    }

    /** How strongly one frequency sounds over a stretch of samples, by Goertzel's algorithm, scaled to the stretch's length. */
    private static double strength(float[] samples, double from, double to, double frequency)
    {
        double coefficient = 2 * Math.cos(2 * Math.PI * frequency / RATE);
        double previous = 0;
        double before = 0;
        int start = (int) (from * RATE);
        int end = (int) (to * RATE);
        for (int at = start; at < end; at++)
        {
            double next = samples[at] + coefficient * previous - before;
            before = previous;
            previous = next;
        }
        return Math.sqrt(previous * previous + before * before - coefficient * previous * before) / (end - start);
    }

    @Test
    void render_givenAHeldKey_thenItSoundsAtItsPitch()
    {
        var heard = new Listener(2).play(1, note(Voice.FLUTE, A4, 40));
        double a = strength(heard, 0.8, 1.8, 440);
        assertThat(a).isGreaterThan(10 * strength(heard, 0.8, 1.8, 466.16));
        assertThat(a).isGreaterThan(10 * strength(heard, 0.8, 1.8, 415.3));
    }

    @Test
    void render_givenAHeldKey_thenItHoldsItsStrengthUntilReleased()
    {
        var heard = new Listener(4).play(1, note(Voice.BASS, 62, 50));
        double early = rms(heard, 0.6, 0.9);
        assertThat(early).isGreaterThan(0.05);
        assertThat(rms(heard, 2.3, 2.6)).as("a pipe holds while its key does").isBetween(early * 0.85, early * 1.15);
        assertThat(rms(heard, 3.6, 3.9)).as("let go, only the hall rings on").isLessThan(early * 0.25);
    }

    @Test
    void render_givenAKeyArrivingTwoTicksLate_thenItSoundsWhereItsHymnTickFalls()
    {
        var onTime = new HashMap<Integer, Struck>();
        onTime.put(2, new Struck(2, List.of(note(Voice.PEDAL, 42, 4))));
        onTime.put(12, new Struck(12, List.of(note(Voice.FLUTE, E5, 4))));
        var late = new HashMap<>(onTime);
        late.remove(12);
        late.put(14, new Struck(12, List.of(note(Voice.FLUTE, E5, 4))));

        assertThat(new Listener(2).play(1, late)).containsExactly(new Listener(2).play(1, onTime));
    }

    @Test
    void render_givenAKeyLongAfterTheLast_thenItSoundsSoonRatherThanWhereItsHymnTickFalls()
    {
        var heard = new Listener(4).play(1, Map.of(
                0, new Struck(0, List.of(note(Voice.FLUTE, A4, 4))),
                60, new Struck(10, List.of(note(Voice.FLUTE, E5, 4)))));
        double sounding = strength(heard, 3.35, 3.5, 659.26);
        assertThat(sounding).isGreaterThan(20 * strength(heard, 2.9, 3.15, 659.26));
        assertThat(sounding).isGreaterThan(20 * strength(heard, 0.6, 1.2, 659.26));
    }

    @Test
    void render_givenAKeyFarAheadOfTheLast_thenItSoundsSoon()
    {
        var heard = new Listener(3).play(1, Map.of(
                0, new Struck(0, List.of(note(Voice.FLUTE, A4, 4))),
                20, new Struck(500, List.of(note(Voice.FLUTE, E5, 4)))));
        assertThat(strength(heard, 1.35, 1.5, 659.26)).isGreaterThan(20 * strength(heard, 0.9, 1.15, 659.26));
    }

    @Test
    void render_givenAFullChordOnThreeRanks_thenLoudButNeverPastFull()
    {
        var heard = new Listener(4).play(3, note(Voice.PEDAL, 30, 60), note(Voice.BASS, 54, 60), note(Voice.BASS, 61, 60),
                note(Voice.BASS, 66, 60), note(Voice.BASS, 70, 60), note(Voice.FLUTE, 78, 60), note(Voice.FLUTE, 85, 60));
        double peak = 0;
        for (float sample : heard)
            peak = Math.max(peak, Math.abs(sample));
        assertThat(peak).isLessThanOrEqualTo(1);
        assertThat(rms(heard, 1, 2.5)).isGreaterThan(0.2);
    }

    @Test
    void render_givenMoreRanks_thenBrighter()
    {
        var one = new Listener(2).play(1, note(Voice.BASS, 57, 40));
        var three = new Listener(2).play(3, note(Voice.BASS, 57, 40));
        assertThat(brightness(three, 1, 1.8)).isGreaterThan(brightness(one, 1, 1.8) * 1.3);
    }

    /** The mean frequency a stretch of samples sounds, weighted by strength: how fast it changes for how loud it is. */
    private static double brightness(float[] samples, double from, double to)
    {
        double change = 0;
        double size = 0;
        for (int at = (int) (from * RATE); at < (int) (to * RATE); at++)
        {
            change += Math.pow(samples[at] - samples[at - 1], 2);
            size += samples[at] * samples[at];
        }
        return Math.sqrt(change / size) * RATE / (2 * Math.PI);
    }

    @Test
    void render_givenNothingMoreToPlay_thenFinishesOnceTheHallFallsSilent()
    {
        var listener = new Listener(20);
        listener.play(1, note(Voice.FLUTE, A4, 10));
        assertThat(listener.mixer.finished()).isTrue();
        assertThat(listener.mixer.render(new float[SAMPLES_A_TICK])).isFalse();
    }

    @Test
    void soften_givenQuietOrLoudSamples_thenQuietOnesUntouchedAndLoudOnesUnderFull()
    {
        assertThat(OrganMixer.soften(0.3)).isEqualTo(0.3);
        assertThat(OrganMixer.soften(-0.5)).isEqualTo(-0.5);
        assertThat(OrganMixer.soften(3)).isLessThan(1).isGreaterThan(0.95);
        assertThat(OrganMixer.soften(-3)).isGreaterThan(-1);
    }
}
