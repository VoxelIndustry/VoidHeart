package net.voxelindustry.voidheart.client.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn;

/**
 * One key's pipes, one for each stop drawn, speaking from {@code start} until {@code release}, in samples of the mixer's timeline. Each stop's pipe
 * speaks in a little later the larger it is, and each is a hair out of tune with the others, so that they beat softly as a real organ's do. A puff of
 * air sounds as the pipes start to speak, and a little stays under them while they hold.
 */
final class Pipe
{
    private static final double CHIFF_FADE     = 0.03;
    private static final double CHIFF_GAIN     = 4;
    private static final double CHIFF_HARMONIC = 3;
    private static final double CHIFF_CEILING  = 5000;
    private static final double CHIFF_Q        = 4;
    private static final double WIND_FLOOR     = 0.05;
    private static final double DETUNE_CENTS   = 1.6;
    private static final double SILENT         = 1e-4;

    final long start;

    private final long      release;
    private final float     level;
    private final float[][] tables;
    private final double[]  step;
    private final double[]  phase;
    private final double[]  rise;
    private final float[]   gains;
    private final double[]  speaking;
    private final double    fall;
    private final double    chiff;
    private final double    chiffFall;
    private final double    b0;
    private final double    a1;
    private final double    a2;

    private double  breath = 1;
    private double  x1;
    private double  x2;
    private double  y1;
    private double  y2;
    private int     noise;
    private boolean done;

    Pipe(OrganHymn.Note note, int ranks, long start, long release, int rate)
    {
        this.start = start;
        this.release = release;
        int midi = note.midi();
        double frequency = frequency(midi);
        var stops = Registration.of(note.voice(), ranks);
        level = Registration.level(note.voice());
        tables = new float[stops.size()][];
        step = new double[stops.size()];
        phase = new double[stops.size()];
        rise = new double[stops.size()];
        gains = new float[stops.size()];
        speaking = new double[stops.size()];
        for (int stop = 0; stop < stops.size(); stop++)
        {
            var drawn = stops.get(stop);
            double pitch = frequency * drawn.ratio() * Math.pow(2, DETUNE_CENTS * (unit(midi * 31 + stop) * 2 - 1) / 1200);
            tables[stop] = drawn.family().table(pitch, rate);
            step[stop] = pitch / rate;
            phase[stop] = unit((int) start * 17 + stop);
            rise[stop] = 1 - Math.exp(-1 / (drawn.family().speech / Math.sqrt(drawn.ratio()) * rate));
            gains[stop] = drawn.gain();
        }
        fall = Math.exp(-1 / (Registration.release(note.voice()) * rate));
        chiff = stops.getFirst().family().chiff * CHIFF_GAIN;
        chiffFall = Math.exp(-1 / (CHIFF_FADE * rate));

        double omega = 2 * Math.PI * Math.min(frequency * CHIFF_HARMONIC, CHIFF_CEILING) / rate;
        double alpha = Math.sin(omega) / (2 * CHIFF_Q);
        b0 = alpha / (1 + alpha);
        a1 = -2 * Math.cos(omega) / (1 + alpha);
        a2 = (1 - alpha) / (1 + alpha);
        noise = midi * 0x9E3779B1 ^ (int) start | 1;
    }

    static double frequency(int midi)
    {
        return 440 * Math.pow(2, (midi - 69) / 12D);
    }

    boolean done()
    {
        return done;
    }

    /** Its sound at sample {@code at}, the wind's sway stretching or squeezing every pipe's pitch alike. */
    double sample(long at, double wind)
    {
        boolean released = at >= release;
        double tone = 0;
        double loudest = 0;
        for (int stop = 0; stop < tables.length; stop++)
        {
            phase[stop] += step[stop] * wind;
            if (phase[stop] >= 1)
                phase[stop] -= 1;
            double place = phase[stop] * PipeFamily.TABLE;
            int index = (int) place;
            var table = tables[stop];
            double value = table[index] + (table[index + 1] - table[index]) * (place - index);
            speaking[stop] = released ? speaking[stop] * fall : speaking[stop] + (1 - speaking[stop]) * rise[stop];
            tone += value * gains[stop] * speaking[stop];
            loudest = Math.max(loudest, speaking[stop]);
        }
        breath = released ? breath * fall : WIND_FLOOR + (breath - WIND_FLOOR) * chiffFall;
        if (released && loudest < SILENT)
            done = true;
        return (tone + air() * chiff * breath) * level;
    }

    private double air()
    {
        noise ^= noise << 13;
        noise ^= noise >>> 17;
        noise ^= noise << 5;
        double in = noise / (double) Integer.MAX_VALUE;
        double out = b0 * (in - x2) - a1 * y1 - a2 * y2;
        x2 = x1;
        x1 = in;
        y2 = y1;
        y1 = out;
        return out;
    }

    /** A number from 0 to 1 that only depends on {@code seed}. */
    private static double unit(int seed)
    {
        int mixed = seed * 0x85EBCA6B;
        mixed ^= mixed >>> 13;
        mixed *= 0xC2B2AE35;
        mixed ^= mixed >>> 16;
        return (mixed >>> 1) / (double) Integer.MAX_VALUE;
    }
}
