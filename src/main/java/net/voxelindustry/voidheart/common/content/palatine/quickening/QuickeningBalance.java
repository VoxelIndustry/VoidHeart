package net.voxelindustry.voidheart.common.content.palatine.quickening;

/** Every number of the fight at the Seat's foot. */
public final class QuickeningBalance
{
    // Itself
    public static final double HEALTH = 1000, PER_MATE = 0.5;
    public static final int    EXPERIENCE = 400;
    public static final float  WIDE = 6, TALL = 14;
    /** How high over the floor it hangs, and how low it sinks once its crystal opens, a step at a time. */
    public static final double HANG = 6, SUNK = 1.5, SINK = 0.25;
    /** How near somebody must come to wake it. */
    public static final double WAKE_NEAR = 42;
    public static final int    EMPTY_TICKS = 100, DEATH_TICKS = 120;

    // Its limbs
    /** What a soft limb takes before it is cut away, and what each more of a party adds to that. */
    public static final float  SOFT_HEALTH = 220, SOFT_PER_MATE = 0.6F;
    public static final float  SOFT_WIDE = 4.5F, SOFT_TALL = 5;
    /** How far into the halls' breath a limb may still start growing, to have time to be cut. */
    public static final double LATEST = 0.55;

    // Its crystal open
    public static final int    GAPE_TICKS = 240;
    /** The most of its health one opening may cost it, after which it shuts. */
    public static final float  GAPE_SHARE = 0.24F;

    // Whole
    /** How long everyone has before they are thrown out of the halls once it is. */
    public static final int    FINISH_TICKS = 120;

    // Its moves
    public static final int    REST_TICKS = 34, REST_PER_HARD = 3;
    /** What a soft limb's blow lands for of a hard one's. */
    public static final float  SOFT_BLOW = 0.6F;
    public static final float  SPLINTER_DAMAGE = 14, SLAM_DAMAGE = 26, RAKE_DAMAGE = 18, GALE_DAMAGE = 4, HAND_DAMAGE = 12, COIL_DAMAGE = 16, SWEEP_DAMAGE = 24;
    public static final double GALE_PUSH = 0.12;
    public static final int    GALE_EVERY = 10, HAND_HOLD = 40;
    /** How high over what it stands on somebody's feet must be for what runs along the floor to pass under them. */
    public static final double OVER = 0.55;

    // What comes of it
    public static final int    SHARDS = 8;

    // The way in
    public static final int    GATE_TICKS = 20 * 60;

    private QuickeningBalance()
    {
    }
}
