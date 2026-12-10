package net.voxelindustry.voidheart.common.curse;

import org.jspecify.annotations.Nullable;

/**
 * Where something left out on the ground would tempt the player most: what they carry that seems worth the most, and an open patch of ground a few
 * steps ahead in plain sight to leave a copy of it on.
 */
public final class AlmsSite
{
    public static final int NEAREST  = 5;
    public static final int FARTHEST = 8;

    private static final int    HEADINGS    = 24;
    // Ahead of the player first, within this much either side of where they look
    private static final double AHEAD       = Math.toRadians(35);
    private static final double STEP        = 0.2;

    private AlmsSite()
    {
    }

    /**
     * How much an item seems worth, from what a glance at it tells: how rare it is, whether it is enchanted, what it is made of and whether it is the
     * mod's own.
     *
     * @param rarity the item's rarity, 0 for common up to 3 for epic
     */
    public static int worth(String namespace, String path, int rarity, boolean enchanted, int count)
    {
        int worth = rarity * 1000;
        if (enchanted)
            worth += 400;
        if (path.contains("netherite"))
            worth += 300;
        else if (path.contains("diamond"))
            worth += 220;
        else if (path.contains("emerald"))
            worth += 140;
        else if (path.contains("gold"))
            worth += 80;
        else if (path.contains("iron"))
            worth += 40;
        if (!namespace.equals("minecraft"))
            worth += 160;
        // The count only breaks ties
        return worth + Math.min(count, 64) / 16;
    }

    public record Spot(int x, int y, int z)
    {
        public double centerX()
        {
            return x + 0.5;
        }

        public double centerZ()
        {
            return z + 0.5;
        }
    }

    /**
     * Open ground in sight at the right distance, ahead of where the player looks when any is, else anywhere around them.
     */
    public static @Nullable Spot find(PsalmSite.Terrain terrain, double eyeX, double feetY, double eyeZ, float yaw, long seed)
    {
        int feet = (int) Math.floor(feetY + 1.0E-3);
        double look = Math.toRadians(yaw);
        Spot behind = null;
        int start = Math.floorMod((int) seed, HEADINGS);
        for (int index = 0; index < HEADINGS; index++)
        {
            double angle = (start + index) * Math.PI * 2 / HEADINGS;
            // The game's yaw faces (-sin, cos)
            double dx = -Math.sin(angle);
            double dz = Math.cos(angle);
            var spot = along(terrain, eyeX, feet, eyeZ, dx, dz);
            if (spot == null)
                continue;
            double off = Math.abs(Math.atan2(Math.sin(angle - look), Math.cos(angle - look)));
            if (off <= AHEAD)
                return spot;
            if (behind == null)
                behind = spot;
        }
        return behind;
    }

    private static @Nullable Spot along(PsalmSite.Terrain terrain, double eyeX, int feet, double eyeZ, double dx, double dz)
    {
        int head = feet + 1;
        for (double distance = STEP; distance <= FARTHEST; distance += STEP)
        {
            int x = (int) Math.floor(eyeX + dx * distance);
            int z = (int) Math.floor(eyeZ + dz * distance);
            if (!terrain.open(x, head, z))
                return null;
            if (distance < NEAREST)
                continue;
            // Water or a drop here may give way to ground a step further on
            for (int y : new int[] { feet, feet - 1, feet + 1 })
                if (terrain.open(x, y, z) && terrain.open(x, y + 1, z) && terrain.standsOn(x, y - 1, z))
                    return new Spot(x, y, z);
        }
        return null;
    }
}
