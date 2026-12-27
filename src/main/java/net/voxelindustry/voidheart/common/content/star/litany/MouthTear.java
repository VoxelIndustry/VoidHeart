package net.voxelindustry.voidheart.common.content.star.litany;

/**
 * How a {@link SunMouth} is seen to tear the air open and shut: open in uneven jerks, each giving a little back, its star going white as the last of them comes,
 * then its fire rising to the hole and bursting out of it as a beam that runs to where it lands; shut, the beam is cut at the hole and its last runs on out, and
 * the hole snaps to. Pure, so it is unit tested.
 */
public final class MouthTear
{
    // When each jerk comes, as a share of the time it takes to open, and how wide it leaves it
    private static final float[] JERKS = { 0.02F, 0.20F, 0.37F, 0.60F, 0.74F, 0.90F };
    private static final float[] WIDE  = { 0.14F, 0.27F, 0.48F, 0.62F, 0.86F, 1 };
    /** How long a jerk lasts, and how much of it is given back after. */
    private static final float   JERK  = 0.045F;
    private static final float   BACK  = 0.16F;

    /** Ticks before it pours that its star starts going white, and that its fire leaves the star. */
    private static final float WHITENS = 9;
    private static final float RISES   = 4;
    /** How white it burns all the while it pours, and the ticks it takes to come down to that. */
    private static final float WHITE   = 0.3F;
    private static final float SETTLES = 14;

    /** How far its beam's head runs in a tick, in blocks. */
    static final float RUNS = 14;
    /** How its tail gathers speed once it is cut, in blocks over the square of the ticks since, slow enough at first to be seen leaving. */
    private static final float TAIL = 1.2F;
    /** Ticks the hole stands on after the beam is cut, before it closes. */
    private static final float STANDS = 2;

    private MouthTear()
    {
    }

    /** How wide it stands, 0 to 1, so many ticks after it began to open. */
    public static float open(float held, int opens)
    {
        float at = held / opens;
        float wide = 0;
        for (int jerk = 0; jerk < JERKS.length && at > JERKS[jerk]; jerk++)
        {
            float since = (at - JERKS[jerk]) / JERK;
            float step = WIDE[jerk] - wide;
            float gone = Math.min(1, since);
            float eased = 1 - (1 - gone) * (1 - gone);
            // The last holds where it comes to
            float back = jerk == JERKS.length - 1 ? 0 : BACK * Math.clamp((since - 1) / 2, 0, 1);
            wide += step * (eased - back);
        }
        return wide;
    }

    /** When a jerk comes, in ticks after it began to open, for what flies off it. */
    public static float jerk(int which, int opens)
    {
        return JERKS[which] * opens;
    }

    public static int jerks()
    {
        return JERKS.length;
    }

    /** How much of that is left so many ticks after it was let go. */
    public static float shut(float since, boolean poured)
    {
        float closing = Math.clamp((since - (poured ? STANDS : 0)) / (SunMouth.SHUTS - STANDS), 0, 1);
        return 1 - closing * closing * closing;
    }

    /** How white its star burns. */
    public static float white(float held, int opens, float poured)
    {
        if (poured > 0)
            return 1 + (WHITE - 1) * Math.min(1, poured / SETTLES);
        float whitens = Math.clamp((held - opens + WHITENS) / (WHITENS - RISES), 0, 1);
        return whitens * whitens;
    }

    /** How far its fire has come up from the star to the hole, 0 to 1. */
    public static float fire(float held, int opens, float poured)
    {
        return poured > 0 ? 1 : Math.clamp((held - opens + RISES) / RISES, 0, 1);
    }

    /** How far from the hole its beam has come, and once it is cut how far from it the beam starts, in blocks. */
    public static float reached(float poured, float shut)
    {
        return (poured + shut) * RUNS;
    }

    public static float cutAt(float shut)
    {
        return shut * shut * TAIL;
    }
}
