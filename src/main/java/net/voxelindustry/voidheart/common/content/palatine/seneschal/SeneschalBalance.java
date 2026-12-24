package net.voxelindustry.voidheart.common.content.palatine.seneschal;

/** Every number of the High Seneschal's fight. All are guesses until play tunes them. Lengths are blocks, times ticks. */
public final class SeneschalBalance
{
    public static final float  HEALTH     = 1100;
    public static final double PER_MATE   = 0.5;
    public static final int    EXPERIENCE = 400;

    /** How many statues it wears before it comes down, and the share of its health left as each breaks. */
    public static final int     STATUES = 3;
    public static final float[] BREAKS  = { 850F / 1100, 600F / 1100, 350F / 1100 };

    /** How near one must be to be in its court, how long the court stands empty before it closes, and how long after its fall it comes back. */
    public static final double COURT        = 96;
    public static final int    EMPTY_TICKS  = 200;
    public static final int    RETURN_TICKS = 30 * 60 * 20;

    // What of a blow tells: on its chest while its socket is shut and while it receives, on a hand in the air and on one laid on the floor
    public static final float SHUT_SHARE = 0.08F, OPEN_SHARE = 1.5F, HAND_SHARE = 0.1F, LAID_SHARE = 0.3F, FALTER_SHARE = 2;

    // Its body's box at the chest, one hand's, and its own once it stands
    public static final float CHEST_BOX = 3.2F, HAND_WIDE = 7, HAND_TALL = 3.4F, STAND_WIDE = 2.4F, STAND_TALL = 9.6F;

    // A hand brought down
    public static final double SLAM_RADIUS = 5.2;
    public static final float  SLAM_DAMAGE = 22, REFUSED_DAMAGE = 26;
    // A hand drawn along the floor, how far to either side of its statue, how wide it cuts and how high
    public static final double SWEEP_FAR = 46, SWEEP_HALF = 4.2, SWEEP_HIGH = 4;
    public static final float  SWEEP_DAMAGE = 18;
    // Two hands shut on someone
    public static final double CLAP_FAR = 34, CLAP_HALF = 4, CLAP_HIGH = 6;
    public static final float  CLAP_DAMAGE = 24;
    // Somebody flying, taken out of the air
    public static final double PLUCK_REACH = 5;
    public static final float  PLUCK_DAMAGE = 14;
    /** How far any hand reaches from under its shoulder, along the way and across it. */
    public static final double REACH_ALONG = 90, REACH_ACROSS = 60;

    /** How long it holds still between two acts, how many acts it does before it calls a rule, and how long a rule is said before it is kept. */
    public static final int HOLD_TICKS = 22, ACTS = 3, CALL_TICKS = 50;
    /** How long its arm lies down for whoever kept a rule, and how long before that its other shivers. */
    public static final int RECEIVE_TICKS = 560, WARN_TICKS = 50;
    /** How often, while it receives, a light runs down its arm to be knelt to, how fast, and what it does to whoever stands. */
    public static final int    BOW_EVERY = 150, BOW_FIRST = 90;
    public static final float  BOW_DAMAGE = 8;
    /** Waking in a statue, one breaking, and how long it goes along the floor at the most between two. */
    public static final int ARRIVE_TICKS = 80, SPENT_TICKS = 84, PASS_TICKS = 110;
    /** How far off the next statue it takes may stand, and how near somebody must come for it to wake there. */
    public static final double NEXT_FAR = 260, WAKE_NEAR = 60;

    // Come down, it stands
    public static final int    GATHER_TICKS = 70;
    public static final double STRIDE = 0.3;
    public static final float  TURN = 7;
    public static final int    REAP_WINDUP = 20, REAP_TICKS = 8, REAP_REST = 16;
    public static final double REAP_REACH = 9.5;
    public static final float  REAP_DAMAGE = 20;
    public static final int    LINE_WINDUP = 22, LINE_TICKS = 16, LINE_REST = 14;
    public static final double LINE_LONG = 30, LINE_HALF = 1.9;
    public static final float  LINE_DAMAGE = 22;
    public static final int    FALTER_TICKS = 100, DEATH_TICKS = 90;
    public static final float  UNBOWED_DAMAGE = 16;

    private SeneschalBalance()
    {
    }
}
