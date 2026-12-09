package net.voxelindustry.voidheart.common.content.forest;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;

/**
 * When a Corrupted Forest pool floods, worked out from its spring's position and the game time alone, so the server and every client agree with nothing
 * synced and no two pools keep step. A pool rests a while, stirs, floods out over the ground ring by ring, holds, then drains back ring by ring, the
 * outermost first.
 * <p>
 * Ring 0 is the sheet over the pool itself, ring 1 the ground next to its edge, and so on out to {@link #REACH}.
 */
public final class TideClock
{
    /** How many rings of ground the flood reaches past the sheet over the pool. */
    public static final int REACH = 3;
    public static final int REST_MIN = 800;
    public static final int REST_SPREAD = 600;
    /** The bubbling and gurgling before a flood. */
    public static final int STIR = 40;
    /** Each ring floods this long after the one before it: two blocks a second, slower than walking. */
    public static final int RING_TICKS = 10;
    public static final int HIGH = 160;

    public enum Stage
    {
        LOW, STIRRING, RISING, HIGH, DRAINING
    }

    private TideClock()
    {
    }

    public static long seed(BlockPos spring)
    {
        return HashCommon.murmurHash3(spring.asLong() ^ 0x71DEL);
    }

    public static int rest(long seed)
    {
        return REST_MIN + (int) Math.floorMod(seed, (long) REST_SPREAD + 1);
    }

    public static int sweep()
    {
        return (REACH + 1) * RING_TICKS;
    }

    public static int period(long seed)
    {
        return rest(seed) + STIR + sweep() + HIGH + sweep();
    }

    /** Where in its period the pool stands at this time. */
    static int tick(long seed, long time)
    {
        int period = period(seed);
        return (int) Math.floorMod(time + (seed >>> 20), (long) period);
    }

    public static Stage stage(long seed, long time)
    {
        int t = tick(seed, time) - rest(seed);
        if (t < 0)
            return Stage.LOW;
        if (t < STIR)
            return Stage.STIRRING;
        t -= STIR;
        if (t < sweep())
            return Stage.RISING;
        t -= sweep();
        if (t < HIGH)
            return Stage.HIGH;
        return Stage.DRAINING;
    }

    /**
     * How many rings stand flooded, from -1 for none to {@link #REACH} for all.
     */
    public static int rings(long seed, long time)
    {
        int t = tick(seed, time) - rest(seed) - STIR;
        if (t < 0)
            return -1;
        if (t < sweep())
            return t / RING_TICKS;
        t -= sweep();
        if (t < HIGH)
            return REACH;
        t -= HIGH;
        return REACH - 1 - t / RING_TICKS;
    }

    /** Ticks until the next stir begins, 0 while one is under way or the pool is flooded. */
    public static int untilStir(long seed, long time)
    {
        int t = tick(seed, time);
        int rest = rest(seed);
        return t < rest ? rest - t : 0;
    }
}
