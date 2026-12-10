package net.voxelindustry.voidheart.common.world.shores;

/**
 * Throne sight, the light that sweeps a dominion from its citadel while its pilgrim stands. Every {@link #PERIOD} the light crosses the dominion seaward of
 * the citadel from one side to the other, west to east and back again on the next pass, then lies dark till the next. A player out under the sky in its
 * path is seen, less of them while sneaking, and anyone in the air is seen whether it passes or not. Pure: what the light catches, not what sets it off.
 * <p>
 * The light runs on the sight's own time: the game time shifted by an offset, and held still where it last halted on someone until the game time
 * catches up ({@link #at}). Halting moves the offset back by {@link #HALT}, so the pass carries on from where it stood.
 */
public final class ThroneSight
{
    public static final int PERIOD = 40 * 20;
    /** How long the light takes to cross the dominion. */
    public static final int SWEEP  = 12 * 20;

    /** The bearing the light starts and ends each pass at, either side of due seaward, in radians. */
    public static final double LIMIT          = Math.toRadians(88);
    /** Half the light's width, in radians, and how much of it a sneaking player is caught by. */
    public static final double HALF_WIDTH     = Math.toRadians(3);
    public static final double SNEAK_SHARE    = 0.4;
    /** How far from the eye the light still catches anyone, far enough to reach the strand's edge from any citadel. */
    public static final double RANGE          = 760;

    /** How high over the ground under them someone must be to count as in the air, more than a jump or a step down. */
    public static final int AIR_HEIGHT = 4;

    /** How long the light halts on whoever it catches. */
    public static final int HALT = 20;
    /** How far apart in its double period each dominion's light starts, by the golden share, so no two sweep side by side in step. */
    private static final double STAGGER = 2 * PERIOD * 0.618034;

    private ThroneSight()
    {
    }

    /** The sight's own time: the game time shifted by the offset, held at {@code held} until it passes it. */
    public static double at(double time, long offset, long held)
    {
        return Math.max(time + offset, held);
    }

    /** Which pass the light is on, or last made, at a sight time. */
    public static long pass(double at)
    {
        return (long) Math.floor(at / PERIOD);
    }

    /** The offset a dominion's light starts on, spread so neighbours' lights neither sweep together nor all turn the same way. */
    public static long stagger(int dominion)
    {
        return Math.floorMod(Math.round(dominion * STAGGER), 2L * PERIOD);
    }

    /** The offset that sets a pass running {@code share} of the way through at a game time, west to east. */
    public static long startingAt(long time, double share)
    {
        return Math.floorMod(-time, 2L * PERIOD) + Math.round(share * SWEEP);
    }

    /** How far into its pass the light is, 0 to 1, or a negative value while it lies dark. */
    public static double progress(double time, long offset)
    {
        return progress(time + offset);
    }

    /** {@link #progress(double, long)} at a sight time. */
    public static double progress(double at)
    {
        double inPeriod = at - Math.floor(at / PERIOD) * PERIOD;
        return inPeriod < SWEEP ? inPeriod / SWEEP : -1;
    }

    /** Whether this pass runs west to east, alternating each period. */
    public static boolean eastward(double time, long offset)
    {
        return eastward(time + offset);
    }

    public static boolean eastward(double at)
    {
        return Math.floorMod(pass(at), 2L) == 0;
    }

    /**
     * The bearing the light points along, in radians from due seaward (+z), positive toward the east (+x), or NaN while it lies dark.
     */
    public static double bearing(double time, long offset)
    {
        return bearing(time + offset);
    }

    /** {@link #bearing(double, long)} at a sight time. */
    public static double bearing(double at)
    {
        double progress = progress(at);
        if (progress < 0)
            return Double.NaN;
        double eased = progress * progress * (3 - 2 * progress);
        double swing = -LIMIT + 2 * LIMIT * eased;
        return eastward(at) ? swing : -swing;
    }

    /** The bearing of a place from the eye, as {@link #bearing} measures it. */
    public static double bearingTo(double eyeX, double eyeZ, double x, double z)
    {
        return Math.atan2(x - eyeX, z - eyeZ);
    }

    /**
     * Whether the light catches someone at a place: lit by it, out under the sky and within its reach. A sneaking player is caught only by its core.
     */
    public static boolean catches(double time, long offset, double eyeX, double eyeZ, double x, double z, boolean openSky, boolean sneaking)
    {
        return catches(time + offset, eyeX, eyeZ, x, z, openSky, sneaking);
    }

    /** {@link #catches(double, long, double, double, double, double, boolean, boolean)} at a sight time. */
    public static boolean catches(double at, double eyeX, double eyeZ, double x, double z, boolean openSky, boolean sneaking)
    {
        if (!openSky)
            return false;
        double dx = x - eyeX;
        double dz = z - eyeZ;
        if (dz <= 0 || dx * dx + dz * dz > RANGE * RANGE)
            return false;
        double bearing = bearing(at);
        if (Double.isNaN(bearing))
            return false;
        double half = sneaking ? HALF_WIDTH * SNEAK_SHARE : HALF_WIDTH;
        return Math.abs(bearingTo(eyeX, eyeZ, x, z) - bearing) <= half;
    }

    /** Whether someone this high over the ground under them, flying or gliding, is in the air and so always in sight. */
    public static boolean inTheAir(double overGround, boolean flying)
    {
        return flying || overGround > AIR_HEIGHT;
    }
}
