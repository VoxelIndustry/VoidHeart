package net.voxelindustry.voidheart.client.glebe;

import java.util.SplittableRandom;

/**
 * How one eye of a Teeming harvest behaves, a tick at a time, pure so that it is unit tested. It lifts its lid a moment after someone comes near, looks where
 * they are a beat late and in jumps, blinks, and shuts when they look straight at it. To look out of another side of what it is on, it shuts first. No two keep
 * time, nor open as far, and some never do.
 */
final class LidWatch
{
    /** One eye in so many never opens. */
    static final int SLEEPERS = 5;
    /** How long it takes to lift its lid and to drop it, in ticks. */
    static final int LIFTS    = 10, DROPS = 3;
    /** How long it waits before lifting it for someone, and how long it stays shut after they stop staring. */
    static final int WAITS_LEAST = 4, WAITS_MOST = 14, SHY = 20;
    private static final int LOOKS_LEAST = 8, LOOKS_MOST = 20;
    private static final int BLINKS_LEAST = 60, BLINKS_MOST = 200, BLINK = 3;
    /** How far off its middle, as a share of how far they stand out, someone is before it turns to them. */
    private static final float TURNS = 0.3F;

    private final SplittableRandom random;
    private final boolean          sleeps;
    /** How much of its opening it uses. */
    private final float            widest;
    /** Which way it leans when they stand right before it. */
    private final int              leans;

    private float lifted;
    private int   wait, blink, look;
    private int   across, up;
    private int   side = -1;

    LidWatch(long seed)
    {
        random = new SplittableRandom(seed);
        sleeps = random.nextInt(SLEEPERS) == 0;
        widest = random.nextInt(3) == 0 ? 0.7F : 1;
        leans = random.nextBoolean() ? 1 : -1;
        wait = between(WAITS_LEAST, WAITS_MOST);
        blink = between(BLINKS_LEAST, BLINKS_MOST);
    }

    private int between(int least, int most)
    {
        return least + random.nextInt(most - least + 1);
    }

    /**
     * @param near   whether someone it watches is near
     * @param stared whether they look straight at it
     * @param facing the side of what it is on that faces them most, or -1 with none
     * @param toward how far across that side from its middle they stand, against how far out, and {@code over} how far up
     */
    void tick(boolean near, boolean stared, int facing, float toward, float over)
    {
        if (lifted == 0)
            side = facing;
        if (!near)
            wait = Math.max(wait, between(WAITS_LEAST, WAITS_MOST));
        else if (stared)
            wait = SHY;
        else if (wait > 0)
            wait--;

        if (--blink < -BLINK)
            blink = between(BLINKS_LEAST, BLINKS_MOST);
        boolean opens = !sleeps && near && !stared && wait == 0 && side == facing && side >= 0 && blink > 0;
        lifted = Math.clamp(lifted + (opens ? 1F / LIFTS : -1F / DROPS), 0, 1);

        if (--look <= 0)
        {
            look = between(LOOKS_LEAST, LOOKS_MOST);
            across = Math.abs(toward) < TURNS ? 0 : toward < 0 ? -1 : 1;
            up = Math.abs(over) < TURNS ? 0 : over < 0 ? -1 : 1;
        }
    }

    /** The side it looks out of, or -1 before it has one. */
    int side()
    {
        return side;
    }

    /** How many rows of an eye it shows, of one so many pixels high, none when shut. */
    int rows(int pixels)
    {
        int most = pixels - 1;
        return Math.min(Math.max(1, Math.round(most * widest)), (int) (lifted * most + 0.01F));
    }

    /** Which of an eye's pictures it shows, on the row of `glebe_lid_textures.lua`'s sheet for that size. */
    int picture(int pixels)
    {
        int rows = rows(pixels);
        if (rows == 0)
            return -1;
        if (pixels == 3)
            return (rows - 1) * 3 + across + 1;
        int right = (across == 0 ? leans : across) > 0 ? 1 : 0;
        return rows < 3 ? (rows - 1) * 2 + right : 4 + right + (up > 0 ? 0 : 2);
    }
}
