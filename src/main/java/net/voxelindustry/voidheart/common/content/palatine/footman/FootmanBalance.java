package net.voxelindustry.voidheart.common.content.palatine.footman;

/**
 * Every number of a Footman. All are guesses until play tunes them.
 */
public final class FootmanBalance
{
    // One alone is little: what it takes to fell one, and what its blow does. Blows of one volley land as one, all of them told
    public static final double HEALTH = 26, DAMAGE = 6, SPEED = 0.3;
    public static final int    EXPERIENCE = 6;
    public static final float  WIDTH = 0.6F, HEIGHT = 2, EYES = 1.72F;

    /** How far off one sees whoever comes and turns its mask on them, and how far off it may still look, from its post, at someone it lets be. */
    public static final double NOTICE = 28, GLANCE = 64;
    /** One in so many ticks one glances at somebody far off. */
    public static final int    GLANCE_ODDS = 260;
    /** How long out of its sight while it looks has it let them be. */
    public static final int    LOST_LOOK_TICKS = 12;
    /** How near one that has made up its mind draws the others' eyes. */
    public static final double CALL = 20;

    /** How far from its post one goes after a foe, and how long it hunts one it has lost sight of. */
    public static final double LEASH = 72;
    public static final int    LOST_TICKS = 200;
    public static final double CHASE = 1.15, RETURN = 0.8;

    /** How many stand round a foe within reach at once, how far off, how far the others wait, and how far off one alone keeps. */
    public static final int    RING = 6;
    public static final double RING_OFF = 2.3, WAIT_OFF = 5.5, ALONE_OFF = 9;
    /** How near its foe the others must be for one to press on, and how long one with nobody left to wait for holds back. */
    public static final double TOGETHER = 16;
    public static final int    ALONE_TICKS = 140;

    /** How far its glaive reaches, and how much further a foe backing away is still struck as it comes down. */
    public static final double REACH = 3.2, REACH_LEEWAY = 0.5, REACH_UP = 2.2;
    /** How long after the glaives go up they come down, how long all rest after, and how long a volley waits for more to come up. */
    public static final int    LAND_TICKS = 12, REST_TICKS = 24, PATIENCE = 16;
    /** How long one struck with its glaive up is out of the next volley. */
    public static final int    FLINCH_TICKS = 16;

    /** How long one lies once slain: its body gone to ink in the first of it, its mask left on the ground and crumbling over the last. */
    public static final int    DEATH_TICKS = 110, INK_TICKS = 16, CRUMBLE_TICKS = 24;

    private FootmanBalance()
    {
    }
}
