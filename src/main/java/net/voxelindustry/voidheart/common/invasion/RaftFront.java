package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

/**
 * Which wet columns a breach's flesh lays its raft over. Within the ribcage the raft lies almost whole, so the ribs and the tear stand on it; past the
 * ribcage it breaks into floating skerries with open leads of water between them, thinning toward the edge of the reach. The skerries come from smooth
 * noise over the breach's seed, so they lie in clumps rather than scattered blocks, and never change. Pure, so it is unit tested.
 */
public final class RaftFront
{
    // Within this many blocks of the core the raft lies almost whole, round the ribs' mounds
    public static final float CAGE          = 10;
    public static final float CAGE_COVER    = 0.94F;
    // Past the ribcage, the share of the water rafted falls from the first to the last at the edge of the farthest reach
    public static final float NEAR_COVER    = 0.7F;
    public static final float FAR_COVER     = 0.42F;
    // The raft heart under the core is always whole, this far round it
    public static final float HEART         = 1.6F;
    // How wide the skerries' clumps are, in blocks, and how much the noise is roughened column by column
    private static final int   CELL         = 6;
    private static final float ROUGHNESS    = 0.12F;

    private RaftFront()
    {
    }

    /**
     * Whether the raft lies over a wet column, an offset from the core.
     */
    public static boolean rafted(long seed, int dx, int dz)
    {
        float distance = Mth.sqrt(dx * dx + dz * dz);
        if (distance <= HEART)
            return true;
        return level(seed, dx, dz) < threshold(cover(distance));
    }

    /**
     * The share of the water rafted this far from the core.
     */
    public static float cover(float distance)
    {
        if (distance <= CAGE)
            return CAGE_COVER;
        float along = Mth.clamp((distance - CAGE) / (InvasionBalance.REACH_LAST - CAGE), 0, 1);
        return Mth.lerp(along, NEAR_COVER, FAR_COVER);
    }

    /**
     * The noise level under which a column is rafted, for a share of columns to be: smoothed noise gathers round its middle, so a share is
     * stretched out from 0.5 to the level that leaves about that share under it.
     */
    static float threshold(float cover)
    {
        // The smoothed noise with its roughening is near a triangle over 0..1, steeper in the middle; this inverts that spread
        if (cover <= 0.5F)
            return Mth.sqrt(cover / 2);
        return 1 - Mth.sqrt((1 - cover) / 2);
    }

    /**
     * Smooth value noise over the breach's seed, cells {@link #CELL} blocks wide, roughened a little column by column.
     */
    static float level(long seed, int dx, int dz)
    {
        int cx = Math.floorDiv(dx, CELL), cz = Math.floorDiv(dz, CELL);
        float fx = smooth((dx - cx * CELL) / (float) CELL), fz = smooth((dz - cz * CELL) / (float) CELL);
        float a = hash(seed, cx, cz), b = hash(seed, cx + 1, cz), c = hash(seed, cx, cz + 1), d = hash(seed, cx + 1, cz + 1);
        float value = Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
        return Mth.clamp(value + (hash(seed ^ 0x5DEECE66DL, dx, dz) - 0.5F) * 2 * ROUGHNESS, 0, 1);
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }

    private static float hash(long seed, int x, int z)
    {
        long mixed = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        return (mixed & 0xFFFFFF) / (float) 0x1000000;
    }
}
