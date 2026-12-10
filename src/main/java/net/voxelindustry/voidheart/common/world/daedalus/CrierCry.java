package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The Crier's cry: a bellow out of its own bell-mouth and out of every speaking horn within {@link #REACH} of it at once. Each mouth blasts a cone along
 * the way it faces, {@link #OWN_REACH} blocks long from the Crier and {@link #HORN_REACH} from a horn, widening at {@link #HALF_ANGLE_DEGREES} to each
 * side; what stands in one is struck, shoved away from the mouth and deafened. Pure, so it is unit tested.
 */
public final class CrierCry
{
    /** How long the bellows draw in before it cries, the tell. */
    public static final int    TELL_TICKS         = 24;
    /** How long it holds still after crying. */
    public static final int    RECOVER_TICKS      = 10;
    public static final int    COOLDOWN_TICKS     = 160;
    /** How far from the Crier a horn cries with it. */
    public static final double REACH              = 24;
    public static final double OWN_REACH          = 6;
    public static final double HORN_REACH         = 5;
    public static final double HALF_ANGLE_DEGREES = 40;
    /** How far above or below the mouth a body may stand and still be caught: about the height of a passage. */
    public static final double VERTICAL           = 2.2;
    /** Within this of a mouth, whatever way it faces, a body is caught. */
    static final double        POINT_BLANK        = 0.8;
    public static final float  DAMAGE             = 10;
    public static final int    DEAF_TICKS         = 80;
    /** How fast a body is shoved off the mouth, in blocks a tick, which carries it about two blocks along a floor. */
    public static final double SHOVE_SPEED        = 0.9;
    public static final double SHOVE_LIFT         = 0.3;

    private static final double TAN_HALF_ANGLE = Math.tan(Math.toRadians(HALF_ANGLE_DEGREES));

    private CrierCry()
    {
    }

    /**
     * Whether a body stands in the cone a mouth blasts: ahead of it, no further along than the reach, no further to the side than the cone has widened
     * there plus the body's own half width, and level enough with the mouth.
     *
     * @param dirX      the way the mouth faces, a unit vector on the floor
     * @param dirZ      the way the mouth faces, a unit vector on the floor
     * @param halfWidth half the body's width
     */
    public static boolean inCone(double apexX, double apexY, double apexZ, double dirX, double dirZ, double reach,
                                 double x, double y, double z, double halfWidth)
    {
        if (Math.abs(y - apexY) > VERTICAL)
            return false;
        double dx = x - apexX;
        double dz = z - apexZ;
        if (dx * dx + dz * dz <= POINT_BLANK * POINT_BLANK)
            return true;
        double along = dx * dirX + dz * dirZ;
        if (along <= 0 || along - halfWidth > reach)
            return false;
        double aside = Math.abs(dx * dirZ - dz * dirX);
        return aside <= along * TAN_HALF_ANGLE + halfWidth;
    }

    /**
     * How far across the flat a cone of this reach can catch a body as wide as given, from its apex: the bounds to search for what {@link #inCone}
     * may accept.
     */
    public static double extent(double reach, double halfWidth)
    {
        double along = Math.max(reach + halfWidth, POINT_BLANK);
        return Math.hypot(along, along * TAN_HALF_ANGLE + halfWidth) + halfWidth;
    }

    /** Whether a horn this far from the Crier cries with it. */
    public static boolean inReach(double distanceSqr)
    {
        return distanceSqr <= REACH * REACH;
    }

    /**
     * The push a body caught at this point gets, away from the mouth along the floor, lessened by its knockback resistance. Straight ahead when it stands on
     * the mouth.
     *
     * @return x, y and z of its new motion
     */
    public static double[] shove(double apexX, double apexZ, double dirX, double dirZ, double x, double z, double knockbackResistance)
    {
        double dx = x - apexX;
        double dz = z - apexZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1e-3)
        {
            dx = dirX;
            dz = dirZ;
            length = 1;
        }
        double speed = SHOVE_SPEED * Math.max(0, 1 - knockbackResistance);
        return new double[] { dx / length * speed, SHOVE_LIFT * Math.max(0, 1 - knockbackResistance), dz / length * speed };
    }
}
