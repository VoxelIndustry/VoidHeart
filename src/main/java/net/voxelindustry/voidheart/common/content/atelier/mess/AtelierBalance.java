package net.voxelindustry.voidheart.common.content.atelier.mess;

/** The Kernacian Mess's numbers, in ticks. Raw damage is set against netherite with Protection IV: 28 takes about 4 hearts, 50 about 10. */
public final class AtelierBalance
{
    public static final float HEALTH = 2400;
    /** Share of its health it gains for each player past the first who fights it. */
    public static final double HEALTH_PER_MATE = 0.5;
    public static final double ARMOR = 12;
    public static final double TOUGHNESS = 4;
    public static final double SPEED = 0.24;
    public static final int EXPERIENCE = 500;
    public static final double RIM_MARGIN = 1.5;

    /** How long someone may tread the star chart before the Mess wakes and the hall shuts, and how many times quicker that runs back once they leave. */
    public static final int ALARM_TICKS = 120, ALARM_EBB = 2;
    /** The ticks between the alarm's bells, and between them once so many ticks are left. */
    public static final int ALARM_BELL = 20, ALARM_BELL_HURRIED = 10, ALARM_HURRIES = 40;
    public static final int WAKE_TICKS = 80;

    /**
     * Its blows chain while its target keeps in reach: at most so many, more once its core is bare. A linked blow's windup is far shorter than the
     * first's, which is the warning the whole chain gives, and it strides after its target through it. After a chain it stands spent for a moment, with
     * neither blade nor hammer ready, which is when to strike back.
     */
    public static final int CHAIN_MOST = 3, CHAIN_MOST_BARE = 5;
    public static final int CHAIN_REST = 24;
    /** How far off its target may be for the next cut to go after it, how fast it strides at them, and how near is near enough. */
    public static final double CHAIN_REACH = 8, CHAIN_STRIDE = 0.3, CHAIN_NEAR = 2.2;
    /** How long before a linked cut lands it stops turning, so whoever steps round it then is missed. */
    public static final int CHAIN_LOCK = 3;

    public static final int TWIN_CUT_WINDUP = 13;
    public static final int TWIN_CUT_LINKED = 9;
    /** How long after a cut's second blade the next blow of its chain begins. */
    public static final int TWIN_CUT_GAP = 5;
    public static final int TWIN_CUT_SECOND_BLADE = 3;
    public static final int TWIN_CUT_RECOVER = 12;
    public static final float TWIN_CUT_DAMAGE = 28;
    public static final double TWIN_CUT_REACH = 4.5;
    public static final double TWIN_CUT_ARC = 150;

    /** Against a party: with someone else at its back it turns its swords all the way round at the waist instead, each blade passing everyone in reach once a half turn. */
    public static final int SPIN_WINDUP = 20;
    public static final int SPIN_LINKED = 16;
    public static final int SPIN_TICKS = 10;
    public static final int SPIN_RECOVER = 18;

    public static final int HAMMER_WINDUP = 20;
    public static final int HAMMER_LINKED = 16;
    public static final int HAMMER_RECOVER = 16;
    public static final float HAMMER_DAMAGE = 50;
    public static final double HAMMER_MIN = 2;
    public static final double HAMMER_MAX = 4;
    public static final double HAMMER_SPOT = 3;
    public static final double HAMMER_HIT_RADIUS = 1.5;
    public static final float HAMMER_BURN_SECONDS = 2;
    public static final double SHOCKWAVE_RADIUS = 8;
    public static final double SHOCKWAVE_SPEED = 0.5;
    public static final double SHOCKWAVE_BAND = 0.6;
    public static final float SHOCKWAVE_DAMAGE = 30;

    public static final double ARBALEST_MIN = 8;
    public static final double ARBALEST_MAX = 30;
    public static final double ARBALEST_OFF_FLOOR_MIN = 3;
    public static final int ARBALEST_AIM = 16;
    public static final int ARBALEST_RECOVER = 8;
    public static final int ARBALEST_RELOAD = 30;
    public static final float ARBALEST_DAMAGE = 24;
    public static final float ARBALEST_SHIELD_SECONDS = 3;
    public static final double ARBALEST_BOLT_WIDTH = 0.3;
    /** How many must fight it before its arbalest takes a second of them while its other arms cut or hammer the first. */
    public static final int ASIDE_PARTY = 2;
    /** How long before it looses aside its line holds still, so whoever it is aimed at can step out of it. */
    public static final int ASIDE_LOCK = 6;
    /** How far its arbalest arm turns out to its own side and across its front, in degrees from where it faces. */
    public static final double ASIDE_OUT = 150, ASIDE_ACROSS = 50;

    /**
     * An anvil dropped on it, which it catches and throws: what it does to whoever it strikes, how far from where it lands, how fast it crosses the
     * hall in blocks a tick, and the least time it is in the air.
     */
    public static final float ANVIL_DAMAGE = 36;
    public static final double ANVIL_HIT_RADIUS = 1.2, ANVIL_PACE = 1.4;
    public static final int ANVIL_FLIGHT_LEAST = 7;

