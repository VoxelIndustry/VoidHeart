package net.voxelindustry.voidheart.common.content.trawler;

import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;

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

    /** From the anchor locking to the grapple starting down, then its fall to the anchor and its tines closing, in ticks. */
    public static final int GRAPPLE_DELAY_TICKS = 3 * 20;
    public static final int GRAPPLE_DROP_TICKS  = 3 * 20;
    public static final int GRAPPLE_CLOSE_TICKS = 10;
    /** The shaft a grapple bores down through a buried bubble's rock, as a reach each way from the anchor's column. */
    public static final int SHAFT_REACH         = 1;

    /** How long a haul lasts at least for a small bubble, and how much longer for each size up, in ticks. A long way out stretches it, see {@link #FRONT_PACE}. */
    public static final int HAUL_TICKS          = 2 * 60 * 20;
    public static final int HAUL_TICKS_PER_SIZE = 30 * 20;
    /** The haul's first ticks tear nothing, so those at the anchor see the grapple bite before the floor goes. */
    public static final int HAUL_GRACE_TICKS    = 5 * 20;
    /** The share of the haul after its grace at which the tear reaches the entry room's doors; rooms past the entry go in the rest. */
    public static final double HAUL_FRONT_SHARE = 0.92;
    /** The tear never marches faster than this toward the entry, in blocks a tick: slower than a walk, so one who leaves at once gets out. */
    public static final double FRONT_PACE       = 0.16;
    /** How ragged the tear's front is, in blocks of its march. */
    public static final double TEAR_RAGGED_BLOCKS = 3;
    /** A block at the front shows a seam this long before it goes, then winds up into a thread for this long, in ticks. */
    public static final int SEAM_TICKS          = 20;
    public static final int THREAD_TICKS        = 30;
    /** Blocks torn in one tick at most; the rest wait for the next. */
    public static final int TEAR_BUDGET         = 4096;

    /** How long a hauled bubble takes to come apart in the armillary's rings, in ticks. */
    public static final int HARVEST_TICKS       = 60 * 20;
    /** Knowledge a harvest gives by depth, as World Threads, and the insights it gives by depth. */
    private static final int[] HARVEST_KNOWLEDGE = { 2_000, 3_500, 5_000, 7_000, 10_000 };
    private static final int[] HARVEST_INSIGHTS  = { 4, 6, 9, 12, 16 };
    /** Knowledge one World Thread holds. */
    public static final int THREAD_KNOWLEDGE    = 500;

    private TrawlBalance()
    {
    }

    /** How long a haul of a bubble this large lasts at least, in ticks. */
    public static int haulTicks(DungeonSize size)
    {
        return HAUL_TICKS + HAUL_TICKS_PER_SIZE * size.ordinal();
    }

    /** How much more a harvest gives for a bubble this large: a quarter more for medium, half more for large. */
    public static double harvestScale(DungeonSize size)
    {
        return 1 + 0.25 * size.ordinal();
    }

    /** Fragments of the Shores mosaic a harvest gives: one for a small bubble, two for medium, four for large, as the Daedalus carving's chests deal by size. */
    private static final int[] HARVEST_FRAGMENTS = { 1, 2, 4 };

    public static int harvestFragments(DungeonSize size)
    {
        return HARVEST_FRAGMENTS[size.ordinal()];
    }

    /** The chance a harvest of a bubble whose theme has flora gives a scion of it. */
    public static final double FLORA_SCION_CHANCE = 0.35;

    /** The chance a harvest of a bubble this deep gives a Strand of Creation: rare at the top, likelier deeper. */
    private static final double[] STRAND_CHANCE = { 0.04, 0.08, 0.13, 0.2, 0.3 };

    public static double strandChance(int depth)
    {
        return STRAND_CHANCE[Math.clamp(depth, 1, MAX_DEPTH) - 1];
    }

    /** The chance a harvest of a bubble this deep gives a warp shard, once its trawler's owner has read the last folio: rare, likelier deeper. */
    private static final double[] WARP_SHARD_CHANCE = { 0.03, 0.06, 0.1, 0.15, 0.22 };

    public static double warpShardChance(int depth)
    {
        return WARP_SHARD_CHANCE[Math.clamp(depth, 1, MAX_DEPTH) - 1];
    }

    public static int harvestKnowledge(int depth)
    {
        return HARVEST_KNOWLEDGE[Math.clamp(depth, 1, MAX_DEPTH) - 1];
    }

    public static int harvestInsights(int depth)
    {
        return HARVEST_INSIGHTS[Math.clamp(depth, 1, MAX_DEPTH) - 1];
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
