package net.voxelindustry.voidheart.common.content.atelier.mess;

/**
 * The Kernacian Mess's numbers, in one place to tune. Damage is raw, meant for netherite with Protection IV, on which 28 raw is about 4 hearts
 * of health lost and 50 about 10. Times are in ticks.
 */
public final class AtelierBalance
{
    public static final float HEALTH = 900;
    public static final double ARMOR = 12;
    public static final double TOUGHNESS = 4;
    public static final double SPEED = 0.2;
    public static final int EXPERIENCE = 500;
    public static final double RIM_MARGIN = 1.5;

    public static final int WAKE_TICKS = 80;

    public static final int TWIN_CUT_WINDUP = 16;
    public static final int TWIN_CUT_SECOND_BLADE = 3;
    public static final int TWIN_CUT_RECOVER = 12;
    public static final float TWIN_CUT_DAMAGE = 28;
    public static final double TWIN_CUT_REACH = 4.5;
    public static final double TWIN_CUT_ARC = 150;
    public static final int TWIN_CUT_COOLDOWN = 30;

    public static final int HAMMER_WINDUP = 24;
    public static final int HAMMER_RECOVER = 16;
    public static final float HAMMER_DAMAGE = 50;
    public static final double HAMMER_MIN = 2;
    public static final double HAMMER_MAX = 4;
    public static final double HAMMER_SPOT = 3;
    public static final double HAMMER_HIT_RADIUS = 1.5;
    /** How long the red-hot hammer sets alight whoever it strikes, by its blow or by the landing of a leap. */
    public static final float HAMMER_BURN_SECONDS = 5;
    public static final int HAMMER_COOLDOWN = 60;
    public static final double SHOCKWAVE_RADIUS = 5;
    public static final double SHOCKWAVE_SPEED = 0.5;
    public static final double SHOCKWAVE_BAND = 0.6;
    public static final float SHOCKWAVE_DAMAGE = 12;

    public static final double ARBALEST_MIN = 8;
    public static final double ARBALEST_MAX = 30;
    public static final double ARBALEST_OFF_FLOOR_MIN = 3;
    public static final int ARBALEST_AIM = 20;
    public static final int ARBALEST_RECOVER = 8;
    public static final int ARBALEST_RELOAD = 40;
    public static final float ARBALEST_DAMAGE = 24;
    public static final float ARBALEST_SHIELD_SECONDS = 3;
    public static final double ARBALEST_BOLT_WIDTH = 0.3;

    public static final int LEAP_INTERVAL_MIN = 280;
    public static final int LEAP_INTERVAL_SPREAD = 80;
    /** A target out of reach or farther than {@link #LEAP_FAR} for this long draws a leap at once. */
    public static final int LEAP_OUT_OF_REACH = 60;
    public static final double LEAP_FAR = 12;
    public static final int LEAP_CROUCH = 20;
    public static final int LEAP_FLIGHT = 24;
    public static final double LEAP_APEX = 7;
    public static final float LEAP_DAMAGE = 40;
    public static final double LEAP_HIT_RADIUS = 2.5;
    public static final double LEAP_KNOCKBACK_RADIUS = 5;
    public static final double LEAP_KNOCKBACK = 1.4;
    public static final double LEAP_CRACK_RADIUS = 3;
    public static final double LEAP_SHATTER_RADIUS = 1;
    public static final int WEDGED_TICKS = 30;

    public static final int VENT_PERIOD = 100;
    public static final int VENT_HISS = 15;
    public static final int VENT_JET = 20;
    public static final int VENT_HEIGHT = 3;
    public static final float VENT_DAMAGE = 8;
    public static final int VENT_DAMAGE_EVERY = 10;

    /** At this share of its health its chest opens on its core, while it kneels and can't be harmed. */
    public static final float CORE_OPENS_AT = 0.5F;
    public static final int OPENING_TICKS = 40;
    /** When in the opening its chest starts to open, and how long it takes. */
    public static final int CHEST_OPENS_FROM = 6;
    public static final int CHEST_OPEN_TICKS = 30;
    public static final float CORE_DAMAGE_MULTIPLIER = 2;
    /** How far a melee blow's line from the attacker's eyes reaches to find the core, and how far round the core's middle counts. */
    public static final double CORE_REACH = 6;
    public static final double CORE_HALF = 0.45;
    /** Once the core is bare, every wind-up is this much of what it was. */
    public static final float PHASE_TWO_WINDUP = 0.8F;
    public static final double BEAM_MIN = 8;
    public static final int BEAM_COOLDOWN = 160;
    /** After each beam the core glows dim and the chest steams this long, and it can neither beam nor leap. */
    public static final int VENTING_TICKS = 40;

    /** With no one on the star chart this long, it walks back to where it stood, heals and the fight is laid out again. */
    public static final int RESET_TICKS = 1200;
    /** How long it walks back before it is simply there. */
    public static final int RETURN_TICKS = 200;
    /** Falling: when after its death it drops each weapon, sword, sword, arbalest, hammer, when it kneels, and when it collapses to a wreck. */
    public static final int[] DEATH_DROPS = { 10, 18, 26, 34 };
    public static final int DEATH_KNEELS = 34;
    public static final int DEATH_COLLAPSE = 104;

    private AtelierBalance()
    {
    }
}
