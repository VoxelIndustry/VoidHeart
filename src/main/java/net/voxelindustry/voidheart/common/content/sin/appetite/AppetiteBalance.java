package net.voxelindustry.voidheart.common.content.sin.appetite;

/**
 * Every number of a Ravenous tool's appetite. All are guesses to tune from play.
 */
public final class AppetiteBalance
{
    /**
     * Hardness a tool must have eaten for each upgrade in turn, the struck blocks with the bitten ones: about 1k, 2.7k, 5.3k, 9.3k, 14.7k and 21k stone.
     */
    public static final float[] UPGRADE_HARDNESS = {1_500, 4_000, 8_000, 14_000, 22_000, 32_000};
    /**
     * Upgrades of a ring a tool needs before it may take one of the next.
     */
    public static final int     RING_GATE        = 2;

    /** Lean appetite: what is left of the bite's hunger. */
    public static final float LEAN_EXHAUSTION = 0.75F;
    /** Gold hunger: durability mended by each block of gold ore eaten, and of nether gold ore. */
    public static final int   GOLD_MEND        = 2;
    public static final int   NETHER_GOLD_MEND = 1;
    /** Tempered: levels of Unbreaking it counts as. */
    public static final int   TEMPERED_LEVELS  = 1;
    /** Chewing carries: how far its bites are heard by hostile mobs. */
    public static final double CHEWING_RADIUS  = 16;

    private AppetiteBalance()
    {
    }

    /** How far behind a square bite's walls and back face Ore scent smells ore. */
    public static final int SCENT_REACH = 3;
    /** The most ores one bite shows, the nearest. */
    public static final int SCENT_MOST = 96;
    /** How long the scented ores show, in ticks. */
    public static final int SCENT_TICKS = 160;

    /** The exhaustion a starved wielder pays a heart for, once the tool eats them. */
    public static final float DEVOURED_EXHAUSTION = 8;
    /** How far from the face first struck the second mouth keeps eating, in blocks. */
    public static final int MOUTH_REACH = 16;
    /** How close to straight into the hole the wielder must look for the second mouth to keep eating: the cosine of the angle. */
    public static final double MOUTH_LOOK = 0.7;
}
