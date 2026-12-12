package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The shapes of the Weeper's blood: how its hall floods as its runes break, creeping in raggedly from the walls toward the aisle until the open floor is
 * all blood, and where the gaps fall in the veils of blood it sweeps down its hall.
 */
public final class WeeperPattern
{
    /** How many broken runes flood the whole open floor, leaving only the dais and the slabs dry for its last runes. */
    public static final int    FULL_AT = 9;
    /** How ragged the flood's front is, in blocks it may run ahead or lag behind. */
    static final double        RAGGED  = 3;
    /** How far from the walls a veil's gaps keep, and how far apart. */
    static final int           GAP_MARGIN = 2;
    static final int           GAP_APART  = 4;

    private WeeperPattern()
    {
    }

    /** The share of its hall's open floor under blood with that many runes broken. */
    public static double floodShare(int broken)
    {
        return Mth.clamp(broken / (double) FULL_AT, 0, 1);
    }

    /** How many of so many cells of open floor are flooded with that many runes broken. */
    public static int flooded(int cells, int broken)
    {
        return (int) Math.ceil(cells * floodShare(broken));
    }

    /**
     * The hall's open floor in the order it floods: nearest the walls first, the front wandering by a noise of its own for each hall.
     *
     * @param floor its open floor, x and z of each cell
     * @param axis  the x of the hall's middle
     */
    public static List<int[]> floodOrder(List<int[]> floor, int axis, long seed)
    {
        int widest = 0;
        for (int[] cell : floor)
            widest = Math.max(widest, Math.abs(cell[0] - axis));
        int half = widest;
        var ordered = new ArrayList<>(floor);
        ordered.sort(Comparator.comparingDouble((int[] cell) -> half - Math.abs(cell[0] - axis) + RAGGED * noise(cell[0], cell[1], seed))
                .thenComparingInt(cell -> cell[1]).thenComparingInt(cell -> cell[0]));
        return ordered;
    }

    /** A smooth noise over the floor, 0 to 1, on a lattice of 4 blocks, so the flood's front runs in tongues rather than speckles. */
    static double noise(int x, int z, long seed)
    {
        int gx = Math.floorDiv(x, 4), gz = Math.floorDiv(z, 4);
        double fx = smooth(Math.floorMod(x, 4) / 4.0), fz = smooth(Math.floorMod(z, 4) / 4.0);
        double top = Mth.lerp(fx, lattice(gx, gz, seed), lattice(gx + 1, gz, seed));
        double bottom = Mth.lerp(fx, lattice(gx, gz + 1, seed), lattice(gx + 1, gz + 1, seed));
        return Mth.lerp(fz, top, bottom);
    }

    private static double lattice(int gx, int gz, long seed)
    {
        long hash = seed ^ gx * 0x9E3779B97F4A7C15L ^ gz * 0xC2B2AE3D27D4EB4FL;
        hash = (hash ^ hash >>> 31) * 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 29;
        return (hash >>> 11) / (double) (1L << 53);
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    /**
     * Where the gaps fall in a veil of blood across a hall so many columns wide: so many gaps of a width, apart and clear of the walls, as a mask with a bit
     * set for each open column from the hall's west side.
     */
    public static int gaps(Random random, int width, int count, int gapWidth)
    {
        int mask = 0;
        var starts = new ArrayList<Integer>();
        for (int tries = 0; starts.size() < count && tries < 64; tries++)
        {
            int start = GAP_MARGIN + random.nextInt(Math.max(1, width - 2 * GAP_MARGIN - gapWidth + 1));
            boolean apart = true;
            for (int other : starts)
                apart &= start + gapWidth + GAP_APART <= other || other + gapWidth + GAP_APART <= start;
            if (!apart)
                continue;
            starts.add(start);
            for (int column = start; column < start + gapWidth; column++)
                mask |= 1 << column;
        }
        return mask;
    }

    /** Whether a column of a veil is open. */
    public static boolean open(int mask, int column)
    {
        return column >= 0 && column < Integer.SIZE && (mask >>> column & 1) != 0;
    }
}
