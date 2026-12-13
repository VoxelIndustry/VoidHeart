package net.voxelindustry.voidheart.common.invasion;

/**
 * The spore rain a calling breach sows its region with: how many infestations it may hold by its stage, the spores' clumps raising the cap spreaders
 * alone hold to; and the gusts the rain comes in, heavier a third of the time. Pure, so it is unit tested.
 */
public final class SporeRain
{
    // A gust's whole round in ticks, the share of it that blows heavy, how thin the rest is, and how many ticks it swells and dies over
    public static final int   GUST_TICKS  = 60 * 20;
    public static final float HEAVY_SHARE = 1 / 3F;
    public static final float THIN        = 0.35F;
    public static final int   SWELL_TICKS = 5 * 20;

    private SporeRain()
    {
    }

    /**
     * The most infestations a breach at a stage holds, counting those on their way.
     */
    public static int cap(HarvestStage stage)
    {
        var extra = InvasionBalance.SPORE_EXTRA_INFESTATIONS;
        return InvasionBalance.INFESTATIONS_MAX + switch (stage)
        {
            case RIBCAGE, GATHERING -> 0;
            case CALL -> extra[0];
            case DESCENT -> extra[1];
            case HARVEST -> extra[2];
        };
    }

    /**
     * How heavy the rain falls at a time, from {@link #THIN} to 1, each breach's gusts on a beat of its own.
     */
    public static float gust(long time, long seed)
    {
        long at = Math.floorMod(time + Math.floorMod(seed, GUST_TICKS), GUST_TICKS);
        float heavy = GUST_TICKS * HEAVY_SHARE;
        // Swelling into the gust and dying out of it, never stepping
        float into = Math.min(1, at / (float) SWELL_TICKS);
        float out = Math.min(1, Math.max(0, (heavy - at) / SWELL_TICKS));
        float strength = at < heavy ? Math.min(into, out) : 0;
        strength = strength * strength * (3 - 2 * strength);
        return THIN + (1 - THIN) * strength;
    }
}
