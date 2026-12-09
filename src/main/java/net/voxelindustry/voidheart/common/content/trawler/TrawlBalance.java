package net.voxelindustry.voidheart.common.content.trawler;

/**
 * The World Trawler's numbers, guesses to tune in play.
 */
public final class TrawlBalance
{
    /** How long the anchor bay takes to make an anchor, in ticks. */
    public static final int ANCHOR_TICKS = 60 * 20;

    /** What one anchor is made of. */
    public static final int ANCHOR_GOLD    = 2;
    public static final int ANCHOR_PEARLS  = 4;
    public static final int ANCHOR_BUNDLES = 1;

    /** Contravoid an anchor holds for each depth it can be set at. */
    public static final int CONTRAVOID_PER_DEPTH = 1_000;
    /** The deepest bubble an anchor can be charged for. */
    public static final int MAX_DEPTH            = 5;
    public static final int MAX_CONTRAVOID       = CONTRAVOID_PER_DEPTH * MAX_DEPTH;

    /** How often the crown checks that its cage and the armillary under it still stand, in ticks. */
    public static final int STRUCTURE_INTERVAL = 10;
    /** How long the preview of a cage still to build shows, in ticks. */
    public static final int PREVIEW_TICKS      = 30 * 20;

    /** How long a set anchor charges in a depth 1 bubble, and how much longer for each depth below, in ticks. */
    public static final int SET_CHARGE_TICKS      = 2 * 60 * 20;
    public static final int SET_CHARGE_PER_DEPTH  = 30 * 20;
    /** A set anchor only charges while a player stands this near it, and draws a mob more for each past the first. */
    public static final int SET_PLAYER_RANGE      = 24;
    /** The bare anchor's hits once its ribs are down. */
    public static final int ANCHOR_HITS           = 6;
    /** Ticks without a hit before broken ribs stand whole again, growing back from the floor meanwhile. */
    public static final int RIB_LULL_TICKS        = 12 * 20;
    /** No two hits on a set anchor count within this many ticks, so a swarm can't break it in a breath. */
    public static final int HIT_INTERVAL_TICKS    = 10;
    /** When the first wave comes and how often the next ones follow, in ticks of charge. */
    public static final int WAVE_FIRST_TICKS      = 10 * 20;
    public static final int WAVE_INTERVAL_TICKS   = 25 * 20;
    /** Mobs in the first wave, and how many waves pass before each grows by one. */
    public static final int WAVE_SIZE             = 3;
    public static final int WAVE_GROWTH_EVERY     = 2;
    /** How often wave mobs are turned back to the anchor, and how long a player's blow draws one off it, in ticks. */
    public static final int STEER_INTERVAL_TICKS  = 10;
    public static final int DISTRACTION_TICKS     = 5 * 20;
    /** How far by the walk from the anchor's room waves may take shape, in blocks, and how near the anchor they never do. */
    public static final int WAVE_WALK             = 64;
    public static final int WAVE_CLEARANCE        = 10;
    /** How far a wave's mobs look for their way, so the whole walk to the anchor is one path rather than steps that stall at a wall. */
    public static final int WAVE_FOLLOW_RANGE     = WAVE_WALK + 16;

    private TrawlBalance()
    {
    }

    /** How long an anchor set at this depth charges, in ticks. */
    public static int setChargeTicks(int depth)
    {
        return SET_CHARGE_TICKS + SET_CHARGE_PER_DEPTH * Math.max(0, depth - 1);
    }

    /** The deepest bubble this much Contravoid lets an anchor be set in, 0 when it can't be set anywhere yet. */
    public static int depthOf(int contravoid)
    {
        return Math.clamp(contravoid / CONTRAVOID_PER_DEPTH, 0, MAX_DEPTH);
    }
}
