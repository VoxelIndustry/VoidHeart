package net.voxelindustry.voidheart.common.content.monastery;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;

/**
 * A terrace's wind, as a pure function of its bell yoke's position and the game time, like a Rime breach's gusts: server and client work it out apart,
 * so nothing is saved or synced. Each terrace keeps a clock of its own, so the bells across the cube ring out of step.
 */
public final class GustCycle
{
    public enum Phase
    {
        CALM,
        WARNING,
        BLOWING
    }

    public static final int MIN_CALM_TICKS = 140;
    public static final int CALM_SPREAD_TICKS = 41;
    public static final int WARNING_TICKS = 30;
    public static final int BLOWING_TICKS = 60;
    /** How long a gust takes to build to full strength, and to die away at its end. */
    public static final int SWELL_TICKS = 10;
    public static final int FADE_TICKS = 6;

    private GustCycle()
    {
    }

    public static long seed(BlockPos pos)
    {
        return HashCommon.murmurHash3(pos.asLong() ^ 0x6057BE11L);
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
     * How many ticks until the wind next blows, zero while it blows.
     */
    public static int ticksUntilBlowing(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime);
        int start = calmTicks(seed) + WARNING_TICKS;
        return ticks >= start ? 0 : start - ticks;
    }

    /**
     * How hard the gust blows, from 0 to 1: it builds over its first half second, holds, and drops at its end. 0 outside its blowing.
     */
    public static float strength(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime) - calmTicks(seed) - WARNING_TICKS;
        if (ticks < 0)
            return 0;
        float build = Math.min(1, (ticks + 1) / (float) SWELL_TICKS);
        float fade = Math.min(1, (BLOWING_TICKS - ticks) / (float) FADE_TICKS);
        return Math.min(build, fade);
    }
}
