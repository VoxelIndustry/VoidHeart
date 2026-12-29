package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

/**
 * How the plants of a garden ready for what comes bow to one spot of it: a step at a time, a patch of ground at once, each plant a little its own way. The
 * ones round the spot bow the most, those at the garden's edge only tilt, and one on the spot itself stands as it did.
 *
 * @param x      the way a plant bows, y and z the rest of it, one block long: along the ground for whatever stands on it, up or down too for what clings to a wall
 * @param amount how far it does, from nothing to 1
 */
public record Leaning(float x, float y, float z, float amount)
{
    /** The steps a patch bows in. */
    public static final int STEPS = 4;
    /** The side of a patch, in blocks: four of them to a chunk. */
    public static final int PATCH = 8;

    /** How far a plant bows after each step. */
    private static final float[] BOWED = { 0, 0.3F, 0.55F, 0.8F, 1 };
    /** How far from the spot plants bow in full, from where on they only tilt, in blocks, and how much that is. */
    private static final double  FULL = 8, EDGE = 32;
    private static final float   TILT = 0.35F;
    /** Nearer the spot than the first of these a plant doesn't move, and further than the second it is only held back by what is above. */
    private static final double  ON_IT = 0.8, OFF_IT = 2.5;
    /** How far either side of its way a plant may bow, in degrees, how much less than the rest, and how many in a hundred are a step behind. */
    private static final float   ASTRAY = 7, SHY = 0.2F;
    private static final int     LATE = 18;

    /** How a plant bows to a spot once its patch has taken some steps, or null for one that stands as it did. */
    public static @Nullable Leaning of(long spot, int step, int x, int y, int z)
    {
        if (step <= 0)
            return null;
        double dx = BlockPos.getX(spot) - x, dy = BlockPos.getY(spot) - y, dz = BlockPos.getZ(spot) - z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < ON_IT)
            return null;
        long own = mixed(BlockPos.asLong(x, y, z));
        if (Math.floorMod(own, 100) < LATE)
            step--;
        float amount = BOWED[Math.min(step, STEPS)] * (1 - SHY * share(own >>> 8)) * (float) Math.min(1, (flat - ON_IT) / (OFF_IT - ON_IT))
                * (float) (1 - (1 - TILT) * Math.clamp((flat - FULL) / (EDGE - FULL), 0, 1));
        if (amount <= 0)
            return null;
        double turn = Math.toRadians((share(own >>> 24) * 2 - 1) * ASTRAY), length = Math.sqrt(flat * flat + dy * dy);
        double cos = Math.cos(turn), sin = Math.sin(turn);
        return new Leaning((float) ((dx * cos - dz * sin) / length), (float) (dy / length), (float) ((dx * sin + dz * cos) / length), amount);
    }

    private static float share(long bits)
    {
        return (bits & 0xFFFF) / 65535F;
    }

    static long mixed(long seed)
    {
        long z = seed + 0x9E3779B97F4A7C15L;
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }

    // Patches, named by their place among each other as chunks are

    static long patch(long position)
    {
        return patch(BlockPos.getX(position), BlockPos.getZ(position));
    }

    static long patch(int x, int z)
    {
        return pack(Math.floorDiv(x, PATCH), Math.floorDiv(z, PATCH));
    }

    private static long pack(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    static int patchX(long patch)
    {
        return (int) (patch >> 32);
    }

    static int patchZ(long patch)
    {
        return (int) patch;
    }
}
