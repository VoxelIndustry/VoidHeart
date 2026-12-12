package net.voxelindustry.voidheart.common.invasion;

import java.util.List;

/**
 * Where a spreader looks to plant a nexus: land past its breach's reach, untainted, which is outside every breach's reach and far enough from every
 * other nexus that their infestations never overlap. Pure, so it is unit tested.
 */
public final class SpreaderSeek
{
    private SpreaderSeek()
    {
    }

    /**
     * A spot to make for, out from its breach's middle in a direction, a share of the way through the band it seeks in past the breach's reach. The
     * band's outer edge moves out with each nexus the breach has planted, so there is always room for the next.
     */
    public static double[] spot(double fromX, double fromZ, double reach, int planted, double angle, double share)
    {
        double distance = reach + InvasionBalance.SPREADER_SEEK_MIN + (outer(planted) - InvasionBalance.SPREADER_SEEK_MIN) * share;
        return new double[] { fromX + Math.cos(angle) * distance, fromZ + Math.sin(angle) * distance };
    }

    /**
     * How far past its breach's reach the band a spreader seeks in ends, once the breach has planted so many nexuses.
     */
    public static double outer(int planted)
    {
        return InvasionBalance.SPREADER_SEEK_MAX + InvasionBalance.SPREADER_SEEK_WIDEN * (double) Math.max(0, planted);
    }

    /**
     * Which of the spots tried a spreader makes for: the first untainted one on dry land, or failing any, the first untainted one at all, over water.
     *
     * @return its index, or -1 where none is untainted
     */
    public static int pick(List<double[]> spots, java.util.function.Predicate<double[]> untainted, java.util.function.Predicate<double[]> wet)
    {
        int overWater = -1;
        for (int i = 0; i < spots.size(); i++)
        {
            var spot = spots.get(i);
            if (!untainted.test(spot))
                continue;
            if (!wet.test(spot))
                return i;
            if (overWater < 0)
                overWater = i;
        }
        return overWater;
    }

    /**
     * @param breaches every breach as its x, z and reach
     * @param nexuses  every nexus as its x and z
     */
    public static boolean untainted(double x, double z, List<double[]> breaches, List<double[]> nexuses)
    {
        for (var breach : breaches)
            if (distanceSqr(x, z, breach[0], breach[1]) <= breach[2] * breach[2])
                return false;
        double apart = InvasionBalance.NEXUS_RADIUS * 2;
        for (var nexus : nexuses)
            if (distanceSqr(x, z, nexus[0], nexus[1]) < apart * apart)
                return false;
        return true;
    }

    private static double distanceSqr(double x, double z, double ox, double oz)
    {
        return (x - ox) * (x - ox) + (z - oz) * (z - oz);
    }
}
