package net.voxelindustry.voidheart.common.invasion.keep;

/**
 * Whether a breaking node breaks as a keep: only where players who have entered the Underway hold enough of its taint, and then half the time. Pure, so
 * it is unit tested.
 */
public final class KeepTrigger
{
    private KeepTrigger()
    {
    }

    /**
     * @param underwayShare the part of the node's taint held by players who have entered the Underway, from 0 to 1
     */
    public static boolean qualifies(double underwayShare)
    {
        return underwayShare >= KeepBalance.UNDERWAY_SHARE;
    }

    /**
     * @param roll a uniform draw from 0 to 1
     */
    public static boolean breaksAsKeep(double underwayShare, double roll)
    {
        return qualifies(underwayShare) && roll < KeepBalance.KEEP_CHANCE;
    }
}
