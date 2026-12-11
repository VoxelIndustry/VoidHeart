package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The hymn an organ plays with no frame laid, written out from the making's seed: a slow chorale in a minor mode leaning on the flattened second
 * and the tritone, a pedal under every bar and a melody wandering the chord, closing on its tonic. A frame's form plays a written piece instead:
 * {@link AdamsFall}, {@link Passacaglia} or {@link ToccataCromatica}.
 */
public final class OrganHymn
{
    /** Ticks a beat lasts. */
    public static final int BEAT = 10;
    /** Beats a bar lasts. */
    public static final int BAR  = 4;

    /** The tonic, as a note block's semitone above its lowest F#. */
    private static final int TONIC = 6;

    /**
     * The chords a bar may sit on, as semitones above the tonic: the tonic, the subdominant, the flattened sixth, the flattened second and the diminished
     * second, the last two giving it its unease.
     */
    private static final int[][] CHORDS = {
            { 0, 3, 7 },
            { 5, 8, 12 },
            { 8, 12, 15 },
            { 1, 5, 8 },
            { 2, 5, 8 },
            { 6, 9, 12 }
    };

    public enum Voice
    {
        /** The pedal, held under each bar. */
        PEDAL(30),
        /** The bass, striking the chord. */
        BASS(54),
        /** The melody over them. */
        FLUTE(66);

        private final int lowest;

        Voice(int lowest)
        {
            this.lowest = lowest;
        }

        public int lowestMidi()
        {
            return lowest;
        }
    }

    /**
     * @param semitone a note block's pitch, from 0 to 24
     */
    public record Note(Voice voice, int semitone, int heldTicks)
    {
        public int midi()
        {
            return voice.lowestMidi() + semitone;
        }

        /** The pitch a sound plays at, as a note block would. */
        public float pitch()
        {
            return (float) Math.pow(2, (semitone - 12) / 12D);
        }
    }

    private OrganHymn()
    {
    }

    public static List<Note> at(int tick, int total, long seed, int ranks, @Nullable FrameForm form)
    {
        if (form == FrameForm.FLESH)
            return AdamsFall.SCORE.at(tick, total, ranks);
        if (form == FrameForm.EARTH)
            return Passacaglia.SCORE.at(tick, total, ranks);
        if (form == FrameForm.METAL)
            return ToccataCromatica.SCORE.at(tick, total, ranks);
        return at(tick, total, seed, ranks);
    }

    /**
     * The notes struck on this tick of a hymn lasting {@code total} ticks, none between beats.
     *
     * @param ranks how many ranks of pipes stand, each giving the hymn another voice
     */
    public static List<Note> at(int tick, int total, long seed, int ranks)
    {
        if (tick < 0 || tick >= total || tick % BEAT != 0)
            return List.of();

        int beat = tick / BEAT;
        int bar = beat / BAR;
        int inBar = beat % BAR;
        int bars = Math.max(1, total / (BEAT * BAR));
        var chord = chordOf(bar, bars, seed);

        var notes = new ArrayList<Note>();
        if (inBar == 0)
            notes.add(new Note(Voice.PEDAL, wrap(TONIC + chord[0] - 12), BAR * BEAT));
        if (ranks >= 2 && (inBar == 0 || inBar == 2))
            notes.add(new Note(Voice.BASS, wrap(TONIC + chord[inBar == 0 ? 0 : 1]), 2 * BEAT));
        notes.add(new Note(Voice.FLUTE, melody(beat, chord, seed, bar == bars - 1), BEAT));
        if (ranks >= 3 && inBar == 0)
            notes.add(new Note(Voice.FLUTE, wrap(TONIC + chord[2] + 12), BAR * BEAT));
        return notes;
    }

    /** The chord a bar sits on: the tonic first and last, the rest drawn from the seed without sitting on one twice running. */
    static int[] chordOf(int bar, int bars, long seed)
    {
        if (bar <= 0 || bar >= bars - 1)
            return CHORDS[0];
        var random = new Random(seed * 1_000_003L + bar);
        var previous = chordIndex(bar - 1, bars, seed);
        int index;
        do
            index = 1 + random.nextInt(CHORDS.length - 1);
        while (index == previous);
        return CHORDS[index];
    }

    private static int chordIndex(int bar, int bars, long seed)
    {
        var chord = chordOf(bar, bars, seed);
        for (int i = 0; i < CHORDS.length; i++)
            if (CHORDS[i] == chord)
                return i;
        return 0;
    }

    /** One note of the chord, or a step off it now and then, sinking to the tonic on the last bar. */
    private static int melody(int beat, int[] chord, long seed, boolean last)
    {
        if (last)
            return wrap(TONIC + 12 + (beat % BAR == BAR - 1 ? 0 : chord[(BAR - 1 - beat % BAR) % chord.length]));
        var random = new Random(seed * 31L + beat);
        int tone = chord[random.nextInt(chord.length)];
        if (random.nextInt(5) == 0)
            tone += random.nextBoolean() ? 1 : 6;
        return wrap(TONIC + 12 + tone);
    }

    /** Folds a semitone into a note block's two octaves. */
    static int wrap(int semitone)
    {
        int folded = semitone % 24;
        return folded < 0 ? folded + 24 : folded;
    }
}
