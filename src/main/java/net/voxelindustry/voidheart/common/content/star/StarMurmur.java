package net.voxelindustry.voidheart.common.content.star;

/**
 * When a star under its nursery is heard, and how high: a murmur now and then in its own voice, lower the larger and lighter it is, and thuds as it chokes, which
 * come faster and higher the nearer it is to flaring. Pure, so it is unit tested.
 */
public final class StarMurmur
{
    /** Ticks from one murmur to the next, and from one gulp of what it is fed to the next. */
    public static final int MURMURS_EVERY = 110;
    public static final int GULPS_EVERY   = 30;

    // Ticks between two thuds and their pitch, as it starts to tremble and as it is about to flare
    private static final int   THUDS_SLOWEST = 24;
    private static final int   THUDS_FASTEST = 5;
    private static final float THUD_LOWEST   = 0.8F;
    private static final float THUD_HIGHEST  = 1.5F;

    private static final float SIZE_LOWERS   = 0.1F;
    private static final float WEIGHT_RAISES = 0.2F;

    private StarMurmur()
    {
    }

    /** @param weight from -1, swollen, to 1, dense */
    public static float pitch(int size, double weight)
    {
        return (float) (1.1F - SIZE_LOWERS * size + WEIGHT_RAISES * Math.clamp(weight, -1, 1));
    }

    /** @param tremble how near it is to flaring, over 0 and up to 1 */
    public static int thudsEvery(double tremble)
    {
        return (int) Math.round(THUDS_SLOWEST + (THUDS_FASTEST - THUDS_SLOWEST) * Math.clamp(tremble, 0, 1));
    }

    public static float thudPitch(double tremble)
    {
        return (float) (THUD_LOWEST + (THUD_HIGHEST - THUD_LOWEST) * Math.clamp(tremble, 0, 1));
    }

    /** How high the beam over a seed hums, climbing as it is kindled. */
    public static float humPitch(double kindled)
    {
        return (float) (0.8 + 0.5 * Math.clamp(kindled, 0, 1));
    }
}
