package net.voxelindustry.voidheart.common.content.monastery;

/**
 * How thick the Windward Monastery's cloud is, as a pure function of the game time and where one stands. Two slow swells of different lengths ride
 * across the cube with the wind, so banks roll in and thin out over a minute or so, never in step, and crossing a long bridge carries one into or out
 * of a bank.
 */
public final class CloudDrift
{
    /** The long swell, a bank rolling in and out, and the short one riding on it, in ticks. Their ratio is far from whole, so the sum never repeats soon. */
    public static final double LONG_PERIOD = 1300;
    public static final double SHORT_PERIOD = 470;
    /** How far a swell travels in a period: the banks drift at about a block every seven ticks, close to the gusts' own drift. */
    public static final double LONG_WAVELENGTH = 180;
    public static final double SHORT_WAVELENGTH = 70;
    private static final double LONG_WEIGHT = 0.62;
    private static final double SHORT_WEIGHT = 0.38;
    private static final double SHORT_PHASE = 1.3;

    /** The fog's end at its thinnest and thickest, as a share of the biome's own. */
    public static final float OPEN_END = 1.3F;
    public static final float THICK_END = 0.42F;
    /** The fog's start at its thinnest and thickest, as a share of the biome's own: in a thick bank the fog begins almost at one's feet. */
    public static final float OPEN_START = 1.5F;
    public static final float THICK_START = 0.3F;

    private CloudDrift()
    {
    }

    /**
     * @return how dense the cloud is, from 0 (open) to 1 (a thick bank)
     */
    public static double density(double time, double x, double z)
    {
        // Both swells travel the same way along the diagonal, as the cube has no one wind
        double along = (x + z) * Math.sqrt(0.5);
        double slow = Math.sin(2 * Math.PI * (time / LONG_PERIOD - along / LONG_WAVELENGTH));
        double fast = Math.sin(2 * Math.PI * (time / SHORT_PERIOD - along / SHORT_WAVELENGTH) + SHORT_PHASE);
        double wave = slow * LONG_WEIGHT + fast * SHORT_WEIGHT;
        // Smoothed at the ends, so the fog lingers at its thickest and thinnest instead of turning back at once
        double t = (wave + 1) / 2;
        return t * t * (3 - 2 * t);
    }

    public static float endScale(double density)
    {
        return (float) (OPEN_END + (THICK_END - OPEN_END) * density);
    }

    public static float startScale(double density)
    {
        return (float) (OPEN_START + (THICK_START - OPEN_START) * density);
    }
}
