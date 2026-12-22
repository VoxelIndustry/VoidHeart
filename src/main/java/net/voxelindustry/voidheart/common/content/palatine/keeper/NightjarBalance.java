package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Every number of a Nightjar. All are guesses until play tunes them.
 */
public final class NightjarBalance
{
    public static final float HEALTH = 260;
    public static final int   EXPERIENCE = 50;

    // Its body, whose middle its place is half of BODY under, and how far under the vault its place is as it hangs from it
    public static final float  BODY  = 3;
    public static final int    HANG  = 7;
    public static final double HEAD_AHEAD = 3.4;
    public static final double WING_ASIDE = 6.5;

    /** How far off it feels the air move under a flyer, across and up or down. */
    public static final double FEEL_RANGE  = 160;
    public static final double FEEL_HEIGHT = 128;
    /** How long someone flies before the first of a roost goes after them, and how much longer for each one more. */
    public static final int    NOTICE_TICKS = 20;
    public static final int    JOIN_TICKS   = 220;
    public static final int    ROOST = 3;
    /** How far from its roost it follows. */
    public static final double LEASH = 224;

    public static final int    STIR_TICKS = 26;
    public static final int    FOLD_TICKS = 34;
    public static final double CRUISE_SPEED = 1.5;
    /** How much faster it goes for each block it is behind, to come up with whoever flies away, and how fast at most. */
    public static final double CATCH_UP = 0.02;
    public static final double HASTE_SPEED = 2.8;
    public static final double WHEEL_SPEED = 0.9;
    public static final double HOME_SPEED  = 1.1;
    /** How much its motion may change in a tick. */
    public static final double TURN = 0.17;

    /** How far before a flyer it lines up, how long it hangs there with its mouth open, and how far past them it goes. */
    public static final double LEAD = 34;
    public static final int    POISE_TICKS = 24;
    public static final double PAST = 30;
    public static final double PASS_SPEED = 2.4;
    /** How far to its sides and over or under it a pass reaches. */
    public static final double PASS_ASIDE = 8;
    public static final double PASS_OVER  = 1.8;
    public static final float  PASS_DAMAGE = 9;
    /** How much of where a flyer is heading it allows for. */
    public static final double FORESIGHT = 0.8;
    public static final int    WHEEL_TICKS = 50;
    /** A blow this hard as it hangs poised throws it off its pass. */
    public static final float  FLINCH = 6;

    /** What of a blow it takes with its wings wrapped round it, and on its open mouth. */
    public static final float FOLDED_SHARE = 0.25F;
    public static final float MOUTH_SHARE  = 1.75F;
    public static final float WING_SHARE   = 0.75F;

    public static final int   SINK_TICKS = 24;
    public static final int   AWAY_TICKS = 160;
    public static final int   RISE_TICKS = 36;

    private NightjarBalance()
    {
    }
}
