package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * Where the light through a broken lancet falls, worked out from the window and the game time alone on server and client alike. The light comes down at a
 * slant that rises and falls over {@link #PERIOD_TICKS}, so the patch it lights creeps away from the wall and back. The patch is
 * {@link #HALF_WIDTH} either side of the window across, and {@link #HALF_DEPTH} either side of its middle along the light.
 */
public final class LightShaft
{
    /** A slow day: out and back in about four minutes. */
    public static final int PERIOD_TICKS = 4 * 60 * 20;
    public static final double LOWEST_SUN = Math.toRadians(32);
    public static final double HIGHEST_SUN = Math.toRadians(66);
    public static final double HALF_WIDTH = 0.8;
    public static final double HALF_DEPTH = 1.0;
    /** How high over the patch a creature still stands in the light. */
    public static final double HEIGHT = 3;

    private LightShaft()
    {
    }

    public static long seed(BlockPos window)
    {
        return it.unimi.dsi.fastutil.HashCommon.murmurHash3(window.asLong() ^ 0x5A4F7L);
    }

    /** The sun's height, in radians over the horizon, at this time. */
    public static double sun(long seed, double time)
    {
        double phase = (seed >>> 20) % PERIOD_TICKS;
        double cycle = 0.5 - 0.5 * Math.cos(2 * Math.PI * (time + phase) / PERIOD_TICKS);
        return LOWEST_SUN + (HIGHEST_SUN - LOWEST_SUN) * cycle;
    }

    /**
     * How far from the wall the middle of the lit patch lies, in blocks along the window's facing, for a window whose middle stands {@code height} over
     * the floor, kept within {@code reach}, the open floor in front of it. NaN when that floor is too short to hold the whole patch, which then lights
     * nothing rather than spilling onto what stands beyond.
     */
    public static double distance(long seed, double time, double height, double reach)
    {
        if (reach < 2 * HALF_DEPTH)
            return Double.NaN;
        return Math.min(reach - HALF_DEPTH, height / Math.tan(sun(seed, time)));
    }

    /**
     * Whether a point stands in the light, given as its offset from the wall's inner face at the window's middle: {@code along} into the room,
     * {@code across} along the wall and {@code above} the floor.
     */
    public static boolean lights(double along, double across, double above, double distance)
    {
        return Math.abs(across) <= HALF_WIDTH && Math.abs(along - distance) <= HALF_DEPTH && above >= -0.5 && above <= HEIGHT;
    }
}
