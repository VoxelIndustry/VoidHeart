package net.voxelindustry.voidheart.common.content.foundry;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;

/**
 * A drop press's beat, as a pure function of its position and the game time, like a smoker's rhythm: server and client work it out apart, so nothing is
 * saved or synced. Each press keeps a clock of its own, so a crossing can be timed by watching it.
 * <p>
 * The hammer rests up, rises a little higher as a warning, falls in a few ticks, stays down a moment and winds back up.
 */
public final class PressCycle
{
    public enum Phase
    {
        REST,
        WARNING,
        FALLING,
        DOWN,
        LIFTING
    }

    public static final int MIN_REST_TICKS = 50;
    public static final int REST_SPREAD_TICKS = 41;
    public static final int WARNING_TICKS = 16;
    public static final int FALL_TICKS = 4;
    public static final int DOWN_TICKS = 10;
    public static final int LIFT_TICKS = 30;
    /** How far the hammer draws up into its housing as it warns, in blocks. */
    public static final double WARNING_RISE = 0.25;

    private PressCycle()
    {
    }

    public static long seed(BlockPos pos)
    {
        return HashCommon.murmurHash3(pos.asLong() ^ 0x9E55D20FL);
    }

    private static int restTicks(long seed)
    {
        return MIN_REST_TICKS + (int) Long.remainderUnsigned(seed, REST_SPREAD_TICKS);
    }

    public static int period(long seed)
    {
        return restTicks(seed) + WARNING_TICKS + FALL_TICKS + DOWN_TICKS + LIFT_TICKS;
    }

    public static int ticksIntoCycle(long seed, long gameTime)
    {
        return (int) Long.remainderUnsigned(gameTime + (seed >>> 20), period(seed));
    }

    public static Phase phase(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime) - restTicks(seed);
        if (ticks < 0)
            return Phase.REST;
        if (ticks < WARNING_TICKS)
            return Phase.WARNING;
        ticks -= WARNING_TICKS;
        if (ticks < FALL_TICKS)
            return Phase.FALLING;
        ticks -= FALL_TICKS;
        return ticks < DOWN_TICKS ? Phase.DOWN : Phase.LIFTING;
    }

    /**
     * Whether the hammer lands on this tick: the last of its fall, when the server crushes whatever stands on the die.
     */
    public static boolean isImpact(long seed, long gameTime)
    {
        return ticksIntoCycle(seed, gameTime) == restTicks(seed) + WARNING_TICKS + FALL_TICKS - 1;
    }

    /**
     * How many ticks until the hammer next lands, zero on the tick it does.
     */
    public static int ticksUntilImpact(long seed, long gameTime)
    {
        int impact = restTicks(seed) + WARNING_TICKS + FALL_TICKS - 1;
        return Math.floorMod(impact - ticksIntoCycle(seed, gameTime), period(seed));
    }

    /**
     * How far down the hammer hangs, in blocks below its rest, from 0 at rest to {@code travel} on the die. It rises a little above its rest while warning,
     * so that reads as a negative drop.
     *
     * @param time the game time with the partial tick, for drawing
     */
    public static double drop(long seed, double time, int travel)
    {
        long whole = (long) Math.floor(time);
        double partial = time - whole;
        double ticks = ticksIntoCycle(seed, whole) + partial - restTicks(seed);
        if (ticks < 0)
            return 0;
        if (ticks < WARNING_TICKS)
            return -WARNING_RISE * smooth(ticks / WARNING_TICKS);
        ticks -= WARNING_TICKS;
        if (ticks < FALL_TICKS)
        {
            // Falls from its raised height, gathering speed, and lands on the last tick of its fall
            double fall = Math.min(1, ticks / (FALL_TICKS - 1));
            return -WARNING_RISE + (travel + WARNING_RISE) * fall * fall;
        }
        ticks -= FALL_TICKS;
        if (ticks < DOWN_TICKS)
            return travel;
        ticks -= DOWN_TICKS;
        return travel * (1 - smooth(Math.min(1, ticks / LIFT_TICKS)));
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }
}
