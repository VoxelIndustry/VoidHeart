package net.voxelindustry.voidheart.client.curse;

import java.util.Arrays;

/**
 * The tithe's mask, drawn in ground pixels: sixteen to a block and lined up with the world's block grid, so it sits on floors as a block's own pixels do.
 * Shapes are filled into one coverage, so where they overlap nothing darkens twice. Kept one pixel clear all round, so sampling past its edge finds nothing.
 */
public final class TitheCanvas
{
    public static final int PIXELS_PER_BLOCK = 16;

    private static final byte EMPTY = 0;
    private static final byte FILLED = 1;

    private int originX;
    private int originZ;
    private int width;
    private int height;
    private byte[] cover = new byte[0];
    private byte[] glow = new byte[0];

    // Below every mark, so nothing lights a pixel once darkened
    private static final byte DARKENED = -1;

    /**
     * Clears the canvas over the given window, in ground pixels.
     */
    public void reset(int originX, int originZ, int width, int height)
    {
        this.originX = originX;
        this.originZ = originZ;
        this.width = width;
        this.height = height;
        if (cover.length != width * height)
        {
            cover = new byte[width * height];
            glow = new byte[width * height];
        }
        else
        {
            Arrays.fill(cover, EMPTY);
            Arrays.fill(glow, (byte) 0);
        }
    }

    public int originX()
    {
        return originX;
    }

    public int originZ()
    {
        return originZ;
    }

    public int width()
    {
        return width;
    }

    public int height()
    {
        return height;
    }

    /**
     * Fills the convex hull of the given points, in blocks on the ground. A pixel is filled when its centre lies inside.
     */
    public void fillHull(double[] xs, double[] zs, int count)
    {
        if (count < 3)
            return;
        var hull = ConvexHull.of(xs, zs, count);
        fillPolygon(hull[0], hull[1], hull[0].length);
    }

    /**
     * Fills a polygon given in blocks on the ground, by the even-odd rule.
     */
    public void fillPolygon(double[] xs, double[] zs, int count)
    {
        if (count < 3)
            return;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (int i = 0; i < count; i++)
        {
            minZ = Math.min(minZ, zs[i]);
            maxZ = Math.max(maxZ, zs[i]);
        }

        int rowFrom = Math.max(1, (int) Math.floor(minZ * PIXELS_PER_BLOCK - 0.5) - originZ);
        int rowTo = Math.min(height - 2, (int) Math.ceil(maxZ * PIXELS_PER_BLOCK - 0.5) - originZ);
        double[] crossings = new double[count];
        for (int row = rowFrom; row <= rowTo; row++)
        {
            double z = (row + originZ + 0.5) / PIXELS_PER_BLOCK;
            int found = 0;
            for (int i = 0, j = count - 1; i < count; j = i++)
            {
                if ((zs[i] > z) != (zs[j] > z))
                    crossings[found++] = xs[i] + (z - zs[i]) * (xs[j] - xs[i]) / (zs[j] - zs[i]);
            }
            Arrays.sort(crossings, 0, found);
            for (int k = 0; k + 1 < found; k += 2)
            {
                int from = Math.max(1, (int) Math.ceil(crossings[k] * PIXELS_PER_BLOCK - 0.5) - originX);
                int to = Math.min(width - 2, (int) Math.floor(crossings[k + 1] * PIXELS_PER_BLOCK - 0.5) - originX);
                for (int column = from; column <= to; column++)
                    fill(column, row);
            }
        }
    }

