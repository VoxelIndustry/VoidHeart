package net.voxelindustry.voidheart.common.invasion.keep.apostle;

/**
 * Every number of a keep's Apostle and the hall it folds. All are guesses until play tunes them.
 */
public final class ApostleBalance
{
    // Its body, and how it stands up to a party
    public static final double HEALTH          = 420;
    public static final double HEALTH_PER_MATE = 0.5;
    public static final double DAMAGE          = 13;
    public static final double SPEED           = 0.24;
    public static final double ARMOR           = 10;

    // One at a time from the city stage, the next this long after the last fell
    public static final int RESPAWN_TICKS = 20 * 60 * 20;
    // How long with nobody in its halls before it withdraws, whole again
    public static final int WITHDRAW_TICKS = 20 * 30;
    // How long it may stand out of its hall, fallen through a pit, before it steps back into it
    public static final int STRAY_TICKS = 20 * 3;

    // Its blow: it lifts its crozier so long, then strikes everything in reach before it
    public static final int    SMITE_WIND_UP = 14;
    public static final double SMITE_REACH   = 3.2;
    public static final int    SMITE_REST    = 30;

    // The face that speaks turns forward this often, a sermon's line each time
    public static final int FACE_TURN_MIN = 20 * 6;
    public static final int FACE_TURN_MAX = 20 * 10;
    public static final int FACES         = 5;

    // The false court: how often it casts it, and what each player sees of it
    public static final int    COURT_EVERY       = 20 * 16;
    public static final int    COURT_FIRST       = 20 * 3;
    public static final int    DOUBLES           = 3;
    public static final int    FALSE_FALLEN      = 2;
    // Their blows land at this share of the real thing's
    public static final double ILLUSION_HURTS    = 0.25;
    // How long one lasts unstruck, and how long a struck one takes to come apart
    public static final int    ILLUSION_LASTS    = 20 * 30;
    public static final int    ILLUSION_UNMAKING = 10;

    // Unmaking the hall: how often it turns a unit while it does, the dust's warning, the turn itself, and how long each stays turned
    public static final int UNMAKE_EVERY = 20 * 4;
    public static final int FOLD_DUST    = 20;
    public static final int FOLD_TURN    = 30;
    public static final int FOLD_HOLD    = 20 * 10;
    // How often a fold held back because it would strand someone looks again, and when it folds back anyway
    public static final int FOLD_RETRY   = 20;
    public static final int FOLD_FORCE   = 20 * 20;

    // Fervour: how often it preaches, how far its sermon carries and how long it drives the Fallen
    public static final int    SERMON_EVERY   = 20 * 10;
    public static final double SERMON_REACH   = 16;
    public static final int    FERVOUR_LASTS  = 20 * 9;
    public static final double FERVOUR_SPEED  = 0.35;
    public static final double FERVOUR_DAMAGE = 0.5;
    // How many of the fallen it raises at each sermon, and how long one takes to climb out of the floor
    public static final int RAISED_PER_SERMON = 2;
    public static final int RAISED_MOST       = 12;
    public static final int RAISING_TICKS     = 30;

    private ApostleBalance()
    {
    }
}
