package net.voxelindustry.voidheart.common.content.sin.appetite;

/**
 * Every number of a Ravenous tool's appetite. All are guesses to tune from play.
 */
public final class AppetiteBalance
{
    /**
     * Hardness a tool must have eaten for each upgrade in turn, a swing at a time by the block that paced it, as counted at {@link #FULL_SPEED}. Mining
     * stone with an iron pickaxe, 13 ticks a swing, that is about 17, 43 and 87 minutes, then 2.5, 4 and 6 hours of mining, however wide the bite; other tools and
     * blocks come to about as long.
     */
    public static final float[] UPGRADE_HARDNESS = {2_400, 6_000, 12_000, 21_000, 33_000, 49_500};
    /**
     * The mining speed up to which a block's hardness feeds the appetite in full, an iron pickaxe's. A faster tool's bites count for the share of the time
     * they take against this speed's, so every tool comes to its upgrades after about as long spent mining, however fast it eats.
     */
    public static final float   FULL_SPEED       = 6;
    /** The ticks the game waits after a block that took mining before the next starts. */
    private static final int    DESTROY_DELAY    = 5;

    /** How much of a block's hardness feeds the appetite of a tool mining it at this speed, Efficiency included. */
    public static float speedShare(float speed, float hardness)
    {
        return speed <= FULL_SPEED ? 1 : swingTicks(speed, hardness) / swingTicks(FULL_SPEED, hardness);
    }

    /** How long a block of this hardness takes at this speed with the right tool, the wait before the next included; one tick when it breaks at once. */
    static float swingTicks(float speed, float hardness)
    {
        float ticks = (float) Math.ceil(hardness * 30 / speed);
        return ticks <= 1 ? 1 : ticks + DESTROY_DELAY;
    }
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

    /**
     * Hungry sap: the exhaustion one bottle pays, some 900 blocks of stone, as much as five steaks feed. A small bite makes it last some hundred swings, the
     * widest a dozen. And the share of it left under which its tooltip says so.
     */
    public static final float SAP_EXHAUSTION = 400;
    public static final float SAP_THIN       = 0.25F;

    /** The exhaustion a starved wielder pays a heart for, once the tool eats them. */
    public static final float DEVOURED_EXHAUSTION = 8;
    /** How far from the face first struck the second mouth keeps eating, in blocks. */
    public static final int MOUTH_REACH = 16;
    /** How close to straight into the hole the wielder must look for the second mouth to keep eating: the cosine of the angle. */
    public static final double MOUTH_LOOK = 0.7;
}
