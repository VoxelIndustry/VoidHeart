package net.voxelindustry.voidheart.common.invasion;

/**
 * How a breach shares the places its tear has for feeders between gorgers, which graze dry land, and lampreys, which hunt the sea. Lampreys take the
 * share of the places its land lies under water; gorgers take the rest, and none where no dry land lies in its raid range at all. Each kind whose ground
 * exists takes at least one place once there are two. Pure, so it is unit tested.
 */
public final class FeederSplit
{
    // A breach this wet or wetter has no dry land in reach worth sending a gorger to
    public static final float ALL_SEA = 0.995F;

    /**
     * @param gorgers  places for gorgers
     * @param lampreys places for lampreys
     */
    public record Split(int gorgers, int lampreys)
    {
    }

    private FeederSplit()
    {
    }

    /**
     * @param cap      every feeder its tear may have out at once
     * @param wetShare the share of its land under water, or less than 0 for a breach not yet fitted, taken as dry
     */
    public static Split of(int cap, float wetShare)
    {
        if (cap <= 0)
            return new Split(0, 0);
        if (wetShare <= 0)
            return new Split(cap, 0);
        if (wetShare >= ALL_SEA)
            return new Split(0, cap);
        int lampreys = Math.round(cap * wetShare);
        if (cap >= 2)
            lampreys = Math.clamp(lampreys, 1, cap - 1);
        return new Split(cap - lampreys, lampreys);
    }
}
