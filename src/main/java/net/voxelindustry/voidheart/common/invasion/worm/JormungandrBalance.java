package net.voxelindustry.voidheart.common.invasion.worm;

/**
 * Every number of a breach's worm and its belly. All are guesses until play tunes them.
 */
public final class JormungandrBalance
{
    // Its body: a head and so many segments behind it, one every SPACING blocks, the whole about 30 long
    public static final int    SEGMENTS = 14;
    public static final double SPACING  = 2;
    public static final double LENGTH   = SPACING * (SEGMENTS + 1);
    // How thick the head is, the thickest of the body behind it and the tail's tip
    public static final float  HEAD_GIRTH = 3.2F;
    public static final float  BODY_GIRTH = 3F;
    public static final float  TAIL_GIRTH = 1.1F;

    public static final float  HEALTH          = 600;
    public static final double HEALTH_PER_MATE = 0.5;

    // Each breach keeps one out from the call on, the next coming this long after the last died
    public static final int    RESPAWN_TICKS = 20 * 60 * 20;
    // How far from its breach it roams, and how far round it it looks for someone to eat
    public static final int    ROAM_RANGE  = 96;
    public static final int    HUNT_RANGE  = 64;

    // Blocks a tick: cruising, closing on its prey, and turning, in degrees a tick
    public static final double CRUISE_SPEED = 0.16;
    public static final double CHASE_SPEED  = 0.32;
    public static final float  TURN_RATE    = 4.5F;
    // How far its head swings side to side slithering on land, in degrees, and how long a swing takes
    public static final float  SLITHER_SWING = 28;
    public static final int    SLITHER_TICKS = 40;
    // At sea: how deep its back runs under the surface, and how far up and down its head rises and dives as it swims, so its humps and fin break it
    public static final double SWIM_DEPTH   = 1.2;
    public static final double SWIM_HEAVE   = 1.1;
    public static final int    SWIM_TICKS   = 50;
    // How deep it lies waiting under its prey before rising
    public static final double SOUND_DEPTH  = 6;

    // The lunge: once this near its prey it gathers itself for so long, rings of bubbles rising round them at sea or rearing up on land, strikes for
    // so long, and after a miss lies sluggish for so long
    public static final double LUNGE_REACH   = 9;
    public static final int    WIND_UP_TICKS = 30;
    public static final int    STRIKE_TICKS  = 12;
    public static final int    SPENT_TICKS   = 60;
    // How fast its maw goes in a strike, and how wide the maw it swallows with is
    public static final double STRIKE_SPEED  = 0.9;
    public static final double MAW_RADIUS    = 1.9;
    // How far round its head a sea worm bursting up through the raft tears it open
    public static final double RAFT_TEAR_RADIUS = 2.6;
    // How high it rears on land before striking
    public static final double REAR_HEIGHT   = 4;

    // Its blood: the odds a blow sprays it, at most once in so long, how far the spray reaches and how wide it fans, in degrees
    public static final float  SPRAY_CHANCE   = 0.2F;
    public static final int    SPRAY_REST     = 20;
    public static final double SPRAY_REACH    = 6;
    public static final float  SPRAY_FAN      = 70;
    public static final int    SPRAY_WITHER_TICKS = 8 * 20;
    public static final int    SPRAY_WITHER_LEVEL = 1;

    // The heart in its belly
    public static final float  HEART_HEALTH          = 400;
    public static final double HEART_HEALTH_PER_MATE = 0.5;
    // A wave rises out of the bile at each such share of its health lost, the first of so many creatures, each wave one more; never more than so many
    // out at once
    public static final int    HEART_WAVES       = 8;
    public static final int    WAVE_FIRST        = 2;
    public static final int    WAVE_GROWTH       = 1;
    public static final int    DEFENDERS_MAX     = 10;
    // The bile hurts whatever is not of the void in it, every so often
    public static final int    BILE_TICKS  = 20;
    public static final float  BILE_DAMAGE = 2;

    // How long the portals at the cadaver's maw and the heart's place stay open
    public static final int    PORTAL_TICKS = 20 * 60 * 20;

    private JormungandrBalance()
    {
    }

    /** @return how thick its body is at a segment, 0 the first behind the head */
    public static float girth(int segment)
    {
        if (segment < 4)
            return BODY_GIRTH;
        float along = (segment - 4F) / (SEGMENTS - 1 - 4F);
        return BODY_GIRTH + (TAIL_GIRTH - BODY_GIRTH) * along * along;
    }
}
