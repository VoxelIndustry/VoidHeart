package net.voxelindustry.voidheart.common.content.palatine.mask;

/** What a blow leaves of itself on someone with their back to a wall, by where it comes from. Pure and unit tested. */
public final class WallGuard
{
    /** How much of a blow from the front still lands. */
    public static final float LANDS = 0.35F;
    /** How far to either side of the way they face a blow still counts as from the front, in degrees. */
    public static final double FRONT = 70;
    /** How far behind their middle a wall may stand, in blocks. */
    public static final double BACK = 0.85;

    private WallGuard()
    {
    }

    /** Whether a blow from so far off, in blocks east and south, comes at the front of someone facing a yaw. */
    public static boolean fromFront(double yaw, double east, double south)
    {
        double away = Math.hypot(east, south);
        if (away < 1.0E-4)
            return false;
        double facing = Math.toRadians(yaw);
        double along = (-Math.sin(facing) * east + Math.cos(facing) * south) / away;
        return along >= Math.cos(Math.toRadians(FRONT)) - 1.0E-9;
    }

    public static float weigh(float damage)
    {
        return damage * LANDS;
    }
}