    /**
     * A band of the given width between two ground points, in blocks, with round ends so that a chain of them bends without gaps.
     */
    public void fillStroke(double fromX, double fromZ, double toX, double toZ, double fromWidth, double toWidth)
    {
        double dx = toX - fromX;
        double dz = toZ - fromZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length > 1.0E-6)
        {
            double nx = -dz / length;
            double nz = dx / length;
            fillPolygon(new double[] {
                            fromX + nx * fromWidth / 2, toX + nx * toWidth / 2, toX - nx * toWidth / 2, fromX - nx * fromWidth / 2},
                    new double[] {
                            fromZ + nz * fromWidth / 2, toZ + nz * toWidth / 2, toZ - nz * toWidth / 2, fromZ - nz * fromWidth / 2},
                    4);
        }
        fillDisc(fromX, fromZ, fromWidth / 2);
        fillDisc(toX, toZ, toWidth / 2);
        fillSpine(fromX, fromZ, toX, toZ);
    }

    /**
     * Every pixel the segment passes through, stepping edge to edge, so a stroke thinner than a pixel still comes out as one joined line.
     */
    private void fillSpine(double fromX, double fromZ, double toX, double toZ)
    {
        double x = fromX * PIXELS_PER_BLOCK;
        double z = fromZ * PIXELS_PER_BLOCK;
        double dx = toX * PIXELS_PER_BLOCK - x;
        double dz = toZ * PIXELS_PER_BLOCK - z;
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(z);
        int endColumn = (int) Math.floor(x + dx);
        int endRow = (int) Math.floor(z + dz);
        int stepX = dx > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double perX = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx);
        double perZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double nextX = dx == 0 ? Double.MAX_VALUE : (dx > 0 ? column + 1 - x : x - column) * perX;
        double nextZ = dz == 0 ? Double.MAX_VALUE : (dz > 0 ? row + 1 - z : z - row) * perZ;

        int steps = Math.abs(endColumn - column) + Math.abs(endRow - row);
        for (int i = 0; i <= steps; i++)
        {
            int localX = column - originX;
            int localZ = row - originZ;
            if (inside(localX, localZ))
                fill(localX, localZ);
            if (nextX < nextZ)
            {
                column += stepX;
                nextX += perX;
            }
            else
            {
                row += stepZ;
                nextZ += perZ;
            }
        }
    }

    public void fillDisc(double x, double z, double radius)
    {
        int centerX = (int) Math.floor(x * PIXELS_PER_BLOCK) - originX;
        int centerZ = (int) Math.floor(z * PIXELS_PER_BLOCK) - originZ;
        int reach = (int) Math.ceil(radius * PIXELS_PER_BLOCK) + 1;
        double radiusSq = radius * radius * PIXELS_PER_BLOCK * PIXELS_PER_BLOCK;
        for (int row = centerZ - reach; row <= centerZ + reach; row++)
        {
            for (int column = centerX - reach; column <= centerX + reach; column++)
            {
                double px = column + originX + 0.5 - x * PIXELS_PER_BLOCK;
                double pz = row + originZ + 0.5 - z * PIXELS_PER_BLOCK;
                if (px * px + pz * pz <= radiusSq && inside(column, row))
                    fill(column, row);
            }
        }
    }

    // Shadow there, whatever light was laid on it before or after
    public void darken(int groundPixelX, int groundPixelZ)
    {
        int column = groundPixelX - originX;
        int row = groundPixelZ - originZ;
        if (!inside(column, row))
            return;
        cover[row * width + column] = FILLED;
        glow[row * width + column] = DARKENED;
    }

    /**
     * Lays a mark of {@link TitheMarks} on a pixel, the higher mark winning where two meet. Marks show through the shadow and past its edge.
     */
    public void light(int groundPixelX, int groundPixelZ, int mark)
    {
        int column = groundPixelX - originX;
        int row = groundPixelZ - originZ;
        if (inside(column, row) && glow[row * width + column] != DARKENED)
            glow[row * width + column] = (byte) Math.max(glow[row * width + column], mark);
    }

    public boolean filled(int groundPixelX, int groundPixelZ)
    {
        int column = groundPixelX - originX;
        int row = groundPixelZ - originZ;
        return column >= 0 && row >= 0 && column < width && row < height && cover[row * width + column] == FILLED;
    }

    public int markAt(int groundPixelX, int groundPixelZ)
    {
        int column = groundPixelX - originX;
        int row = groundPixelZ - originZ;
        if (column < 0 || row < 0 || column >= width || row >= height)
            return 0;
        return Math.max(glow[row * width + column], 0);
    }

    public int filledCount()
    {
        return count(FILLED);
    }

    public int markCount(int mark)
    {
        int count = 0;
        for (byte level : glow)
            if (level == mark)
                count++;
        return count;
    }

    private int count(byte kind)
    {
        int count = 0;
        for (byte pixel : cover)
            if (pixel == kind)
                count++;
        return count;
    }

    /**
     * Alpha of each pixel of the shadow, row by row: the core at one step, a pixel's rim around it and around every hole at another.
     */
    public int[] shadeAlpha(int coreAlpha, int rimAlpha)
    {
        var alpha = new int[width * height];
        for (int row = 0; row < height; row++)
        {
            for (int column = 0; column < width; column++)
            {
                int index = row * width + column;
                if (cover[index] != FILLED)
                    continue;
                boolean rim = !filledAt(column - 1, row) || !filledAt(column + 1, row) || !filledAt(column, row - 1) || !filledAt(column, row + 1);
                alpha[index] = rim ? rimAlpha : coreAlpha;
            }
        }
        return alpha;
    }

    public int[] marks()
    {
        var marks = new int[width * height];
        for (int i = 0; i < marks.length; i++)
            marks[i] = Math.max(glow[i], 0);
        return marks;
    }

    private boolean filledAt(int column, int row)
    {
        return inside(column, row) && cover[row * width + column] == FILLED;
    }

    private boolean inside(int column, int row)
    {
        return column >= 1 && row >= 1 && column < width - 1 && row < height - 1;
    }

    private void fill(int column, int row)
    {
        int index = row * width + column;
        if (cover[index] == EMPTY)
            cover[index] = FILLED;
    }

    static final class ConvexHull
    {
        private ConvexHull()
        {
        }

        /**
         * Andrew's monotone chain, counter-clockwise, as {xs, zs}.
         */
        static double[][] of(double[] xs, double[] zs, int count)
        {
            Integer[] order = new Integer[count];
            for (int i = 0; i < count; i++)
                order[i] = i;
            Arrays.sort(order, (a, b) -> xs[a] != xs[b] ? Double.compare(xs[a], xs[b]) : Double.compare(zs[a], zs[b]));

            int[] hull = new int[2 * count];
            int size = 0;
            for (int i = 0; i < count; i++)
            {
                while (size >= 2 && cross(xs, zs, hull[size - 2], hull[size - 1], order[i]) <= 0)
                    size--;
                hull[size++] = order[i];
            }
            for (int i = count - 2, lower = size + 1; i >= 0; i--)
            {
                while (size >= lower && cross(xs, zs, hull[size - 2], hull[size - 1], order[i]) <= 0)
                    size--;
                hull[size++] = order[i];
            }
            size = Math.max(size - 1, 0);

            var result = new double[2][size];
            for (int i = 0; i < size; i++)
            {
                result[0][i] = xs[hull[i]];
                result[1][i] = zs[hull[i]];
            }
            return result;
        }

        private static double cross(double[] xs, double[] zs, int o, int a, int b)
        {
            return (xs[a] - xs[o]) * (zs[b] - zs[o]) - (zs[a] - zs[o]) * (xs[b] - xs[o]);
        }
    }
}
