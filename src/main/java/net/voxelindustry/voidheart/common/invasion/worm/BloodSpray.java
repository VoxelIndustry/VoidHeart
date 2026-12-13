package net.voxelindustry.voidheart.common.invasion.worm;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

/**
 * Where a burst of the worm's blood lands: a fan out of the struck segment toward whoever struck it, reaching {@link JormungandrBalance#SPRAY_REACH}
 * and as wide as {@link JormungandrBalance#SPRAY_FAN}. What it covers is withered, and the natural ground it lands on is laid lifeless.
 */
public final class BloodSpray
{
    /** How many drops of the fan land on the ground, each on one column. */
    public static final int DROPS = 26;

    private BloodSpray()
    {
    }

    /**
     * @param yaw the way the fan opens, in degrees as Minecraft counts yaw
     * @return the columns the drops land on, as {x, z} offsets from where it burst, each once, nearest first as they were thrown
     */
    public static List<int[]> landings(float yaw, long seed)
    {
        var random = new Random(seed);
        var columns = new LinkedHashSet<Long>();
        var landed = new ArrayList<int[]>();
        for (int i = 0; i < DROPS; i++)
        {
            // Spread evenly over the fan's area, the far drops as dense as the near
            double along = JormungandrBalance.SPRAY_REACH * Math.sqrt(0.08 + 0.92 * random.nextDouble());
            double angle = Math.toRadians(yaw + (random.nextDouble() - 0.5) * JormungandrBalance.SPRAY_FAN);
            int x = (int) Math.floor(-Math.sin(angle) * along + 0.5);
            int z = (int) Math.floor(Math.cos(angle) * along + 0.5);
            if (covers(x, 0, z, yaw) && columns.add(((long) x << 32) ^ (z & 0xFFFFFFFFL)))
                landed.add(new int[] { x, z });
        }
        return landed;
    }

    /**
     * Whether a place lies in the fan.
     *
     * @param dx  the place's offset from where it burst
     * @param yaw the way the fan opens
     */
    public static boolean covers(double dx, double dy, double dz, float yaw)
    {
        double flat = Math.hypot(dx, dz);
        if (flat > JormungandrBalance.SPRAY_REACH || Math.abs(dy) > JormungandrBalance.SPRAY_REACH / 2)
            return false;
        // Right by the burst, whatever the side
        if (flat < 1.5)
            return true;
        double toward = Math.toDegrees(Math.atan2(-dx, dz));
        double off = Math.abs(((toward - yaw) % 360 + 540) % 360 - 180);
        return off <= JormungandrBalance.SPRAY_FAN / 2 + 10;
    }
}
