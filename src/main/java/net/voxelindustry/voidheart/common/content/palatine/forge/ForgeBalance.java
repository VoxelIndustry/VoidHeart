package net.voxelindustry.voidheart.common.content.palatine.forge;

/** Every number of the forge master's fight. All are guesses until play tunes them. Lengths are blocks, times ticks. */
public final class ForgeBalance
{
    public static final float  HEALTH     = 950;
    public static final double PER_MATE   = 0.5;
    public static final int    EXPERIENCE = 400;
    public static final float  WIDE = 2.2F, TALL = 5;

    /** How long after his fall he is back at work, how long he works on with the forge left empty, and how near one comes before he looks up. */
    public static final int    RETURN_TICKS = 30 * 60 * 20;
    public static final int    EMPTY_TICKS  = 200;
    public static final double WAKE_NEAR    = 13;
    /** How far from where he stood he fights, called up out of any forge. */
    public static final double STRAY = 48;

    /** The least of his health a blow may leave him while so many of his weapons are unbroken. */
    public static final float[] FLOORS = { 0, 0.35F, 0.51F, 0.67F, 0.84F };
    /** What of a blow tells: at work, at the anvil, with a weapon just broken, and once he falters. */
    public static final float  WORK_SHARE = 0.5F, TEMPER_SHARE = 1.25F, SHATTER_SHARE = 1.5F, FALTER_SHARE = 1.75F;
    /** How much of his health must be struck from him at the anvil before the weapon on it breaks. */
    public static final float  BREAKS_AT = 0.08F;

    public static final double STRIDE = 0.3;
    public static final float  TURN   = 9;
    public static final int    REST_TICKS = 16;

    public static final int    WORK_EVERY = 34, WORK_BLOW = 20;
    public static final int    TAKE_TICKS = 30, TAKE_DRAWN = 14;
    public static final int    LEAP_WINDUP = 8, LEAP_TICKS = 16;
    public static final double LEAP_HIGH = 6;
    public static final int    TEMPER_TICKS = 190, TEMPER_FIRST = 14, TEMPER_EVERY = 18;
    public static final int    SHATTER_TICKS = 50;
    /** How near the anvil's face his hammer finds whoever stands on it. */
    public static final double ANVIL_REACH = 2.6;
    public static final float  ANVIL_DAMAGE = 14;

    // The rings his blows send out along the floor
    public static final double RING_SPEED = 0.6, RING_REACH = 22;
    public static final float  RING_DAMAGE = 8;

    // The needle: three thrusts, then the threads drawn
    public static final int    LUNGE_WINDUP = 16, LUNGE_TICKS = 6, LUNGE_REST = 6, LUNGE_EACH = LUNGE_WINDUP + LUNGE_TICKS + LUNGE_REST, LUNGES = 3;
    public static final int    SEAM_AT = 5;
    public static final float  LUNGE_TURN = 18;
    public static final double LUNGE_FAR = 12, LUNGE_HALF = 1.7, SEAM_BEHIND = 6;
    public static final float  LUNGE_DAMAGE = 12;
    public static final int    UNSEAM_TICKS = 42;
    public static final double UNSEAM_REACH = 24;
    public static final float  UNSEAM_DAMAGE = 7, UNSEAM_CUT = 30;

    // The scythe: safe close in to him, under its shaft
    public static final int    REAP_WINDUP = 20, REAP_TICKS = 8, REAP_REST = 16;
    public static final double REAP_REACH = 10, REAP_INSIDE = 3.4;
    public static final float  REAP_DAMAGE = 18;
    public static final int    GATHER_WINDUP = 34, GATHER_TICKS = 10, GATHER_REST = 18;
    public static final double GATHER_REACH = 14, GATHER_PULL = 0.14;
    public static final int    RAISE_AT = 16, RAISE_TICKS = 30, RAISED_MOST = 4;

    // The pike and the hole it opens
    public static final int    THROW_WINDUP = 18, THROW_TICKS = 32, THROW_WAIT = 90;
    public static final double THROW_SPEED = 1.7, HOLE_DRAG = 0.085;
    public static final float  PIKE_DAMAGE = 14, CRUSH = 4, WARP_CRUSH = 5, BURST_MOST = 18;
    public static final int    STOMP_FIRST = 16, STOMP_EVERY = 28, STOMPS = 3, STOMP_MOST = 130;
    public static final int    FALLS_AT = 18, SINK_TICKS = 8, PLUNGE_TICKS = 44;

    // The repeater: bolts that tie whoever they hit to the floor
    public static final int    VOLLEY_WINDUP = 16, VOLLEY_EVERY = 9, VOLLEY_BOLTS = 4, VOLLEY_REST = 14;
    public static final double BOLT_SPEED = 1.5, TIE = 5;
    public static final float  BOLT_DAMAGE = 6;
    public static final int    BOLT_FLIES = 60, BOLT_STICKS = 24, TIE_TICKS = 110;
    public static final int    CINCH_AT = 6, CINCH_TICKS = 50, REEL_TICKS = 36;
    public static final double CINCHED = 0.7, CINCH_RADIUS = 3;
    public static final float  CINCH_DAMAGE = 20;
    /** How long somebody may keep to the air before he has them down, how high that is, and how long before he does so again. */
    public static final int    ALOFT_TICKS = 60, ALOFT_REST = 80;
    public static final double ALOFT = 4.5;

    // His hammer and his unfinished work, with every weapon broken
    public static final int    SMITE_LAND = LEAP_WINDUP + LEAP_TICKS, SMITE_TICKS = SMITE_LAND + 26;
    public static final double SMITE_RADIUS = 3.6;
    public static final float  SMITE_DAMAGE = 22;
    public static final int    GRASP_WINDUP = 18, GRASP_TICKS = 6, GRASP_REST = 14;
    public static final double GRASP_LONG = 17, GRASP_HALF = 1.4;
    public static final float  GRASP_DAMAGE = 10;
    public static final int    FLURRY_EACH = 14, FLURRY_BLOW = 9, FLURRY_BLOWS = 3, FLURRY_REST = 14;
    public static final double FLURRY_REACH = 6, FLURRY_HALF = 55;
    public static final float  FLURRY_DAMAGE = 13;
    public static final int    LAST_ATTACKS = 3, FALTER_TICKS = 90, DEATH_TICKS = 90;

    private ForgeBalance()
    {
    }
}
