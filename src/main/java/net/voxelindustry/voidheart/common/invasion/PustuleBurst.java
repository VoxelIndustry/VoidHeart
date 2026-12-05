package net.voxelindustry.voidheart.common.invasion;

/**
 * How hard a ripe pus cluster's burst hits what stands round it: hardest at its heart, easing to its edge and nothing past it. Pure, so it is unit tested.
 */
public final class PustuleBurst
{
    private PustuleBurst()
    {
    }

    /**
     * The damage at this distance from the cluster's middle, 0 past the burst's reach.
     */
    public static float damageAt(double distance)
    {
        if (distance > InvasionBalance.PUSTULE_BURST_RADIUS)
            return 0;
        double share = Math.max(0, distance) / InvasionBalance.PUSTULE_BURST_RADIUS;
        return (float) (InvasionBalance.PUSTULE_DAMAGE_NEAR + (InvasionBalance.PUSTULE_DAMAGE_FAR - InvasionBalance.PUSTULE_DAMAGE_NEAR) * share);
    }

    /**
     * Whether something this far from a ripe cluster's middle makes it swell to burst.
     */
    public static boolean senses(double distanceSquared)
    {
        return distanceSquared <= InvasionBalance.PUSTULE_TRIGGER * InvasionBalance.PUSTULE_TRIGGER;
    }
}
