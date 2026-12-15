package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * The keep invasion's numbers. The stage times are drafts for a pace run to tune.
 */
public final class KeepBalance
{
    /**
     * The part of a breaking node's taint that players who have entered the Underway must hold between them for it to break as a keep.
     */
    public static final double UNDERWAY_SHARE = 0.25;
    /**
     * How often a node that qualifies breaks as a keep rather than flesh.
     */
    public static final double KEEP_CHANCE = 0.5;

    /**
     * Minutes of loaded time from the break at which each stage stands, in {@link KeepStage} order after the keep itself.
     */
    public static final double CURTAIN_MINUTES  = 40;
    public static final double ARMAMENT_MINUTES = 80;
    public static final double CITY_MINUTES     = 120;
    public static final double HANGAR_MINUTES   = 225;

    /**
     * How fast a keep's clock runs with its ground unloaded, against loaded.
     */
    public static final double UNLOADED_PACE = 0.125;
    /**
     * How much faster each standing outpost runs its keep's clock.
     */
    public static final double OUTPOST_QUICKENING = 0.1;

    private KeepBalance()
    {
    }
}
