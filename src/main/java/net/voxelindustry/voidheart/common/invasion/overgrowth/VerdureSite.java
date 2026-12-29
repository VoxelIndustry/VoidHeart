package net.voxelindustry.voidheart.common.invasion.overgrowth;

import org.jspecify.annotations.Nullable;

/**
 * Where the Verdure climbs into stems and which of its patches bear, worked out from the place alone so that server and client agree. Pure, so it is unit
 * tested.
 *
 * @param height   how many blocks the stem climbs over the patch it grows from
 * @param tree     one that climbs higher than the rest once the overgrowth reaches its {@link OvergrowthStage#ORCHARD}
 * @param umbrella whether it ends in broad leaves rather than fronds
 */
public record VerdureSite(int height, boolean tree, boolean umbrella)
{
    /** There is one stem to a square of so many blocks, but for one square in so many left open. */
    static final int EVERY = 5;
    private static final int OPEN = 3;
    /** The shortest and tallest a stalk and a tree stand. */
    static final int STALK_LEAST = 2, STALK_MOST = 4, TREE_LEAST = 5, TREE_MOST = 8;
    /** One stem in so many is a tree, and one stalk in so many an umbrella. */
    private static final int TREES = 5, UMBRELLAS = 4;
    /** What the strain yields comes in drifts: one square of so many blocks in so many is one, where one patch in so many bears, and far fewer out of them. */
    private static final int DRIFT = 7, DRIFTS = 3, BEARS = 6, BEARS_ELSEWHERE = 60;

    /** The stem that grows in a column, or null for one with none. */
    public static @Nullable VerdureSite at(int x, int z)
    {
        int across = Math.floorDiv(x, EVERY), along = Math.floorDiv(z, EVERY);
        long mixed = mix(across, 7, along);
        if ((mixed >>> 40 & 0xFF) % OPEN == 0)
            return null;
        if (Math.floorMod(x, EVERY) != (int) (mixed & 0xFF) % EVERY || Math.floorMod(z, EVERY) != (int) (mixed >>> 8 & 0xFF) % EVERY)
            return null;
        boolean tree = (mixed >>> 16 & 0xFF) % TREES == 0;
        int least = tree ? TREE_LEAST : STALK_LEAST, most = tree ? TREE_MOST : STALK_MOST;
        return new VerdureSite(least + (int) (mixed >>> 24 & 0xFF) % (most - least + 1), tree, tree || (mixed >>> 32 & 0xFF) % UMBRELLAS == 0);
    }

    /** How high it may climb at a stage. */
    int height(OvergrowthStage stage)
    {
        return tree && stage.ordinal() < OvergrowthStage.ORCHARD.ordinal() ? STALK_MOST : height;
    }

    /** Whether a ripe patch bears what its strain yields. */
    public static boolean bears(int x, int y, int z)
    {
        boolean drift = (mix(Math.floorDiv(x, DRIFT), 11, Math.floorDiv(z, DRIFT)) >>> 16 & 0xFFFF) % DRIFTS == 0;
        return (mix(x, y, z) >>> 40 & 0xFFFF) % (drift ? BEARS : BEARS_ELSEWHERE) == 0;
    }

    /** What is rolled for a place, from 0 to 1, for what only its look hangs on. */
    public static float roll(int x, int y, int z)
    {
        return (mix(x, y, z) >>> 20 & 0xFFFF) / 65536F;
    }

    private static long mix(int x, int y, int z)
    {
        long mixed = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
        return mixed ^ mixed >>> 31;
    }
}
