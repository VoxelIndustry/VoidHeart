package net.voxelindustry.voidheart.client.util;

/**
 * The game time as animations read it. Added to a partial tick as it is, a level's time is a float, which past 8.4 million ticks, some 117 hours of play,
 * holds nothing finer than a whole tick: everything it drives then moves in 20 steps a second however many frames are drawn, and fewer as the world ages.
 */
public final class GameClock
{
    /**
     * Short enough that a float still tells 64 moments apart in every tick, and a multiple of 360 and of most periods, so turns and pulses run on through
     * the wrap. What else it drives jumps once, every 3.6 hours.
     */
    static final long WRAP = 259_200;

    private GameClock()
    {
    }

    /** The time for whatever repeats: sways, spins, scrolls and pulses. It wraps, so never compare it with a kept game time; {@link #exact} is for that. */
    public static float looping(long gameTime, float partialTicks)
    {
        return looping(gameTime, partialTicks, WRAP);
    }

    /**
     * The time into a loop of a known period, from 0 up to the period, for what must come round without a jump. For a loop that starts at a kept game time,
     * pass the ticks since then.
     */
    public static float looping(long gameTime, float partialTicks, long period)
    {
        return Math.floorMod(gameTime, period) + partialTicks;
    }

    /** The time itself, for what is measured from a kept game time or follows a clock the server shares. Subtract or wrap it before casting it to a float. */
    public static double exact(long gameTime, float partialTicks)
    {
        return gameTime + (double) partialTicks;
    }
}
