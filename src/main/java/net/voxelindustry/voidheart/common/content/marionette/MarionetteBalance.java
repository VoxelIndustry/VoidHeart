package net.voxelindustry.voidheart.common.content.marionette;

/**
 * Every number of the Grand Theatre's Marionettes, all guesses to tune in play.
 */
public final class MarionetteBalance
{
    // Strings ---------------------------------------------------------------------------------------------------------

    /** How far a string rises from its limb before it has faded into the dark. */
    public static final double STRING_LENGTH = 3.5;
    /** How far each string leans in toward the control bar over the middle of the body, as a share of the way. */
    public static final double STRING_CONVERGE = 0.35;
    /** How thick a string's hit target is, far wider than the thread so a blow aimed at it lands. */
    public static final double STRING_HIT_WIDTH = 0.3;
    /** Blocks the control bar leads the body for each block a tick it moves. */
    public static final double SWAY_LEAD = 4;
    public static final double MAX_SWAY = 0.9;
    /** How far a body hit hurts it: a puppet's wood shrugs off most blows, and cutting its strings is the way. */
    public static final float BODY_DAMAGE_SHARE = 0.25F;
    /** A sweep cuts one string it crosses; each level of Sweeping Edge gives every other string it crosses this chance to go too. */
    public static final double SWEEP_EXTRA_CHANCE_PER_LEVEL = 0.25;

    // Sagging and moving ----------------------------------------------------------------------------------------------

    public static final float SAG_ROLL = 0.32F;
    public static final float SAG_PITCH = 0.35F;
    public static final float MAX_SAG = 0.6F;
    /** How much of its speed it loses once every string but the last is gone. */
    public static final double CUT_SLOWDOWN = 0.45;
    public static final int STEP_TICKS = 12;
    public static final double LURCH_SHARE = 0.4;
    public static final double LURCH_SPEED = 1.9;
    public static final double REST_SPEED = 0.4;
    /** Hung from strings, it can climb a ledge or a stair this tall and drop as far as {@link #MAX_DROP} unhurt. */
    public static final double STEP_HEIGHT = 2.1;
    public static final int MAX_DROP = 5;

    // Soldier ---------------------------------------------------------------------------------------------------------

    public static final double SOLDIER_HEALTH = 40;
    public static final double SOLDIER_DAMAGE = 7;
    public static final double SOLDIER_SPEED = 0.2;
    public static final double SOLDIER_ARMOR = 4;
    public static final double SOLDIER_KNOCKBACK_RESISTANCE = 0.5;
    /** Soldiers within this of each other fall in as one line. */
    public static final double FORMATION_RANGE = 8;
    public static final double FORMATION_SPACING = 1.3;
    /** Every soldier swings on the same beat of the house's clock, so a line strikes together. */
    public static final int SWING_BEAT = 30;
    public static final double SOLDIER_REACH = 2.4;

    // Dancer ----------------------------------------------------------------------------------------------------------

    public static final double DANCER_HEALTH = 20;
    public static final double DANCER_DAMAGE = 5;
    public static final double DANCER_SPEED = 0.32;
    public static final int DANCER_SWING_MIN = 14;
    public static final int DANCER_SWING_SPREAD = 14;
    /** The sideways push of each wide swing on its strings. */
    public static final double DANCER_SWING_PUSH = 0.45;
    public static final double PIROUETTE_RANGE = 3.2;
    public static final int PIROUETTE_TICKS = 14;
    public static final int PIROUETTE_COOLDOWN = 40;
    public static final double PIROUETTE_SPEED = 0.42;
    /** How far past its prey a pirouette carries it. */
    public static final double PIROUETTE_OVERSHOOT = 1.5;
    public static final double PIROUETTE_RADIUS = 1.4;
    public static final float PIROUETTE_DEGREES_PER_TICK = 52;

    // Jester ----------------------------------------------------------------------------------------------------------

    public static final double JESTER_HEALTH = 24;
    public static final double JESTER_DAMAGE = 6;
    public static final double JESTER_SPEED = 0.25;
    public static final double JESTER_FLYING_SPEED = 0.3;
    /** How high it hangs over the floor, near where its strings fade, and how much lower for each string cut. */
    public static final double HANG_HEIGHT = 2.6;
    public static final double HANG_DROP_PER_CUT = 0.6;
    /** Head room it keeps under a ceiling. */
    public static final double HANG_CLEARANCE = 0.4;
    /** How far below a spot it looks for a floor before it will hang there: it can't swing over a wider gap. */
    public static final int FLOOR_SEARCH = 6;
    public static final double DROP_RANGE = 4;
    public static final double JESTER_REACH = 2.2;
    public static final int DROP_COOLDOWN = 50;
    /** How long it may spend down on the floor before it rises again, struck or not. */
    public static final int DROP_MAX_TICKS = 40;
    public static final double KEEP_MIN = 5;
    public static final double KEEP_MAX = 8;
    public static final int KNIFE_INTERVAL = 35;
    public static final float KNIFE_DAMAGE = 4;
    public static final float KNIFE_SPEED = 1.15F;
    public static final float KNIFE_INACCURACY = 2;
    public static final double KNIFE_GRAVITY = 0.03;

    // Death -----------------------------------------------------------------------------------------------------------

    /** How far around a falling Marionette the house is heard to applaud, quietly. */
    public static final double APPLAUSE_RANGE = 32;
    public static final float APPLAUSE_VOLUME = 0.22F;

    private MarionetteBalance()
    {
    }
}
