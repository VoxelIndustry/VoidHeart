package net.voxelindustry.voidheart.common.content.rime;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;

/**
 * A breach's gusts, as a pure function of its position and the game time, like a smoker's rhythm: server and client work it out apart, so nothing is
 * saved or synced. Each breach keeps a clock of its own, so a crossing can be timed.
 */
public final class BreachCycle
{
    public enum Phase
    {
        CALM,
        WARNING,
        BLOWING
    }

    public static final int MIN_CALM_TICKS = 100;
    public static final int CALM_SPREAD_TICKS = 41;
    public static final int WARNING_TICKS = 20;
    public static final int BLOWING_TICKS = 80;
    /** How long a gust takes to reach full strength, and to die away at its end. */
    public static final int SWELL_TICKS = 12;
    /** A gust breathes while it blows, never holding steady: its weakest moment against its strongest. */
    public static final float BREATH_LOW = 0.65F;
    public static final float BREATHS_PER_GUST = 2.5F;

    private BreachCycle()
    {
    }

    public static long seed(BlockPos pos)
    {
        return HashCommon.murmurHash3(pos.asLong() ^ 0x5EEDB4EAC4L);
    }

    private static int calmTicks(long seed)
    {
        return MIN_CALM_TICKS + (int) Long.remainderUnsigned(seed, CALM_SPREAD_TICKS);
    }

    public static int period(long seed)
    {
        return calmTicks(seed) + WARNING_TICKS + BLOWING_TICKS;
    }

    public static int ticksIntoCycle(long seed, long gameTime)
    {
        return (int) Long.remainderUnsigned(gameTime + (seed >>> 16), period(seed));
    }

    public static Phase phase(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime);
        int calm = calmTicks(seed);
        if (ticks < calm)
            return Phase.CALM;
        return ticks < calm + WARNING_TICKS ? Phase.WARNING : Phase.BLOWING;
    }

    /**
     * How many ticks until the breach next starts to blow, zero while it blows.
     */
    public static int ticksUntilBlowing(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime);
        int start = calmTicks(seed) + WARNING_TICKS;
        return ticks >= start ? 0 : start - ticks;
    }

    /**
     * How hard the gust blows, from 0 to 1: it swells in, breathes, and dies away, and is 0 outside its blowing.
     */
    public static float strength(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime) - calmTicks(seed) - WARNING_TICKS;
        if (ticks < 0)
            return 0;

        float swell = Math.min(1, Math.min(ticks + 1, BLOWING_TICKS - ticks) / (float) SWELL_TICKS);
        float breath = BREATH_LOW + (1 - BREATH_LOW) * (0.5F + 0.5F * (float) Math.cos(ticks * Math.PI * 2 * BREATHS_PER_GUST / BLOWING_TICKS));
        return swell * breath;
    }
}
