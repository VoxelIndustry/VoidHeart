package net.voxelindustry.voidheart.client.curse;

import java.util.SplittableRandom;

/**
 * When the rider on a bearer's back shifts its grip, how it turns its head, and how it slides off at the end, from the curse's seed and age alone, so
 * every client watching the bearer sees it alike.
 */
public final class StigmaTimeline
{
    /** The first shift comes at least this long in, then each a while after the last. */
    public static final int FIRST_SHIFT    = 300;
    public static final int SHIFT_GAP      = 400;
    public static final int SHIFT_SPREAD   = 500;
    public static final int SHIFT_TICKS    = 24;
    /** How long it takes to slide off the bearer's back at the end, and how long of that it takes to come apart. */
    public static final int SLIDE_TICKS    = 50;
    public static final int DISSOLVE_TICKS = 25;
    /** How fast it turns its head, and how far round it turns it either way, and up or down. */
    public static final float TURN_STEP   = 4;
    public static final float YAW_LIMIT   = 110;
    public static final float PITCH_LIMIT = 50;

    private StigmaTimeline()
    {
    }

    /**
     * Which of the bearer's shoulders its head rests over: 1 on the left, -1 on the right.
     */
    public static int side(long seed)
    {
        return (seed & 1) == 0 ? 1 : -1;
    }

    /**
     * When the shift after the given tick begins.
     */
    public static int nextShift(long seed, int after)
    {
        var random = new SplittableRandom(seed);
        int at = FIRST_SHIFT + random.nextInt(SHIFT_SPREAD);
        while (at + SHIFT_TICKS <= after)
            at += SHIFT_GAP + random.nextInt(SHIFT_SPREAD);
        return at;
    }

    /**
     * How far through letting go and gripping again it is: rising from 0 to 1 halfway through a shift and back, and 0 the rest of the time.
     */
    public static float shift(long seed, float age)
    {
        int at = nextShift(seed, (int) age);
        float into = (age - at) / SHIFT_TICKS;
        if (into <= 0 || into >= 1)
            return 0;
        return (float) Math.sin(into * Math.PI);
    }

    /**
     * How far it has slid down the bearer's back, from 0 to 1 over the last {@link #SLIDE_TICKS}, slowly at first.
     */
    public static float slide(float age, int duration)
    {
        float into = (age - (duration - SLIDE_TICKS)) / SLIDE_TICKS;
        if (into <= 0)
            return 0;
        into = Math.min(into, 1);
        return into * into;
    }

    /**
     * How much of it is left as it comes apart, from 1 to 0 over the last {@link #DISSOLVE_TICKS}.
     */
    public static float remaining(float age, int duration)
    {
        return Math.clamp((duration - age) / DISSOLVE_TICKS, 0F, 1F);
    }

    /**
     * Turns toward an angle at most {@code step} at a time. The head can't turn round its back, so it never takes the short way across it: from one
     * side to the other it swings past the front.
     */
    public static float turn(float current, float desired, float step)
    {
        return current + Math.clamp(desired - current, -step, step);
    }

    public static float wrap(float degrees)
    {
        float wrapped = degrees % 360;
        if (wrapped >= 180)
            wrapped -= 360;
        if (wrapped < -180)
            wrapped += 360;
        return wrapped;
    }
}
