package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Every number of a Gisant. All are guesses until play tunes them.
 */
public final class GisantBalance
{
    public static final float HEALTH = 240;
    public static final int   EXPERIENCE = 50;

    // Its body's box, and the box of its mask, which its helm opens on
    public static final float  WIDTH = 2.8F, HEIGHT = 7.8F;
    public static final float  MASK_SIZE = 1.6F;
    public static final double MASK_UP = 6.3, KNEEL_MASK_UP = 4.2, MASK_AHEAD = 0.6;

    // Waking: how long its helm and robe take to open, and how far it steps out of where it stood
    public static final int    WAKE_TICKS = 44;
    public static final double STEP_OUT   = 4;

    // Its stride, in blocks a tick, how near its place across from its twin it must come, and how long it tries before it goes by the stone
    public static final double STRIDE = 0.34;
    public static final double STATION = 6, STATION_NEAR = 1.6;
    public static final int    STATION_MOST = 70;
    public static final float  TURN = 9;

    // The glaive: how far out it cuts, what it leaves unhurt round its own feet, and the height band the sweep cuts over the ground
    public static final double REACH = 9.5, INSIDE = 1.8;
    public static final double SWEEP_LOW = 0.35, SWEEP_HIGH = 1.05;
    /** How far to either side of the way it faces a sweep goes, in degrees. */
    public static final double SWEEP_ARC = 115;
    public static final int    SWEEP_WINDUP = 20, SWEEP_TICKS = 8, SWEEP_REST = 14;
    public static final float  SWEEP_DAMAGE = 18;
    /** The cleave, down one line, the blade then held by the floor. */
    public static final int    CLEAVE_WINDUP = 22, CLEAVE_TICKS = 3, CLEAVE_REST = 26;
    public static final double CLEAVE_HALF = 1.3;
    public static final float  CLEAVE_DAMAGE = 26;
    /** How long before a form lands it no longer turns after its foe. */
    public static final int    SET_TICKS = 7;
    /** How long it rests between two forms, and how many it works before it goes by the stone. */
    public static final int    REST_TICKS = 16;
    public static final int    FORMS = 3;

    // Its steel turns part of a blow while it stands; its mask takes more, and all of it as it kneels
    public static final float STEEL_SHARE = 0.6F, CLOSED_SHARE = 0.25F, MASK_SHARE = 1.5F, KNEEL_SHARE = 1.5F, KNEEL_MASK_SHARE = 2.5F;
    /** What it takes before it goes down, how quickly it steadies, how long it then kneels and how long after nothing staggers it. */
    public static final float POISE = 36, STEADIES = 0.12F;
    public static final int   KNEEL_TICKS = 80, STEADY_TICKS = 100;
    /** What a blow of theirs turned aside takes from the poise of both, two within a few seconds bringing them down however much they steady between. */
    public static final float PARRIED = 24;

    // Its way through the stone
    public static final int    SINK_TICKS = 16, AWAY_TICKS = 16, RISE_TICKS = 14;
    /** How near a foe a sleeper must stand for it to come out of it. */
    public static final double OUT_NEAR = 14;

    /** How far a foe may go, and how long it works at one it can't come at, before it goes back to its place. */
    public static final double LEASH = 48;
    public static final int    NO_FORM_TICKS = 260;
    /** How far off a struck sleeper wakes it, and how near a wicket it guards. */
    public static final double SLEEPER_REACH = 40, DOOR_REACH = 14;
    /** How long it stands closed before it is the statue again. */
    public static final int    CLOSE_TICKS = 24;

    private GisantBalance()
    {
    }
}
