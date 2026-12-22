package net.voxelindustry.voidheart.common.content.palatine.keeper;

/**
 * Every number of a Handmaiden. All are guesses until play tunes them.
 */
public final class HandmaidenBalance
{
    public static final float HEALTH = 300;
    public static final int   EXPERIENCE = 60;

    public static final int HANDS = 6;
    // Its mask, which its own box holds while it is out of the stone, and each of its hands
    public static final float MASK = 2.8F;
    public static final float HAND = 2.4F;
    /** How long each of an arm's two bones may grow, and how far from the stain a hand reaches. */
    public static final double BONE  = 7.5;
    public static final double REACH = 15;

    /** How far off it feels the stone taken, and how far from its post it follows. */
    public static final double FEEL_RANGE = 120;
    public static final double LEASH      = 136;
    /** How many blocks taken at once rouse it, how long one takes to fade from its mind, and how long after the last blow or block it goes on. */
    public static final int    ROUSED_AT   = 3;
    public static final int    FADE_TICKS  = 100;
    public static final int    ANGER_TICKS = 700;

    /** How fast it goes through the stone, how long at most, and how long the stain spreads before its hands come. */
    public static final double STONE_SPEED  = 2.5;
    public static final int    TRAVEL_MOST  = 50;
    public static final int    STAIN_TICKS  = 24;
    public static final int    SINK_TICKS   = 16;
    public static final int    PAUSE_TICKS  = 50;
    public static final int    BRIEF_TICKS  = 14;

    // Its reach for somebody: when its hands draw back, when they no longer follow, when they close, and how long they stay shut on nothing
    public static final int    DRAW_TICKS  = 12;
    public static final int    SET_TICKS   = 22;
    public static final int    LAND_TICKS  = 32;
    public static final int    MISS_TICKS  = 14;
    public static final double CLOSE_WIDE  = 2.2;
    public static final double CLOSE_HIGH  = 2.6;
    /** A blow this hard on a hand before it closes turns them all back. */
    public static final float  FLINCH = 8;

    /** How long it holds somebody at most, what each press deals and how often, what the last does, and how much its hands take before they open. */
    public static final int    HOLD_TICKS  = 110;
    public static final int    PRESS_TICKS = 20;
    public static final float  PRESS_DAMAGE = 7;
    public static final float  CRUSH_DAMAGE = 12;
    public static final float  GRIP = 32;
    public static final double DRAG = 0.6;
    /** How far from its grip somebody may be before it has lost them. */
    public static final double SLIP = 18;

    // Its mending: when it is out of the stone, how often it closes a hole, and how long it stays at the least and the most
    public static final int    BARE_FROM   = 8;
    public static final int    BARE_TICKS  = 16;
    public static final int    KNIT_FROM   = 34;
    public static final int    KNIT_EVERY  = 14;
    public static final int    MEND_LEAST  = 130;
    public static final int    MEND_MOST   = 240;
    /** How long a hole is left before it comes to mend it of its own accord, and how far from its post it looks for one. */
    public static final int    LEFT_TICKS  = 100;
    public static final double MEND_RANGE  = 64;
    /** How much it takes in one mending before it goes back into the stone, and what of a blow on a mending hand tells. */
    public static final float  RECOIL     = 100;
    public static final float  HAND_SHARE = 0.25F;
    /** How long salt round its stain keeps it from going back. */
    public static final int    PINNED_TICKS = 120;
    public static final int    SALT_REACH   = 3;

    // A mending hand turned on whoever is near
    public static final int    SLAP_EVERY  = 52;
    public static final int    SLAP_RAISE  = 18;
    public static final int    SLAP_TICKS  = 28;
    public static final double SLAP_RANGE  = 11;
    public static final double SLAP_WIDE   = 2.2;
    public static final float  SLAP_DAMAGE = 12;

    /** How long its hands go over the stone at its office, and how near somebody must be for it to be worth the seeing. */
    public static final int    TEND_TICKS = 170;
    public static final double TEND_RANGE = 56;
    /** One look in so many it does. */
    public static final int    TEND_CHANCE = 40;
    /** How near a shard's bearer a stain opens. */
    public static final double WATCH_RANGE = 20;

    private HandmaidenBalance()
    {
    }
}
