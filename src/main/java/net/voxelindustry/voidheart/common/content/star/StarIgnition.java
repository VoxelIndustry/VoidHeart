package net.voxelindustry.voidheart.common.content.star;

/**
 * How a seed becomes a star, in ticks from the moment it takes light: its cracks go white, it shrinks to a point and out, there is one dark beat, and it
 * opens into the star. Pure, so it is unit tested.
 */
public final class StarIgnition
{
    public static final int WHITENS = 20;
    public static final int SHRUNK  = 32;
    /** When the star opens, and its light and sound come with it. */
    public static final int OPENS   = 42;
    public static final int TICKS   = 76;

    private static final float SWELLS       = 0.1F;
    private static final float OPENING      = 20;
    /** How far past its size it opens before it settles. */
    private static final float OVERSHOOT    = 1.9F;

    private StarIgnition()
    {
    }

    public static boolean over(double age)
    {
        return age >= TICKS;
    }

    /** What is shown of it, in blocks, between a seed's radius and a star's. */
    public static float radius(double age, float seed, float star)
    {
        if (age < WHITENS)
            return seed * (1 + SWELLS * (float) (age / WHITENS));
        if (age < SHRUNK)
        {
            float left = 1 - share(age, WHITENS, SHRUNK);
            return seed * (1 + SWELLS) * (1 - (1 - left) * (1 - left));
        }
        if (age < OPENS)
            return 0;
        float back = share(age, OPENS, OPENS + OPENING) - 1;
        return Math.max(0, star * (1 + (OVERSHOOT + 1) * back * back * back + OVERSHOOT * back * back));
    }

    /** How white it burns, 0 to 1. */
    public static float white(double age)
    {
        if (age < WHITENS)
            return share(age, 0, WHITENS);
        return age < OPENS ? 1 : 1 - share(age, OPENS, TICKS);
    }

    /** How far up the ribs its light has climbed, 0 to 1. */
    public static float climb(double age)
    {
        return share(age, OPENS, TICKS);
    }

    private static float share(double age, double from, double to)
    {
        return (float) Math.clamp((age - from) / (to - from), 0, 1);
    }
}
