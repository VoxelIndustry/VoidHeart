package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.util.Mth;

import java.util.Arrays;
import java.util.Random;

/**
 * The order the flesh takes the columns round a breach: nearest first, by a distance stretched in lobes and roughened column by column, so its edge comes
 * on ragged rather than as a circle. Fixed by the breach's seed, so a breach only ever keeps a count of the columns taken. Pure, so it is unit tested.
 */
public final class FleshFront
{
    // Lobes round the breach: how many of each and how far they stretch the distance either way
    private static final int[]   LOBES       = { 3, 5, 9 };
    private static final float[] LOBE_STRETCH = { 0.18F, 0.1F, 0.05F };
    // Column by column roughness, in blocks
    private static final float   ROUGHNESS   = 2.2F;

    private final int[]   dx;
    private final int[]   dz;
    private final float[] distance;

    private FleshFront(int[] dx, int[] dz, float[] distance)
    {
        this.dx = dx;
        this.dz = dz;
        this.distance = distance;
    }

    /**
     * Every column whose stretched distance lies within the reach, ordered. Columns past {@code maxReach} are left out altogether.
     */
    public static FleshFront of(long seed, int maxReach)
    {
        var edge = new Edge(seed);
        int span = maxReach + Math.round(ROUGHNESS) + 2;
        int size = (2 * span + 1) * (2 * span + 1);
        var keys = new long[size];
        int count = 0;
        for (int x = -span; x <= span; x++)
        {
            for (int z = -span; z <= span; z++)
            {
                float stretched = edge.distance(x, z);
                if (stretched > maxReach)
                    continue;
                // Sorted on the distance's bits, which order as the floats do for values at or over zero
                keys[count++] = (long) Float.floatToIntBits(stretched) << 32 | (long) (x & 0xFFFF) << 16 | z & 0xFFFF;
            }
        }
        keys = Arrays.copyOf(keys, count);
        Arrays.sort(keys);

        var dx = new int[count];
        var dz = new int[count];
        var distance = new float[count];
        for (int i = 0; i < count; i++)
        {
            distance[i] = Float.intBitsToFloat((int) (keys[i] >>> 32));
            dx[i] = (short) (keys[i] >> 16);
            dz[i] = (short) keys[i];
        }
        return new FleshFront(dx, dz, distance);
    }

    /** How far off a column counts as, for a seed. */
    public static final class Edge
    {
        private final long    seed;
        private final float[] phases = new float[LOBES.length];

        public Edge(long seed)
        {
            this.seed = seed;
            var random = new Random(seed);
            for (int i = 0; i < phases.length; i++)
                phases[i] = random.nextFloat() * Mth.TWO_PI;
        }

        public float distance(int x, int z)
        {
            float plain = Mth.sqrt((float) ((double) x * x + (double) z * z));
            if (plain == 0)
                return 0;
            float angle = (float) Math.atan2(z, x);
            float stretch = 1;
            for (int i = 0; i < LOBES.length; i++)
                stretch += LOBE_STRETCH[i] * Mth.sin(angle * LOBES[i] + phases[i]);
            return Math.max(0, plain * stretch + (jitter(seed, x, z) - 0.5F) * ROUGHNESS);
        }
    }

    private static float jitter(long seed, int x, int z)
    {
        long mixed = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        mixed ^= mixed >>> 29;
        return (mixed & 0xFFFFFF) / (float) 0x1000000;
    }

    public int size()
    {
        return dx.length;
    }

    public int dx(int index)
    {
        return dx[index];
    }

    public int dz(int index)
    {
        return dz[index];
    }

    /**
     * How many columns lie within this reach: the flesh holds the first this many.
     */
    public int within(float reach)
    {
        int low = 0, high = distance.length;
        while (low < high)
        {
            int middle = (low + high) >>> 1;
            if (distance[middle] <= reach)
                low = middle + 1;
            else
                high = middle;
        }
        return low;
    }
}
