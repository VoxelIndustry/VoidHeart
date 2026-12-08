package net.voxelindustry.voidheart.common.content.tormenter;

/**
 * What a sated Malignant Tormenter yields and costs. Rates are void energy per tick.
 */
public final class TormenterBalance
{
    /** Ticks between two torments, each rolling the mob's loot once. The guide page voidheart.page.malignant_tormenter names it in seconds. */
    public static final int    TORMENT_INTERVAL = 200;
    /** Share of what the mob's death would give in Suffering that one torment gives, a whole death's since torments are rare. */
    public static final float  SUFFERING_SHARE  = 1F;
    /** Drawn while it gathers the next torment, which waits until it is paid in full. */
    public static final long   DRAW_PER_TICK    = 4;
    public static final long   TORMENT_COST     = DRAW_PER_TICK * TORMENT_INTERVAL;

    private TormenterBalance()
    {
    }

    public static int sufferingOf(int deathYield)
    {
        return Math.max(1, Math.round(deathYield * SUFFERING_SHARE));
    }
}
