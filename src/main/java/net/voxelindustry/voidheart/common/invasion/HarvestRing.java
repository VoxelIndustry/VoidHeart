package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The harvest's front, which never stops: it eats outward from its breach a ring at a time, every column whose middle lies at least so far from the
 * core's and less than a block farther, round the ring in order of bearing, so the land goes as a widening circle. Pure, so it is unit tested.
 */
public final class HarvestRing
{
    // Where the front starts, past the breach's pools and the tentacles that dug them, which it leaves to the breach
    public static final int START = InvasionBalance.POOL_REACH + 2;

    private HarvestRing()
    {
    }

    /**
     * The columns of one ring, as {dx, dz} from the core, in order of bearing.
     */
    public static List<int[]> ring(int radius)
    {
        var ring = new ArrayList<int[]>();
        int reach = radius + 1;
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance >= radius && distance < radius + 1)
                    ring.add(new int[] { dx, dz });
            }
        ring.sort(Comparator.comparingDouble(column -> Math.atan2(column[1], column[0])));
        return ring;
    }

    /**
     * Whether a column, as an offset from the core, lies in land a front at a radius has already passed over.
     */
    public static boolean passed(int dx, int dz, int radius)
    {
        double distance = Math.sqrt(dx * dx + dz * dz);
        return distance >= START && distance < radius;
    }
}
