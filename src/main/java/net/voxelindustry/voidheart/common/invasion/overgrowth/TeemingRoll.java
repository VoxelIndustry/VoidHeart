package net.voxelindustry.voidheart.common.invasion.overgrowth;

/** Whether a garden of three lineages showing Teeming buds. Pure, so it is unit tested. */
public final class TeemingRoll
{
    /** The fewest ripe cells showing it a garden buds with, how many the odds rise up to, and what they rise to a minute. */
    static final int    FROM = 60, FULL = 300;
    static final double AT_FULL = 1 / 30D;
    /** How near another bud none comes, in blocks. */
    public static final int APART = 256;

    private TeemingRoll()
    {
    }

    /** The chance it buds within a minute. Squared, so a garden barely ready is all but safe and a great one is not. */
    public static double chance(int ripe)
    {
        double past = Math.clamp((ripe - FROM) / (double) (FULL - FROM), 0, 1);
        return AT_FULL * past * past;
    }
}
