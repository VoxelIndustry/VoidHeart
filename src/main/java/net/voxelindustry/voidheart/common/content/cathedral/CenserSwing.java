package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * A censer's swing, worked out from its anchor and the game time alone, on server and client alike, so nothing is synced. It hangs from the underside of
 * its anchor on a chain long enough to bring it to head height over the floor, and swings like a pendulum of that length: a long chain swings slower. Each
 * censer starts its swing at a point of its own, so neighbours never keep step.
 * <p>
 * How wide it swings is the widest of {@link #AMPLITUDES} whose whole swept arc, censer and chain both, meets nothing solid, so the same rule places it in
 * the plan and in the world.
 */
public final class CenserSwing
{
    /** How high over the floor the censer's middle passes at the bottom of its swing: a standing player's chest. */
    public static final double BOB_HEIGHT = 1.5;
    /** Half the censer's size, as the box that strikes. */
    public static final double BOB_HALF = 0.3;
    /** The swings tried, widest first, in degrees either side of hanging straight down. */
    public static final double[] AMPLITUDES = { 50, 40, 30, 22 };
    /** The shortest chain worth swinging. */
    public static final double MIN_LENGTH = 4;
    public static final double MOST_LENGTH = 24;
    /** Ticks per second, and the pull that sets a pendulum's period, in blocks a second squared. */
    private static final double TICKS_PER_SECOND = 20;
    private static final double GRAVITY = 9.81;
    /** Slows the swing past a real pendulum's, so it reads as heavy and stately and can be timed. */
    private static final double SLOWNESS = 1.35;
    /** How finely an arc is walked when testing it, in degrees. */
    private static final double ARC_STEP = 2.5;
    private static final double CHAIN_STEP = 0.5;

    /** Whether the cell at x, y, z holds something solid. */
    @FunctionalInterface
    public interface Solid
    {
        boolean test(int x, int y, int z);
    }

    private CenserSwing()
    {
    }

    public static long seed(BlockPos anchor)
    {
        return it.unimi.dsi.fastutil.HashCommon.murmurHash3(anchor.asLong() ^ 0xCE45E2L);
    }

    /** The swing's period, in ticks, for a chain this long. */
    public static int period(double length)
    {
        return (int) Math.round(2 * Math.PI * Math.sqrt(length / GRAVITY) * TICKS_PER_SECOND * SLOWNESS);
    }

    /** The chain's angle from hanging straight down, in radians, positive toward the way the censer faces. */
    public static double angle(long seed, double time, double length, double amplitudeDegrees)
    {
        int period = period(length);
        double phase = (seed >>> 20) % period;
        return Math.toRadians(amplitudeDegrees) * Math.sin(2 * Math.PI * (time + phase) / period);
    }

    /** How fast the angle changes, in radians a tick. */
    public static double angularSpeed(long seed, double time, double length, double amplitudeDegrees)
    {
        int period = period(length);
        double phase = (seed >>> 20) % period;
        double omega = 2 * Math.PI / period;
        return Math.toRadians(amplitudeDegrees) * omega * Math.cos(omega * (time + phase));
    }

    /** The censer's middle, as an offset from the pivot: along the swing, then up (negative). */
    public static double along(double angle, double length)
    {
        return Math.sin(angle) * length;
    }

    public static double up(double angle, double length)
    {
        return -Math.cos(angle) * length;
    }

    /**
     * The widest of {@link #AMPLITUDES} the censer can swing without meeting anything solid, or 0 if none is clear.
     *
     * @param pivotX the pivot, the middle of its anchor's underside
     * @param stepX  the way the censer swings, a unit step along x or z
     */
    public static double clearAmplitude(Solid solid, double pivotX, double pivotY, double pivotZ, int stepX, int stepZ, double length)
    {
        for (double amplitude : AMPLITUDES)
        {
            if (isClear(solid, pivotX, pivotY, pivotZ, stepX, stepZ, length, amplitude))
                return amplitude;
        }
        return 0;
    }

    private static boolean isClear(Solid solid, double pivotX, double pivotY, double pivotZ, int stepX, int stepZ, double length, double amplitude)
    {
        // Between two samples the censer travels at most half a step's arc from the nearer one, in the plane it swings in, so its box grows by that much
        // along the swing and up: the swept arc is covered whole, never only at the samples
        double swept = BOB_HALF + length * Math.toRadians(ARC_STEP / 2);
        double halfX = stepX != 0 ? swept : BOB_HALF, halfZ = stepZ != 0 ? swept : BOB_HALF;
        int steps = (int) Math.ceil(2 * amplitude / ARC_STEP);
        for (int step = 0; step <= steps; step++)
        {
            double angle = Math.toRadians(Math.min(amplitude, -amplitude + step * ARC_STEP));
            double x = pivotX + stepX * along(angle, length), y = pivotY + up(angle, length), z = pivotZ + stepZ * along(angle, length);
            if (boxBlocked(solid, x, y, z, halfX, swept, halfZ))
                return false;
        }
        // The chain, from just under the pivot to the censer's top, walked at half the step so it doesn't slip past a block between samples
        int chainSteps = 2 * steps;
        for (int step = 0; step <= chainSteps; step++)
        {
            double angle = Math.toRadians(Math.min(amplitude, -amplitude + step * ARC_STEP / 2));
            for (double reach = CHAIN_STEP; reach < length - BOB_HALF; reach += CHAIN_STEP)
            {
                if (blocked(solid, pivotX + stepX * along(angle, reach), pivotY + up(angle, reach), pivotZ + stepZ * along(angle, reach)))
                    return false;
            }
        }
        return true;
    }

    /** Whether any cell the box of these half sizes around x, y, z overlaps is solid. */
    private static boolean boxBlocked(Solid solid, double x, double y, double z, double halfX, double halfY, double halfZ)
    {
        int minX = Mth.floor(x - halfX), maxX = Mth.floor(x + halfX);
        int minY = Mth.floor(y - halfY), maxY = Mth.floor(y + halfY);
        int minZ = Mth.floor(z - halfZ), maxZ = Mth.floor(z + halfZ);
        for (int cx = minX; cx <= maxX; cx++)
        {
            for (int cy = minY; cy <= maxY; cy++)
            {
                for (int cz = minZ; cz <= maxZ; cz++)
                {
                    if (solid.test(cx, cy, cz))
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean blocked(Solid solid, double x, double y, double z)
    {
        return solid.test(Mth.floor(x), Mth.floor(y), Mth.floor(z));
    }
}
