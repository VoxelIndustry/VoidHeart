package net.voxelindustry.voidheart.common.content.abomination.chime;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What a wind chime sounds: low tubular bells struck a few at a time, each note doubled a beat out of tune, the clusters never closing on the lowest tube,
 * so they never settle. Its tubes are cut to the organ's intervals that grate, a minor second and a tritone apart, never a fifth or a third. While its
 * guardians fight it turns fast and rings out, cluster after cluster.
 */
public final class ChimeVoice
{
    /** Semitones above the lowest tube, one per tube, shortest last. */
    public static final int[]  TUBE_STEPS   = {0, 1, 6, 10, 11};
    public static final int    TUBES        = TUBE_STEPS.length;
    /** The lowest tube's pitch, as low as a sound plays. */
    public static final float  ROOT_PITCH   = 0.5F;
    /** How far out of tune each note's second voice rings, so the two beat against each other. */
    public static final float  DETUNE       = 0.018F;
    /** How far a struck tube wanders sharp of its pitch; never flat, since the lowest tube already plays as low as a sound goes. */
    public static final float  WANDER       = 0.01F;
    /** The lowest tube's length in pixels; the others are cut shorter as a struck tube's pitch goes, by the root of its pitch. */
    public static final float  ROOT_LENGTH  = 12;

    public static final int    QUIET_GAP_MIN = 60;
    public static final int    QUIET_GAP_MAX = 160;
    public static final int    ALARM_GAP_MIN = 6;
    public static final int    ALARM_GAP_MAX = 14;
    public static final int    QUIET_STEP_MIN = 4;
    public static final int    QUIET_STEP_MAX = 10;
    public static final int    ALARM_STEP_MIN = 2;
    public static final int    ALARM_STEP_MAX = 5;

    /** One tube struck, {@code delay} ticks after its cluster begins. */
    public record Note(int delay, int tube, float pitch, float volume)
    {
    }

    private ChimeVoice()
    {
    }

    /** A cluster of two to four notes, or three to five while it rings out, the last never on the lowest tube. */
    public static List<Note> cluster(Random random, boolean alarmed)
    {
        int count = alarmed ? 3 + random.nextInt(3) : 2 + random.nextInt(3);
        var notes = new ArrayList<Note>(count);
        int delay = 0;
        int previous = -1;
        for (int index = 0; index < count; index++)
        {
            int tube;
            do
                tube = random.nextInt(TUBES);
            while (tube == previous || index == count - 1 && tube == 0);
            float pitch = pitch(tube) * (1 + random.nextFloat() * WANDER);
            float volume = alarmed ? 0.9F + random.nextFloat() * 0.3F : 0.45F + random.nextFloat() * 0.3F;
            notes.add(new Note(delay, tube, pitch, volume));
            previous = tube;
            delay += alarmed ? between(random, ALARM_STEP_MIN, ALARM_STEP_MAX) : between(random, QUIET_STEP_MIN, QUIET_STEP_MAX);
        }
        return notes;
    }

    /** Ticks from the end of one cluster to the start of the next. */
    public static int gap(Random random, boolean alarmed)
    {
        return alarmed ? between(random, ALARM_GAP_MIN, ALARM_GAP_MAX) : between(random, QUIET_GAP_MIN, QUIET_GAP_MAX);
    }

    public static float pitch(int tube)
    {
        return ROOT_PITCH * ratio(tube);
    }

    /** A tube's length in pixels, to half a pixel. */
    public static float length(int tube)
    {
        return Math.round(ROOT_LENGTH / (float) Math.sqrt(ratio(tube)) * 2) / 2F;
    }

    private static float ratio(int tube)
    {
        return (float) Math.pow(2, TUBE_STEPS[tube] / 12D);
    }

    private static int between(Random random, int min, int max)
    {
        return min + random.nextInt(max - min + 1);
    }
}