    public static final int LEAP_INTERVAL_MIN = 220;
    public static final int LEAP_INTERVAL_SPREAD = 60;
    /** A target out of reach or farther than {@link #LEAP_FAR} for this long draws a leap at once. */
    public static final int LEAP_OUT_OF_REACH = 60;
    public static final double LEAP_FAR = 12;
    public static final int LEAP_CROUCH = 18;
    public static final int LEAP_FLIGHT = 24;
    public static final double LEAP_APEX = 7;
    public static final float LEAP_DAMAGE = 40;
    public static final double LEAP_HIT_RADIUS = 2.5;
    public static final double LEAP_KNOCKBACK_RADIUS = 5;
    public static final double LEAP_KNOCKBACK = 1.4;
    public static final double LEAP_CRACK_RADIUS = 3;
    public static final double LEAP_SHATTER_RADIUS = 1;
    public static final int WEDGED_TICKS = 30;

    /** What is built on the star chart falls to it: how far ahead it looks for what bars its way, and how high its blades fell what they cut, at least and at most. */
    public static final double BARRED_AHEAD = 1.5;
    public static final int FELL_LEAST = 5, FELL_MOST = 16;
    /** Ticks it walks without getting anywhere before it takes what stands near for what bars it, and before it leaps out of what it can't break. */
    public static final int HELD_TICKS = 20, SHUT_IN_TICKS = 60;
    /** How many built blocks an arbalest's bolt shatters before one stops it. */
    public static final int BOLT_SHATTERS = 2;

    public static final int VENT_PERIOD = 100;
    public static final int VENT_HISS = 15;
    public static final int VENT_JET = 20;
    public static final int VENT_HEIGHT = 3;
    public static final float VENT_DAMAGE = 8;
    public static final int VENT_DAMAGE_EVERY = 10;

    public static final float CORE_OPENS_AT = 0.5F;
    public static final int OPENING_TICKS = 40;
    public static final int CHEST_OPENS_FROM = 6;
    public static final int CHEST_OPEN_TICKS = 30;
    /** The chest's opening by tick of the kneel: each door, the left first, the ribs top first, then each leaf of the iris. */
    public static final int LEFT_DOOR = 10, RIGHT_DOOR = 12, DOOR_SWING = 9, FIRST_RIB = 15, RIB_STAGGER = 4, RIB_FOLD = 8;
    public static final int FIRST_LEAF = 24, LEAF_STAGGER = 3, LEAF_DRAW = 6, CORE_FULL = CHEST_OPENS_FROM + CHEST_OPEN_TICKS;
    public static final int CLAMPS_RELEASE = 15, WAKE_PULSE = 70;
    /** How long a landing's cracks take to run out, in ticks for each block from where it struck. */
    public static final double CRACK_SPREAD = 1.6;
    public static final float CORE_DAMAGE_MULTIPLIER = 2;
    /** How long the ribs and the iris take to open on the core or shut over it, once the chest's doors stand open for good. */
    public static final int IRIS_TICKS = 6;
    /** How far a melee blow's line from the attacker's eyes reaches to find the core, and how far round the core's middle counts. */
    public static final double CORE_REACH = 6;
    public static final double CORE_HALF = 0.45;
    public static final float PHASE_TWO_WINDUP = 0.8F;
    public static final double BEAM_MIN = 8;
    public static final int BEAM_COOLDOWN = 120;
    /** After each beam the core glows dim and the chest steams this long, and it can neither beam nor leap. */
    public static final int VENTING_TICKS = 40;

    /**
     * The hall's guns: how long after it wakes the first volley comes out of the drum's wall, and how long between two, shorter once its core is bare.
     * A volley is one gun more than there are players to shoot at, up to the most, each starting a moment after the one before.
     */
    public static final int GUNS_FIRST = 200, GUNS_RETRY = 20, GUNS_EVERY = 300, GUNS_EVERY_BARE = 200, GUNS_MOST = 6, GUN_STAGGER = 14;
    /** A gun's own time: coming out, showing the line it will rake, the end of that with the line held still, and drawing back in. */
    public static final int GUN_DEPLOY = 12, GUN_WARNING = 30, GUN_LOCK = 18, GUN_FOLD = 12;
    /** How long a line it rakes, how fast its rounds walk down it in blocks a tick, and how often one lands. */
    public static final double GUN_LINE = 16, GUN_PACE = 0.6;
    public static final int GUN_ROUND_EVERY = 2;
    /** How near a round's spot a body must stand to be struck, and how far off square to its aim a line may lie, in degrees. */
    public static final double GUN_HIT_RADIUS = 0.8, GUN_TURN = 35;
    public static final float GUN_DAMAGE = 10;
    /** How high over the star chart the guns' ports are, over the tube gates and under the balcony, and how many there are round the drum. */
    public static final int GUN_HEIGHT = 8, GUN_PORTS = 8;

    /** With no one on the star chart this long, it walks back to where it stood, heals and the fight is laid out again. */
    public static final int RESET_TICKS = 1200;
    public static final int RETURN_TICKS = 200;
    /** Falling: when after its death it drops each weapon, sword, sword, arbalest, hammer, when it kneels, and when it collapses to a wreck. */
    public static final int[] DEATH_DROPS = { 10, 18, 26, 34 };
    public static final int DEATH_KNEELS = 34;
    public static final int DEATH_COLLAPSE = 104;

    private AtelierBalance()
    {
    }
}
