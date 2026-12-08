package net.voxelindustry.voidheart.common.content.theatre;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The few notes an empty orchestra pit lets fall now and then: a phrase on a minor pentatonic scale, moving mostly by step, that never quite becomes a
 * tune. One of its notes is a quarter tone out, and it never comes home to its root.
 */
public final class TheatrePhrase
{
    public enum Instrument
    {
        HARP, FLUTE, BELL, BASS
    }

    /** One note: when it sounds after the one before, in ticks, and its pitch as vanilla's note sounds take it, 0.5 to 2. */
    public record Note(Instrument instrument, float pitch, int delay)
    {
    }

    /** A minor pentatonic over two octaves less its top, in semitones from the root. */
    static final int[] SCALE = { 0, 3, 5, 7, 10, 12, 15, 17, 19 };
    public static final int MIN_NOTES = 4;
    public static final int MAX_NOTES = 8;
    /** Roots in semitones from the note sounds' own pitch, low enough that the scale's top stays within an octave above. */
    static final int LOWEST_ROOT = -12;
    static final int HIGHEST_ROOT = -7;
    static final int[] DELAYS = { 4, 6, 6, 8, 8, 12 };
    /** How long a phrase may hold on a note before going on, as if the player lost their place. */
    static final int HESITATION = 20;
    static final float HESITATION_CHANCE = 0.2F;
    static final float BASS_CHANCE = 0.3F;
    static final float QUARTER_TONE = 0.5F;

    private TheatrePhrase()
    {
    }

    public static List<Note> compose(RandomGenerator random)
    {
        var instruments = new Instrument[] { Instrument.HARP, Instrument.FLUTE, Instrument.BELL };
        var instrument = instruments[random.nextInt(instruments.length)];
        int root = LOWEST_ROOT + random.nextInt(HIGHEST_ROOT - LOWEST_ROOT + 1);
        int length = MIN_NOTES + random.nextInt(MAX_NOTES - MIN_NOTES + 1);
        int sour = 1 + random.nextInt(length - 1);

        int degree = 1 + random.nextInt(4);
        var notes = new ArrayList<Note>();
        for (int index = 0; index < length; index++)
        {
            if (index > 0)
                degree = step(random, degree);
            // It never comes home: the last note is anything but the root
            if (index == length - 1 && SCALE[degree] % 12 == 0)
                degree = degree + 1 < SCALE.length ? degree + 1 : degree - 1;
            int tone = root + SCALE[degree];
            // The sour note leans toward the middle at the ends of the range, so no pitch goes past what a note can play
            float lean = tone >= HIGHEST_ROOT + SCALE[SCALE.length - 1] - 1 ? -QUARTER_TONE : tone <= LOWEST_ROOT + 1 ? QUARTER_TONE
                    : random.nextBoolean() ? QUARTER_TONE : -QUARTER_TONE;
            float semitones = tone + (index == sour ? lean : 0);
            int delay = index == 0 ? 0 : DELAYS[random.nextInt(DELAYS.length)];
            if (index > 0 && random.nextFloat() < HESITATION_CHANCE)
                delay += HESITATION;
            notes.add(new Note(instrument, pitch(semitones), delay));
            if (index == 0 && random.nextFloat() < BASS_CHANCE)
                notes.add(new Note(Instrument.BASS, pitch(root + SCALE[0] + 12), 0));
        }
        return notes;
    }

    /** Mostly a step up or down the scale, now and then a leap of two, never past its ends. */
    private static int step(RandomGenerator random, int degree)
    {
        int move = random.nextInt(5) == 0 ? 2 : 1;
        if (random.nextBoolean())
            move = -move;
        int next = degree + move;
        if (next < 0 || next >= SCALE.length)
            next = degree - move;
        return Math.clamp(next, 0, SCALE.length - 1);
    }

    static float pitch(float semitones)
    {
        return (float) Math.pow(2, semitones / 12);
    }
}
