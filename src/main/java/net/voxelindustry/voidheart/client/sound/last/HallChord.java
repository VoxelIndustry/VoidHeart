package net.voxelindustry.voidheart.client.sound.last;

import net.voxelindustry.voidheart.client.abomination.organ.Hall;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;

/**
 * The low chord held under the last scene, one voice to each window over a root for the seat: the root from afar, the others with the windows, each falling
 * silent as its own goes out. Pure and unit tested.
 */
final class HallChord implements Tone
{
    static final double         ROOT   = 73.42;
    /** Each window's voice over the root, counted along x. */
    private static final double[] OVER = { 9 / 4D, 3 / 2D, 1, 2, 3 };
    private static final double[] LOUD = { 0.30, 0.55, 0.60, 0.42, 0.14 };
    private static final double ROOT_LOUD = 0.75;
    private static final int    PARTIALS  = 7;
    private static final double DULL      = 1.55;
    /** How far its copies are tuned apart, which has them beat slowly. */
    private static final double[] APART   = { -0.0011, 0.0013 };
    private static final double DRY = 0.16, WET = 1.9, GAIN = 0.30;
    private static final double RINGS_FOR = 70;
    private static final double HUSHES_IN = 7;

    private final Hall       hall   = new Hall(RATE);
    private final double[][] phases = new double[OVER.length + 1][PARTIALS * APART.length];
    private final double[]   was    = new double[OVER.length + 1];
    private final double     from;
    private double           ticks;
    private double           hushed = 1;
    private volatile boolean hush;

    /** @param from the scene's tick it begins at */
    HallChord(double from)
    {
        this.from = from;
        ticks = from;
    }

    /** How loud a voice is at a moment of the scene, the last being the root. */
    static double loud(int voice, double ticks, double from)
    {
        double comes = Math.clamp((ticks - from) / 60, 0, 1);
        return voice == OVER.length ? ROOT_LOUD * LastWay.seat(ticks) * comes * comes : LOUD[voice] * LastWay.pane(voice, ticks) * Math.clamp(ticks / (90 + 25D * voice), 0, 1);
    }

    @Override
    public void hush()
    {
        hush = true;
    }

    @Override
    public boolean renderTick(float[] samples)
    {
        if (hushed <= 0 || ticks > LastWay.ENDS + RINGS_FOR)
            return false;
        var now = new double[was.length];
        for (int voice = 0; voice < now.length; voice++)
            now[voice] = loud(voice, ticks, from);
        for (int at = 0; at < samples.length; at++)
        {
            double through = at / (double) samples.length, sum = 0;
            for (int voice = 0; voice < now.length; voice++)
                sum += voice(voice, was[voice] + (now[voice] - was[voice]) * through);
            if (hush)
                hushed = Math.max(0, hushed - 1 / (HUSHES_IN * A_TICK));
            double heard = (sum * DRY + hall.echo((float) sum) * WET) * GAIN * hushed;
            samples[at] = (float) Math.tanh(heard);
        }
        System.arraycopy(now, 0, was, 0, now.length);
        ticks++;
        return true;
    }

    private double voice(int voice, double loud)
    {
        if (loud <= 0)
            return 0;
        double pitch = voice == OVER.length ? ROOT : ROOT * OVER[voice], sum = 0;
        for (int copy = 0; copy < APART.length; copy++)
            for (int partial = 0; partial < PARTIALS; partial++)
            {
                int at = copy * PARTIALS + partial;
                double phase = phases[voice][at] + pitch * (partial + 1) * (1 + APART[copy]) / RATE;
                phases[voice][at] = phase - Math.floor(phase);
                sum += Math.sin(phase * 2 * Math.PI) / Math.pow(partial + 1, DULL);
            }
        return sum * loud / APART.length;
    }
}
