package net.voxelindustry.voidheart.common.invasion;

/**
 * What the sea floor a breach took rots back to once its flesh dies: the floor its biome lays, sand in warm water and rivers, gravel in cold, frozen and
 * deep water, with now and then a patch of clay, and never the grass or dirt land rots to. Pure, so it is unit tested; biomes are named by their ids'
 * paths and the floor it gives by a block id's path.
 */
public final class SeaFloor
{
    // About one column in this many rots to clay, in patches
    private static final int CLAY_ONE_IN = 9;

    private SeaFloor()
    {
    }

    /**
     * The block a column of sea floor rots to.
     *
     * @param biome the column's biome id path, as {@code deep_cold_ocean}
     */
    public static String floor(String biome, int x, int z)
    {
        // Clay in clumps two or three blocks across, the same for every column of one
        if (Math.floorMod(hash(Math.floorDiv(x, 3), Math.floorDiv(z, 3)), CLAY_ONE_IN) == 0)
            return "clay";
        if (biome.contains("frozen") || biome.contains("cold") || biome.contains("deep") || biome.equals("ocean"))
            return "gravel";
        return "sand";
    }

    private static int hash(int x, int z)
    {
        int mixed = x * 0x27D4EB2D ^ z * 0x165667B1;
        mixed ^= mixed >>> 15;
        mixed *= 0x2C1B3C6D;
        return mixed ^ mixed >>> 13;
    }
}
