package net.voxelindustry.voidheart.client.abomination.organ;

/** A kind of organ pipe: the strength of each harmonic in its steady tone, the breath of air as it starts to speak, and how long it takes to. */
enum PipeFamily
{
    PRINCIPAL(0.12F, 0.045, 1, 0.55F, 0.32F, 0.22F, 0.13F, 0.09F, 0.06F, 0.045F, 0.03F, 0.02F, 0.015F, 0.01F),
    OPEN_FLUTE(0.22F, 0.035, 1, 0.2F, 0.08F, 0.035F, 0.015F),
    STOPPED_FLUTE(0.16F, 0.06, 1, 0.03F, 0.24F, 0.015F, 0.07F, 0, 0.025F),
    REED(0.04F, 0.02, 1, 0.85F, 0.72F, 0.6F, 0.5F, 0.42F, 0.35F, 0.29F, 0.24F, 0.2F, 0.16F, 0.13F, 0.1F, 0.08F, 0.06F, 0.05F);

    static final int TABLE = 2048;

    /** Harmonics may reach this share of the sample rate before they fold back down as noise. */
    private static final double HARMONIC_CEILING = 0.42;

    final float  chiff;
    final double speech;

    private final float[]   harmonics;
    private final float[][] tables;

    PipeFamily(float chiff, double speech, float... harmonics)
    {
        this.chiff = chiff;
        this.speech = speech;
        this.harmonics = harmonics;
        tables = new float[harmonics.length + 1][];
    }

    /** One period of its tone, {@link #TABLE} samples and the first again, holding only the harmonics a pipe at this frequency can sound. */
    float[] table(double frequency, int rate)
    {
        int count = (int) Math.clamp(rate * HARMONIC_CEILING / frequency, 1, harmonics.length);
        var table = tables[count];
        if (table == null)
            tables[count] = table = build(count);
        return table;
    }

    private float[] build(int count)
    {
        var table = new float[TABLE + 1];
        double peak = 0;
        for (int at = 0; at < TABLE; at++)
        {
            double angle = 2 * Math.PI * at / TABLE;
            double value = 0;
            for (int harmonic = 0; harmonic < count; harmonic++)
                value += harmonics[harmonic] * Math.sin((harmonic + 1) * angle + harmonic * harmonic * 0.7);
            table[at] = (float) value;
            peak = Math.max(peak, Math.abs(value));
        }
        for (int at = 0; at < TABLE; at++)
            table[at] /= (float) peak;
        table[TABLE] = table[0];
        return table;
    }
}
