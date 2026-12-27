package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Every number of a Verger. All are guesses until play tunes them.
 */
public final class VergerBalance
{
    public static final float HEALTH = 600;
    public static final int   EXPERIENCE = 90;

    // Its shape, in blocks: its length from mask to tail, how thick it is, and how far apart its limbs' boxes lie along it
    public static final double LENGTH  = 96;
    public static final float  THICK   = 3.8F;
    public static final double SPACING = 4;
    public static final int    JOINTS  = (int) (LENGTH / SPACING) + 1;
    /** How far out of a pier's middle the middle of its body goes round it, and past which it no longer holds to the pier and its plates gape. */
    public static final double COIL    = 6;
    public static final double GAPE_FROM = 7.5, GAPE_WHOLE = 10;

    // Blocks a tick: tending its pier, prowling it after someone, crossing to another, and drawing its tail over after
    public static final double TEND_SPEED  = 0.12;
    public static final double PROWL_SPEED = 0.5;
    public static final double CROSS_SPEED = 0.95;
    public static final double PULL_SPEED  = 0.6;

    // How near its pier someone may come before it stops and faces them, before it takes them for a threat, and how far they must go for it to turn back
    public static final double ROUSE_RANGE = 15;
    public static final double NEAR_RANGE  = 9;
    public static final double LEAVE_RANGE = 20;
    /** How far over or under its pier's foot it minds anyone. */
    public static final double STOREY_REACH = 26;
    // How far it follows, and how long someone must stay past that for it to let them go
    public static final double FOLLOW_RANGE = 72;
    public static final int    FORGET_TICKS = 160;
    /** The furthest pier it strays to from the one it was posted at. */
    public static final double LEASH = 160;

    // Its strike: how much of it leaves the pier and how far off its middle it reaches, the drawing back, the fall, how long its mask then lies there
    public static final int    REACH_JOINTS = 7;
    public static final double STRIKE_REACH = 24;
    public static final int    WINDUP_TICKS = 26;
    public static final int    LUNGE_TICKS  = 4;
    public static final int    HOLD_TICKS   = 18;
    public static final int    DRAW_TICKS   = 16;
    public static final int    REST_TICKS   = 40;
    public static final int    HURT_REST_TICKS = 24;
    /** How many strikes from one pier before it changes to another. */
    public static final int    STRIKES = 2;
    public static final double STRIKE_RADIUS = 2.4;
    public static final float  STRIKE_DAMAGE = 22;

    // Stretched between two piers: how far one may lie, how long it bars the way, how much of it takes hold of the second first, and what touching it does
    public static final double CROSS_REACH = 70;
    public static final int    BAR_TICKS   = 130;
    public static final double BAR_WRAP    = 30;
    public static final int    CROSS_REST  = 100;
    public static final double BAR_HEIGHT  = 5;
    /** How long its body is held where it lies stretched, once taken hold of. */
    public static final int    SEIZED_TICKS = 40;
    public static final float  SWEEP_DAMAGE = 12;
    public static final float  TOUCH_DAMAGE = 5;
    public static final int    TOUCH_TICKS  = 15;

    // What a blow tells: next to nothing on shut plates, whole where they gape, more on its mask
    public static final float PLATE_SHARE = 0.1F;
    public static final float MASK_SHARE  = 1.5F;

    // Its way through stone, where no pier leads to whoever it is after
    public static final int    NO_WAY_TICKS = 90;
    public static final int    SINK_TICKS   = 40;
    public static final int    RISE_TICKS   = 50;
    public static final int    SINK_REST    = 400;

    private VergerBalance()
    {
    }
}
