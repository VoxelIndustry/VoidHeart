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

    private TrawlBalance()
    {
    }

    /** The deepest bubble this much Contravoid lets an anchor be set in, 0 when it can't be set anywhere yet. */
    public static int depthOf(int contravoid)
    {
        return Math.clamp(contravoid / CONTRAVOID_PER_DEPTH, 0, MAX_DEPTH);
    }
}
