package net.voxelindustry.voidheart.common.content.mausoleum;

/**
 * Every number of the mausoleum's fight, in one place to tune. Set at the Underway's level or a little under it, below the sanctum, for players in
 * netherite: the rider is slow and turns slowly, so its sweeps are dodged by keeping to its flank, and its danger is in what comes while it is
 * stunned. All guesses until a playtest.
 */
public final class MausoleumBalance
{
    private MausoleumBalance()
    {
    }

    // The Dullahan
    /** Nine shares of 36: about 75 hits of an unenchanted netherite sword through its armour. */
    public static final double RIDER_HEALTH = 324;
    /** Share of its health it gains for each player past the first who fights it. */
    public static final double HEALTH_PER_MATE = 0.5;
    public static final double RIDER_ARMOR = 10;
    public static final double RIDER_TOUGHNESS = 4;
    public static final double RIDER_SPEED = 0.26;
    public static final double RIDER_STEP = 1.1;
    /** How near a player must come for it to wake, and how far it keeps fighting. */
    public static final double RIDER_WAKE_RANGE = 22;
    public static final double RIDER_RANGE = 44;
    /** Degrees it turns in a tick, and while winding up a sweep. */
    public static final float RIDER_TURN = 5;
    public static final float RIDER_TURN_WINDUP = 1.5F;

    // The sweep of its scythe
    public static final double SWEEP_START = 4.2;
    /** From the middle of its body, in blocks across the ground. */
    public static final double SWEEP_REACH = 5.2;
    public static final double SWEEP_REACH_UP = 3.4;
    /** The whole width of the arc in front of it, in degrees. */
    public static final float SWEEP_ARC = 170;
    public static final int SWEEP_WINDUP = 26;
    public static final int SWEEP_RECOVER = 18;
    public static final int SWEEP_COOLDOWN = 28;
    public static final float SWEEP_DAMAGE = 30;
    public static final double SWEEP_KNOCKBACK = 1.3;

    /** How long a flame leaving the crown holds it still, unless its wisp is put out sooner. */
    public static final int STUN_TICKS = 600;
    /** As many fighters as this are a party: it only staggers this long, then fights on, still out of reach while a wisp burns. */
    public static final int PARTY = 2;
    public static final int PARTY_STUN_TICKS = 60;

    // Its charge, against a party alone, through them at whoever keeps farthest from it
    public static final int CHARGE_WINDUP = 34;
    /** How long before it goes its line holds still, and how fast it comes round to it before, in degrees a tick. */
    public static final int CHARGE_LOCK = 10;
    public static final float CHARGE_TURN = 9;
    /** Blocks a tick, how far past its mark it rides, and how long a charge may last. */
    public static final double CHARGE_SPEED = 0.8;
    public static final double CHARGE_PAST = 4;
    public static final double CHARGE_LEAST = 9;
    public static final int CHARGE_MOST_TICKS = 40;
    /** How far to its sides it rides down whoever stands there. */
    public static final double CHARGE_SIDE = 0.7;
    public static final double CHARGE_RANGE = 28;
    public static final float CHARGE_DAMAGE = 30;
    public static final double CHARGE_KNOCKBACK = 1.6;
    public static final int CHARGE_COOLDOWN = 160;
    /** How soon after it wakes it may charge, and how long after a charge it holds its scythe. */
    public static final int CHARGE_FIRST = 80;
    public static final int CHARGE_SPENT = 24;

    // Maleficent wisps
    public static final double WISP_HEALTH = 14;
    /** Share of its health a wisp gains for each player past the first who fights the rider. */
    public static final double WISP_HEALTH_PER_MATE = 0.5;
    public static final float WISP_RAM_DAMAGE = 8;
    /** How long a ram leaves its victim burning. */
    public static final int WISP_FIRE_TICKS = 100;
    public static final int WISP_BIRTH_TICKS = 24;
    public static final double WISP_ORBIT_RADIUS = 4;
    public static final double WISP_ORBIT_HEIGHT = 1.4;
    /** Radians round its prey in a tick. */
    public static final double WISP_ORBIT_SPEED = 0.11;
    public static final int WISP_ORBIT_MIN = 46;
    public static final int WISP_ORBIT_SPREAD = 34;
    public static final int WISP_WINDUP = 12;
    public static final double WISP_CHARGE_SPEED = 0.85;
    public static final int WISP_CHARGE_TICKS = 20;
    public static final double WISP_RANGE = 48;
    /** How long a wisp may go without seeing its prey, past its range from its rider, or idle away from it, before it is drawn back to the crown. */
    public static final int WISP_STRAY_TICKS = 200;
    /** How near its rider a wisp with no prey may hang. */
    public static final double WISP_HOME_RANGE = 8;
}
