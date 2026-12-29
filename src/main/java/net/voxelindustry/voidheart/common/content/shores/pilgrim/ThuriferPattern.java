package net.voxelindustry.voidheart.common.content.shores.pilgrim;

/**
 * The Thurifer's hymn, pure: at the end of its telegraph it swings its censer in time, and at each end of each swing a ring of false light runs out from
 * it along its hall's floor, rising and falling over whatever stands on the floor. A ring burns whoever's feet are on or near the floor as it passes, and
 * passes under whoever jumps it. Each step of its pattern adds a ring to the hymn and quickens its beat.
 */
public final class ThuriferPattern
{
    /** How many rings a hymn sends at first, and how many ticks apart, then how many more and how much quicker each step. */
    public static final int    RINGS       = 3;
    public static final int    RINGS_PER   = 1;
    public static final int    BEAT        = 18;
    public static final int    BEAT_PER    = 3;
    /** How fast a ring runs out, in blocks a tick, how wide its band is and how high over the floor feet must be to pass over it. */
    public static final double SPEED       = 0.3;
    public static final double BAND        = 0.8;
    public static final double HIGH        = 0.6;
    /** How hard it burns. */
    public static final float  DAMAGE      = 34;
    /** The peal it sings at whoever keeps to its side: how many rings, how many ticks apart, and how hard each throws whoever it burns back and up. */
    public static final int    PEAL        = 3;
    public static final int    PEAL_BEAT   = 12;
    public static final double PEAL_THROW  = 1.1;
    public static final double PEAL_UP     = 0.35;
    /** How far its censer swings either way at the height of the hymn, in radians, and how many ticks it takes to swing up into it and settle after. */
    public static final float  SWING       = 1.05F;
    public static final int    WIND        = 10;
    /** How long it stays at the move once its last ring has gone out. */
    public static final int    AFTER       = 10;

    private ThuriferPattern()
    {
    }

    /** How many rings a hymn sends at that step of its pattern. */
    public static int rings(int step)
    {
        return RINGS + RINGS_PER * step;
    }

    /** How many ticks apart a hymn's rings go out at that step. */
    public static int beat(int step)
    {
        return BEAT - BEAT_PER * step;
    }

    /** How many ticks after its telegraph a hymn sends that ring, from 0. */
    public static int sends(int step, int ring)
    {
        return ring * beat(step);
    }

    /** How many ticks after its telegraph a hymn's last ring goes out. */
    public static int last(int step)
    {
        return sends(step, rings(step) - 1);
    }

    /** How far a ring has run out at an age. */
    public static double radius(double age)
    {
        return age * SPEED;
    }

    /** Whether a ring's band passes over a place so far flat from where it rose during the tick that ends at that age. */
    public static boolean sweeps(int age, double distance)
    {
        double half = BAND / 2;
        return distance + half >= radius(age - 1) && distance - half <= radius(age);
    }

    /** Whether feet so high over the floor under them pass over a ring. */
    public static boolean clears(double above)
    {
        return above >= HIGH;
    }

    /**
     * How far its censer is swung forward, in radians, so many ticks after its telegraph, negative before it and back: it swings up into the hymn over
     * {@link #WIND} ticks, reaches the forward end of its swing as the first ring goes out and the other end at the next, and settles after the last.
     */
    public static float swing(float since, int step)
    {
        int beat = beat(step), last = last(step);
        if (since < 0)
            return SWING * ease(1 + since / WIND);
        float swung = SWING * (float) Math.cos(Math.PI * since / beat);
        if (since <= last)
            return swung;
        return SWING * (float) Math.cos(Math.PI * last / beat) * ease(1 - (since - last) / WIND);
    }

    private static float ease(float t)
    {
        float clamped = Math.clamp(t, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }
}
