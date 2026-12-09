package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The numbers behind a district's mobs. A district must stay a step up from the hardest bubbles, which `DaedalusOutranksDepthFiveTest` checks.
 */
public final class DaedalusBalance
{
    /** Mobs a district holds as it generates, before any newcomer's reinforcements. Garrisons hold most of them. */
    public static final int MOBS = 200;
    /** The share of them out in the corridors rather than holding a room. */
    public static final double CORRIDOR_SHARE = 0.15;
    /** The share kept for flyers in the open, over pits, vaults and atriums, in a theme whose roster has flyers. */
    public static final double OPEN_AIR_SHARE = 0.1;

    /** How many mobs hold one garrison room, at least and at most before a pair or a brood rounds it up. */
    public static final int GARRISON_MIN = 4;
    public static final int GARRISON_MAX = 6;

    /** The share of a district's mobs that are elites. The hardest bubbles have 0.18. */
    public static final double ELITE_SHARE = 0.25;

    private DaedalusBalance()
    {
    }

    /**
     * How many garrison rooms a district holds: what is left of its mobs once the corridors and the open air have theirs, in garrisons of middling size.
     */
    public static int garrisons(boolean openAir)
    {
        double rooms = MOBS * (1 - CORRIDOR_SHARE - (openAir ? OPEN_AIR_SHARE : 0));
        return (int) Math.round(rooms / ((GARRISON_MIN + GARRISON_MAX) / 2.0 + 0.3));
    }
}
