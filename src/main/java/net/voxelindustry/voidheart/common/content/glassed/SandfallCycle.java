package net.voxelindustry.voidheart.common.content.glassed;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;

/**
 * A sandfall's rhythm, as a pure function of its position and the game time, like a smoker's: server and client work it out on their own.
 * The sheet itself is a stretch of falling sand: its head drops from the source once the pour starts, and once it stops the last of it falls away,
 * so what hurts and what is drawn are the same stretch.
 */
public final class SandfallCycle
{
    public enum Phase
    {
        DRY,
        TRICKLE,
        POURING
    }

    public static final int MIN_DRY_TICKS = 140;
    public static final int DRY_SPREAD_TICKS = 41;
    public static final int TRICKLE_TICKS = 20;
    public static final int POUR_TICKS = 100;
    /** How fast the head and the tail of the sheet fall, in blocks a tick. */
    public static final float FALL_SPEED = 0.9F;
    public static final int MAX_LENGTH = 32;

    private SandfallCycle()
    {
    }

    public static long seed(BlockPos pos)
    {
        return HashCommon.murmurHash3(pos.asLong() ^ 0x5A4D_FA11L);
    }

    private static int dryTicks(long seed)
    {
        return MIN_DRY_TICKS + (int) Long.remainderUnsigned(seed, DRY_SPREAD_TICKS);
    }

    public static int period(long seed)
    {
        return dryTicks(seed) + TRICKLE_TICKS + POUR_TICKS;
    }

    /** Ticks since the pour began, counting on through the dry spell that follows it. */
    public static int ticksIntoCycle(long seed, long gameTime)
    {
        return (int) Long.remainderUnsigned(gameTime + (seed >>> 16), period(seed));
    }

    public static Phase phase(long seed, long gameTime)
    {
        int ticks = ticksIntoCycle(seed, gameTime);
        if (ticks < POUR_TICKS)
            return Phase.POURING;
        return ticks >= period(seed) - TRICKLE_TICKS ? Phase.TRICKLE : Phase.DRY;
    }

    /**
     * The stretch of falling sand under the source, in blocks down from its underside, or null when there is none.
     *
     * @param length how far the sand can fall before it lands
     */
    public static float[] sheet(long seed, long gameTime, float partialTick, float length)
    {
        float time = ticksIntoCycle(seed, gameTime) + partialTick;
        float bottom = Math.min(length, time * FALL_SPEED);
        float top = time <= POUR_TICKS ? 0 : Math.min(length, (time - POUR_TICKS) * FALL_SPEED);
        if (bottom - top <= 0)
            return null;
        return new float[] { top, bottom };
    }
}
