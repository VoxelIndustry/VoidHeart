package net.voxelindustry.voidheart.client.sound.last;

import net.voxelindustry.voidheart.client.abomination.organ.Hall;

/** One stroke of a great bell, tuned to the chord it falls into. Pure and unit tested. */
final class HallBell implements Tone
{
    /** Each partial over the strike's own pitch, how loud it is and how many seconds it takes to fall by two thirds. */
    private static final double[][] PARTIALS = { { 0.5, 0.55, 5.5 }, { 1, 0.62, 3.6 }, { 1.2, 0.34, 2.6 }, { 1.5, 0.22, 1.9 }, { 2, 0.58, 1.7 }, { 2.52, 0.20, 0.9 },
            { 3.01, 0.26, 0.8 }, { 4.17, 0.16, 0.45 }, { 5.43, 0.10, 0.28 }, { 6.8, 0.06, 0.16 } };
    private static final double STRIKE = HallChord.ROOT * 2;
    private static final double DRY = 0.62, WET = 1.5, GAIN = 0.42, ATTACK = 0.004, SECONDS = 13, FADES = 3, HUSHES_IN = 7;

    private final Hall       hall   = new Hall(RATE);
    private final int        ends   = (int) (SECONDS * RATE);
    private int              at;
    private double           hushed = 1;
    private volatile boolean hush;

    @Override
    public void hush()
    {
        hush = true;
    }

    @Override
    public boolean renderTick(float[] samples)
    {
        if (hushed <= 0 || at >= ends)
            return false;
        for (int index = 0; index < samples.length; index++, at++)
        {
            double seconds = at / (double) RATE, sum = 0;
            for (var partial : PARTIALS)
                sum += Math.sin(2 * Math.PI * STRIKE * partial[0] * seconds) * partial[1] * Math.exp(-seconds / partial[2]);
            sum *= Math.min(1, seconds / ATTACK);
            if (hush)
                hushed = Math.max(0, hushed - 1 / (HUSHES_IN * A_TICK));
            double fades = Math.clamp((SECONDS - seconds) / FADES, 0, 1);
            samples[index] = (float) Math.tanh((sum * DRY + hall.echo((float) sum) * WET) * GAIN * hushed * fades);
        }
        return true;
    }
}
