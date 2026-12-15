package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

/**
 * The numbers of a keep's Wyverns, to tune by a pace run.
 */
public final class WyvernBalance
{
    public static final double HEALTH = 120;
    public static final double ARMOR  = 8;

    /** How many fly once the hangar stands, how many more for each two outposts standing, and the most. */
    public static final int FIRST = 2;
    public static final int MOST  = 4;
    /** How long its bay takes to build a Wyvern, first or again after it was downed. */
    public static final int BUILD_TICKS = 20 * 60 * 10;

    /** How far from its keep it ranges, in blocks. */
    public static final int REACH = 192;
    /** How high over its keep's base it patrols, and how far round it, nearest and furthest. */
    public static final double PATROL_HEIGHT = 34;
    public static final double PATROL_NEAR   = 36;
    public static final double PATROL_FAR    = 110;
    public static final double PATROL_SPEED  = 0.55;
    /** How far below and across it sees a foe from its patrol, and how often it looks. */
    public static final double SIGHT       = 72;
    public static final int    LOOK_EVERY  = 10;
    /** How long it rests on its patrol after a pass before it looks again. */
    public static final int    PASS_REST   = 60;

    /** The breath: a strafing run this high over its foe, from this far back to this far past, its fire striking the ground this far ahead of it. */
    public static final double BREATH_HEIGHT = 9;
    public static final double BREATH_LEAD   = 24;
    public static final double BREATH_PAST   = 14;
    public static final double BREATH_AHEAD  = 7;
    public static final double RUN_SPEED     = 0.6;
    /** How far its breath reaches from its maw. */
    public static final double BREATH_RANGE  = 20;

    /** The snatch: how close its talons must come, the blow as it seizes, how high over where it seized it carries its catch and how fast. */
    public static final double GRAB_REACH    = 2.2;
    public static final float  GRAB_DAMAGE   = 4;
    public static final double DROP_HEIGHT   = 22;
    /** How far toward its keep it carries its catch on the way up. */
    public static final double CARRY_TOWARD  = 12;
    public static final double DIVE_SPEED    = 0.85;
    public static final double CARRY_SPEED   = 0.4;
    /** The biggest it seizes, as wide and as tall. */
    public static final float  SEIZES_WIDTH  = 1.0F;
    public static final float  SEIZES_HEIGHT = 2.2F;
    /** How much open sky its foe needs over it for a snatch. */
    public static final int    OPEN_SKY      = 6;

    /** The rider's lance: a low pass this high over its foe, from this far back, striking within this reach. */
    public static final double LANCE_HEIGHT  = 2.6;
    public static final double LANCE_LEAD    = 20;
    public static final double LANCE_PAST    = 12;
    public static final double LANCE_REACH   = 2.6;
    public static final float  LANCE_DAMAGE  = 12;
    public static final double LANCE_THROW   = 1.6;

    /** A run gives up after this long. */
    public static final int RUN_TICKS     = 20 * 8;
    public static final int LINE_UP_TICKS = 20 * 10;

    /** Downed: how fast it turns and falls in its spiral, how long its wreck lies, and how high over the ground its Knight jumps clear. */
    public static final double CRASH_TURN     = Math.toRadians(9);
    public static final double CRASH_FALL     = 0.08;
    public static final double CRASH_FALL_MOST = 0.9;
    public static final int    CRASH_MOST     = 20 * 15;
    public static final int    WRECK_TICKS    = 20 * 40;
    public static final double JUMP_CLEAR     = 3;

    private WyvernBalance()
    {
    }
}
