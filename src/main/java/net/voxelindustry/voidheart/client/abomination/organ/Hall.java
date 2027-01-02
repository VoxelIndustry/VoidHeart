package net.voxelindustry.voidheart.client.abomination.organ;

/**
 * The stone hall an organ sounds in: Jezar's Freeverb in one channel, eight damped combs in parallel then four all-passes in series, behind a short
 * delay before the first echo returns.
 */
public final class Hall
{
    private static final int[]  COMBS      = { 1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617 };
    private static final int[]  ALL_PASSES = { 556, 441, 341, 225 };
    private static final int    TUNED_RATE = 44100;
    private static final double PRE_DELAY  = 0.025;
    private static final float  INPUT      = 0.015F;
    private static final float  FEEDBACK   = 0.9F;
    private static final float  DAMPING    = 0.3F;
    private static final float  ALL_PASS   = 0.5F;

    private final float[][] combs;
    private final int[]     combAt;
    private final float[]   combLow;
    private final float[][] allPasses;
    private final int[]     allPassAt;
    private final float[]   delay;
    private       int       delayAt;

    public Hall(int rate)
    {
        combs = new float[COMBS.length][];
        for (int comb = 0; comb < COMBS.length; comb++)
            combs[comb] = new float[COMBS[comb] * rate / TUNED_RATE];
        combAt = new int[COMBS.length];
        combLow = new float[COMBS.length];
        allPasses = new float[ALL_PASSES.length][];
        for (int pass = 0; pass < ALL_PASSES.length; pass++)
            allPasses[pass] = new float[ALL_PASSES[pass] * rate / TUNED_RATE];
        allPassAt = new int[ALL_PASSES.length];
        delay = new float[(int) (PRE_DELAY * rate)];
    }

    public float echo(float dry)
    {
        float in = delay[delayAt] * INPUT;
        delay[delayAt] = dry;
        delayAt = (delayAt + 1) % delay.length;

        float out = 0;
        for (int comb = 0; comb < combs.length; comb++)
        {
            var line = combs[comb];
            int at = combAt[comb];
            float back = line[at];
            combLow[comb] = back * (1 - DAMPING) + combLow[comb] * DAMPING;
            line[at] = in + combLow[comb] * FEEDBACK;
            combAt[comb] = (at + 1) % line.length;
            out += back;
        }
        for (int pass = 0; pass < allPasses.length; pass++)
        {
            var line = allPasses[pass];
            int at = allPassAt[pass];
            float back = line[at];
            line[at] = out + back * ALL_PASS;
            allPassAt[pass] = (at + 1) % line.length;
            out = back - out;
        }
        return out;
    }
}
