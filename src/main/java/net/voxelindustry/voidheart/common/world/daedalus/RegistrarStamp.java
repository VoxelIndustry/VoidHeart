package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The Registrar's stamp. With a foe within {@link #NOTICE} it opens its ledger for {@link #TELL_TICKS}, then brings the stamp down on whoever stands
 * before it ({@link #lands}). The item in a stamped player's main hand is filed into the empty catalogue drawer of its room farthest from them
 * ({@link #pick}), so they must run for it, and it then keeps by that drawer ({@link #straysFrom}). Pure, so it is unit tested.
 */
public final class RegistrarStamp
{
    /** How long its ledger lies open before the stamp comes down, in ticks. */
    public static final int    TELL_TICKS     = 20;
    /** How long it stands over its ledger after stamping. */
    public static final int    RECOVER_TICKS  = 12;
    /** Ticks between stamps, counted from the end of one. */
    public static final int    COOLDOWN_TICKS = 240;
    /** How near a foe must stand for it to open its ledger. */
    public static final double NOTICE         = 4;
    /** How far before its middle the stamp comes down, beyond the half width of whoever it falls on. */
    public static final double REACH          = 3;
    /** How far either side of where it faces the stamp falls, in degrees. */
    public static final double HALF_ARC       = 50;
    /** How much higher or lower than its feet a foe's may stand to be stamped. */
    public static final double RISE           = 1.5;
    public static final float  DAMAGE         = 14;
    /** How near the drawer it keeps by it stands, and how far from it it goes after a foe. */
    public static final double POST           = 2.5;
    public static final double LEASH          = 7;

    private RegistrarStamp()
    {
    }

    /**
     * Whether the stamp falls on a creature standing this far from its feet, as it faces this way.
     *
     * @param yaw       where it faces, as a Minecraft yaw: south is 0, west 90
     * @param halfWidth half the width of the creature
     */
    public static boolean lands(double dx, double dy, double dz, float yaw, double halfWidth)
    {
        if (Math.abs(dy) > RISE)
            return false;
        double across = Math.sqrt(dx * dx + dz * dz);
        if (across - halfWidth > REACH)
            return false;
        if (across <= halfWidth)
            return true;
        double forwardX = -Math.sin(Math.toRadians(yaw));
        double forwardZ = Math.cos(Math.toRadians(yaw));
        double cos = (dx * forwardX + dz * forwardZ) / across;
        return cos >= Math.cos(Math.toRadians(HALF_ARC));
    }

    /**
     * The drawer a stamped player's item is filed into: the empty one farthest from them.
     *
     * @param drawers each drawer's x and z
     * @param full    which of them already hold something
     * @return its index, or -1 when every drawer is full
     */
    public static int pick(double[][] drawers, boolean[] full, double fromX, double fromZ)
    {
        int best = -1;
        double bestDistance = -1;
        for (int index = 0; index < drawers.length; index++)
        {
            if (full[index])
                continue;
            double dx = drawers[index][0] - fromX;
            double dz = drawers[index][1] - fromZ;
            double distance = dx * dx + dz * dz;
            if (distance > bestDistance)
            {
                best = index;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Whether it has strayed far enough from the drawer it keeps to go back: past its post, and not after a foe still within its leash of it. */
    public static boolean straysFrom(double fromDrawer, double foeFromDrawer)
    {
        return fromDrawer > POST && (foeFromDrawer < 0 || foeFromDrawer > LEASH);
    }

    /** Whether it may go after a foe while keeping a drawer: only one within its leash of it. */
    public static boolean mayChase(double foeFromDrawer)
    {
        return foeFromDrawer <= LEASH;
    }
}
