package net.voxelindustry.voidheart.common.content.scorpion;

/**
 * Every number of the Kernacian Scorpion. All are guesses until play tunes them. Lengths are in blocks and speeds in blocks a tick.
 */
public final class ScorpionBalance
{
    public static final float WIDTH = 3.5F, HEIGHT = 3;
    public static final int   SEATS = 2;

    /** Movement speeds as the attribute counts them: about 4.5 and 10 blocks a second. */
    public static final float  WALK = 0.104F, RUN = 0.232F;
    public static final double STEP = 1.1;
    /** How fast it turns after its driver's look, in degrees a tick. */
    public static final float  TURN = 11;
    public static final double CLIMB = 0.25;
    /** How far under a stride it follows the ground down, so a flight is walked rather than fallen down. */
    public static final double FOLLOW_DOWN = 1.15;

    public static final double POUNCE_AHEAD = 1.9, POUNCE_UP = 0.55, POUNCE_LOOK_UP = 0.35, POUNCE_OFF_WALL = 0.35;
    public static final int    POUNCE_REST = 24;
    /** A leap this long is flight to whatever minds flyers. */
    public static final int    FLIGHT_AFTER = 20;

    public static final int  CAPACITY       = 1_000_000;
    public static final int  RUN_COST       = 60;
    public static final int  CLIMB_COST     = 240;
    public static final int  POUNCE_COST    = 8_000;
    /** What each point of a blow costs, and each block fallen past those its legs take up. */
    public static final int  BLOW_COST      = 2_000;
    public static final int  FALL_COST      = 3_000;
    public static final double FREE_FALL    = 8;
    /** How long one foe's blows count as one, only what a harder one has over the last being paid. */
    public static final int  BLOW_GRACE     = 10;

    /** How high its hips are over its feet, and how much lower it kneels. */
    public static final double HIP_UP = 1.25, KNEEL = 0.55;
    /** Each row of legs from the front, along the body: its hips, then where its feet stand; and how far aside each is. */
    public static final double[] HIP_ALONG  = { 1.4, 0.5, -0.4, -1.3 };
    public static final double[] FOOT_ALONG = { 2.1, 0.75, -0.65, -2 };
    public static final double HIP_ASIDE = 0.8, FOOT_ASIDE = 2.25;
    public static final double UPPER = 1.4, LOWER = 1.9;

    /** Where its two riders sit, along the body and up from its feet. */
    public static final double DRIVER_ALONG = 0.875, DRIVER_UP = 2.2;
    public static final double GUNNER_ALONG = -1.69, GUNNER_UP = 3.2;
    /** How far the seats swing out from its back while it is on a wall. */
    public static final double SEATS_OUT = 0.7;

    /** How long it takes to plant itself for a lone driver to take the tail, and to stand up again, and how low it stands planted. */
    public static final int    PLANT_TICKS = 10;
    public static final double PLANT_LOWERS = 0.5;

    /** The sting: when it is let go and lands after being drawn back, and when the tail is home again. Its reach is from the tail's root. */
    public static final float  STING_DAMAGE = 50;
    public static final int    STING_COST = 20_000, STING_EVERY = 50, STING_COCKS = 8, STING_LANDS = 3, STING_ENDS = 17;
    public static final double STING_REACH = 10;

    /** The void fire lance, charged and poured as long as {@code VoidFireBeam} is; it burns no quicker than a creature's grace against blows. */
    public static final float  LANCE_DAMAGE = 24;
    public static final int    LANCE_COST = 60_000, LANCE_EVERY = 10, LANCE_REST = 160, LANCE_BURNS = 4;
    public static final double LANCE_RANGE = 32, LANCE_WIDTH = 0.35, LANCE_TURN = Math.toRadians(4);

    /** The pincers: where each strikes from the middle of its feet, and how far round there. */
    public static final float  PINCER_DAMAGE = 16;
    public static final int    PINCER_COST = 4_000, PINCER_EVERY = 11, PINCER_LANDS = 3;
    public static final double PINCER_AHEAD = 4.8, PINCER_ASIDE = 0.8, PINCER_UP = 1.2, PINCER_SPAN = 2.4;
    /** How soon after they are raised a blow is turned, what that costs at most and how long before they can be raised again. */
    public static final int    PARRY_TICKS = 8, PARRY_COST = 20_000, PARRY_REST = 12;

    /** Raised and then struck with, the pincers take hold of a keeper's limb: what that costs, the rest after, how far off they lose it, how fast it hauls itself up to it. */
    public static final int    GRIP_COST = 20_000, GRIP_REST = 100;
    public static final double GRIP_SLIP = 4, GRIP_HAUL = 0.25;
    /** How long what the sting is driven into is kept out of the stone. */
    public static final int    PINNED_TICKS = 120;

    /** How long folding it up takes, and standing it up again. */
    public static final int    FOLD_TICKS = 60, UNFOLD_TICKS = 80;
    /** What a dock puts into it a tick at most, as a Void Armor's base does its frame: from empty in about three and a half minutes. */
    public static final int    DOCK_INTAKE = 240;
    /** What it takes a tick from a cell set in it by hand: ten seconds a full one. */
    public static final int    CELL_INTAKE = 2_000;
    /** How soon after a dock is asked it must be asked again to call its scorpion home. */
    public static final int    CALL_AGAIN = 100;

    private ScorpionBalance()
    {
    }
}
