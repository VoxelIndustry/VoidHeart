package net.voxelindustry.voidheart.client.render.altar;

import java.util.Arrays;

/**
 * The tear a void altar opens over itself, as a grid of whole pixels: the void inside it, then an edge, a rim and a halo around it by their distance
 * to the void. The tear is tall and lens shaped, its middle wandering left and right like a crack, and its sides crawl by a pixel now and then so it
 * never holds still. It opens as a seam of bright edge before any void shows, so a tear less than a pixel wide is still seen.
 * <p>
 * Everything comes from the seed, the time and how open it is, so it is the same from one frame to the next and unit tested.
 */
public final class RiftShape
{
    public static final byte EMPTY = 0;
    public static final byte CORE  = 1;
    public static final byte EDGE  = 2;
    public static final byte RIM   = 3;
    public static final byte HALO  = 4;

    // Pixels tall at full length, and half as wide at its widest
    public static final int ROWS       = 24;
    public static final int HALF_WIDTH = 4;
    // How far its middle wanders from a straight line, and how often its sides crawl, in ticks
    public static final int   WANDER      = 2;
    public static final float CRAWL_TICKS = 14;
    // Its sides keep this sharp a point, the profile's power under 1 fattening its middle
    private static final double PROFILE_POWER = 0.75;
    public static final int     MAX_HALO      = 6;
    // Of every hundred halo pixels a step, two steps and further out, how many are lit
    private static final int[]  HALO_KEPT     = {65, 30, 15};

    private static final int MARGIN = MAX_HALO + 1;

    public final int width  = 2 * (HALF_WIDTH + 2 + WANDER + MARGIN) + 1;
    public final int height = ROWS + 2 * MARGIN;

    private final byte[] cells    = new byte[width * height];
    private final int[]  distance = new int[width * height];
    private final int[]  queue    = new int[width * height];
    private final int[]  seams    = new int[ROWS];

    /**
     * @param length how much of its full length shows, from nothing to 1
     * @param open   how far its sides have parted, 0 for a bare seam
     * @param halo   how many pixels its glow reaches past the edge and rim
     */
    public void build(long seed, float time, float length, float open, int halo)
    {
        Arrays.fill(cells, EMPTY);
        Arrays.fill(distance, Integer.MAX_VALUE);
        int head = 0;
        int tail = 0;
        int seamCount = 0;

        int rows = Math.round(ROWS * Math.clamp(length, 0, 1));
        if (length > 0 && rows == 0)
            rows = 1;
        int reach = 2 + Math.clamp(halo, 0, MAX_HALO);

        int[] wander = wander(seed);
        int bottom = MARGIN + (ROWS - rows) / 2;
        int middle = width / 2;
        for (int i = 0; i < rows; i++)
        {
            double along = (i + 0.5) / rows;
            int full = Math.clamp((int) (along * ROWS), 0, ROWS - 1);
            int center = middle + wander[full];
            int half = (int) Math.round(Math.pow(Math.sin(Math.PI * along), PROFILE_POWER) * HALF_WIDTH * Math.max(open, 0));
            int y = bottom + i;

            if (half == 0)
            {
                // A seam: the edge itself, with nothing yet behind it
                int index = y * width + center;
                distance[index] = 1;
                seams[seamCount++] = index;
                continue;
            }
            int left = center - half;
            int right = center + half - 1;
            if (half >= 2)
            {
                left -= crawl(seed, full * 2, time);
                right += crawl(seed, full * 2 + 1, time);
            }
            for (int x = left; x <= right; x++)
            {
                int index = y * width + x;
                distance[index] = 0;
                queue[tail++] = index;
            }
        }

        // Out from the void and seams, a pixel's eight neighbours each a step further. Seams start a step out, so they queue after the void
        for (int i = 0; i < seamCount; i++)
            queue[tail++] = seams[i];
        while (head < tail)
        {
            int index = queue[head++];
            int next = distance[index] + 1;
            if (next > reach)
                continue;
            int x = index % width;
            int y = index / width;
            for (int dy = -1; dy <= 1; dy++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    int nx = x + dx;
                    int ny = y + dy;
                    if ((dx == 0 && dy == 0) || nx < 0 || ny < 0 || nx >= width || ny >= height)
                        continue;
                    int neighbour = ny * width + nx;
                    if (distance[neighbour] <= next)
                        continue;
                    distance[neighbour] = next;
                    queue[tail++] = neighbour;
                }
            }
        }

        // The halo frays: fewer of its pixels lit the further out they lie, fixed to the grid so they don't blink
        for (int index = 0; index < cells.length; index++)
        {
            int d = distance[index];
            if (d >= 3 && d <= reach)
                cells[index] = Math.floorMod(hash(seed, index, 7), 100) < HALO_KEPT[Math.min(d - 3, HALO_KEPT.length - 1)] ? HALO : EMPTY;
            else
                cells[index] = d == 0 ? CORE : d == 1 ? EDGE : d == 2 ? RIM : EMPTY;
        }
    }

    public byte cell(int x, int y)
    {
        return cells[y * width + x];
    }

    /**
     * Visits each row's runs of one kind of pixel, merged so a row of the same kind is one quad. Positions are in pixels from the tear's middle, y up.
     */
    public void runs(RunVisitor visitor)
    {
        int middleX = width / 2;
        int middleY = MARGIN + ROWS / 2;
        for (int y = 0; y < height; y++)
        {
            int x = 0;
            while (x < width)
            {
                byte kind = cells[y * width + x];
                int start = x;
                while (x < width && cells[y * width + x] == kind)
                    x++;
                if (kind != EMPTY)
                    visitor.run(kind, start - middleX, x - middleX, y - middleY);
            }
        }
    }

    /**
     * @return pixels down from the tear's middle to below its lowest row, where what it pours leaves it
     */
    public static int bottomOffset()
    {
        return ROWS / 2;
    }

    /**
     * Its middle's path, a pixel left or right at a time, the same at every length so the crack only stretches as it opens.
     */
    private static int[] wander(long seed)
    {
        int[] offsets = new int[ROWS];
        int offset = 0;
        for (int row = 0; row < ROWS; row++)
        {
            int step = Math.floorMod(hash(seed, row, 0), 4);
            offset = Math.clamp(offset + (step == 0 ? -1 : step == 3 ? 1 : 0), -WANDER, WANDER);
            offsets[row] = offset;
        }
        return offsets;
    }

    /**
     * @return how many pixels a side reaches out of true now, mostly none and now and then one either way, eased between steps so it drifts
     */
    static int crawl(long seed, int side, float time)
    {
        float t = time / CRAWL_TICKS;
        long step = (long) Math.floor(t);
        float within = t - step;
        float from = signed(hash(seed, side, step));
        float to = signed(hash(seed, side, step + 1));
        float eased = within * within * (3 - 2 * within);
        return Math.round((from + (to - from) * eased) * 1.4F);
    }

    private static float signed(int hash)
    {
        return (Math.floorMod(hash, 2001) - 1000) / 1000F;
    }

    private static int hash(long seed, int a, long b)
    {
        long h = seed * 0x9E3779B97F4A7C15L + a * 0xC2B2AE3D27D4EB4FL + b * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (int) h;
    }

    @FunctionalInterface
    public interface RunVisitor
    {
        void run(byte kind, int fromX, int toX, int y);
    }
}
