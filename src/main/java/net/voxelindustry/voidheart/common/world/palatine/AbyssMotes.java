package net.voxelindustry.voidheart.common.world.palatine;

/**
 * Motes in the abyss's light: dust lifting slowly out of the abyss through the halls, thickest over it and thinning to a few high in the dark above,
 * brightening as the breath passes them.
 */
public final class AbyssMotes
{
    /** The share of the halls' ambient motes kept over the abyss, at the arrival's height and at the world's top. */
    public static final double OVER_ABYSS = 1;
    public static final double AT_ARRIVAL = 0.4;
    public static final double AT_TOP = 0.12;
    /** How much brighter a mote is at the breath's crest. */
    public static final double LIFT = 1.4;

    private AbyssMotes()
    {
    }

    /** The share of motes kept at a height: all of them from the abyss's top down, thinning to the arrival's height and on to the world's top. */
    public static double share(double y)
    {
        if (y <= Palatine.ABYSS_TOP)
            return OVER_ABYSS;
        if (y <= 0)
            return lerp((y - Palatine.ABYSS_TOP) / -Palatine.ABYSS_TOP, OVER_ABYSS, AT_ARRIVAL);
        return lerp(Math.min(1, y / Palatine.MAX_Y), AT_ARRIVAL, AT_TOP);
    }

    /** How bright a mote is, as a share over its own, with the breath's glow where it hangs. */
    public static double brightness(double glow)
    {
        return 1 + LIFT * glow;
    }

    private static double lerp(double t, double from, double to)
    {
        return from + (to - from) * t;
    }
}
