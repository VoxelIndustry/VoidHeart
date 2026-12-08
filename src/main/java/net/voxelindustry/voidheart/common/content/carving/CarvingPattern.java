package net.voxelindustry.voidheart.common.content.carving;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.SplittableRandom;

/**
 * How a carving breaks into its fragments: a voronoi split of its pixels around evenly spread seeds, with edges roughened as broken stone is. Worked out from
 * the carving's size, piece count and seed alone, so every world and both sides agree on it.
 * <p>
 * Pixels run left to right and top to bottom as the wall is seen, {@link #PIXELS} to a block.
 */
public final class CarvingPattern
{
    public static final int PIXELS = 16;

    /** Rounds of moving each seed to the middle of its cell, which evens the cells' sizes. */
    private static final int RELAXATIONS = 8;
    /** How far, in pixels, a cell's edge may wander from the straight voronoi line. */
    private static final double ROUGHNESS = 1.4;

    private final int width;
    private final int height;
    private final int pieces;
    /** Each pixel's cell, row after row. */
    private final int[] cells;
    private final double[] centreU;
    private final double[] centreV;
    private final int[] sizes;
    private final long[] blocks;

    private CarvingPattern(int width, int height, int pieces, int[] cells)
    {
        this.width = width;
        this.height = height;
        this.pieces = pieces;
        this.cells = cells;
        centreU = new double[pieces];
        centreV = new double[pieces];
        sizes = new int[pieces];
        blocks = new long[pieces];
        for (int v = 0; v < height; v++)
        {
            for (int u = 0; u < width; u++)
            {
                int cell = cells[v * width + u];
                blocks[cell] |= 1L << ((v / PIXELS) * (width / PIXELS) + u / PIXELS);
                centreU[cell] += u + 0.5;
                centreV[cell] += v + 0.5;
                sizes[cell]++;
            }
        }
        for (int cell = 0; cell < pieces; cell++)
        {
            centreU[cell] /= sizes[cell];
            centreV[cell] /= sizes[cell];
        }
    }

    /**
     * @param blocksWide the carving's width in blocks
     * @param blocksTall its height in blocks
     */
    public static CarvingPattern of(int blocksWide, int blocksTall, int pieces, long seed)
    {
        int width = blocksWide * PIXELS;
        int height = blocksTall * PIXELS;
        var random = new SplittableRandom(seed);

        // Seeds start on a jittered grid as near square as the panel allows, then relax
        int columns = Math.max(1, (int) Math.round(Math.sqrt(pieces * (double) width / height)));
        double[] seedU = new double[pieces];
        double[] seedV = new double[pieces];
        for (int i = 0; i < pieces; i++)
        {
            int rows = (pieces + columns - 1) / columns;
            int column = i % columns;
            int row = i / columns;
            seedU[i] = (column + 0.2 + 0.6 * random.nextDouble()) * width / columns;
            seedV[i] = (row + 0.2 + 0.6 * random.nextDouble()) * height / rows;
        }

        int[] cells = new int[width * height];
        for (int round = 0; round <= RELAXATIONS; round++)
        {
            assign(cells, width, height, seedU, seedV, 0, 0);
            if (round == RELAXATIONS)
                break;
            double[] sumU = new double[pieces];
            double[] sumV = new double[pieces];
            int[] count = new int[pieces];
            for (int v = 0; v < height; v++)
                for (int u = 0; u < width; u++)
                {
                    int cell = cells[v * width + u];
                    sumU[cell] += u + 0.5;
                    sumV[cell] += v + 0.5;
                    count[cell]++;
                }
            for (int i = 0; i < pieces; i++)
                if (count[i] > 0)
                {
                    seedU[i] = sumU[i] / count[i];
                    seedV[i] = sumV[i] / count[i];
                }
        }

        assign(cells, width, height, seedU, seedV, ROUGHNESS, seed);
        mendIslands(cells, width, height, pieces);
        return new CarvingPattern(width, height, pieces, cells);
    }

    /** Gives each pixel to its nearest seed, the distance shaken by {@code roughness} pixels of noise so edges break rather than run straight. */
    private static void assign(int[] cells, int width, int height, double[] seedU, double[] seedV, double roughness, long seed)
    {
        for (int v = 0; v < height; v++)
        {
            for (int u = 0; u < width; u++)
            {
                int best = 0;
                double bestDistance = Double.MAX_VALUE;
                for (int i = 0; i < seedU.length; i++)
                {
                    double du = u + 0.5 - seedU[i];
                    double dv = v + 0.5 - seedV[i];
                    double distance = Math.sqrt(du * du + dv * dv);
                    if (roughness > 0)
                        distance += roughness * noise(seed, u, v, i);
                    if (distance < bestDistance)
                    {
                        bestDistance = distance;
                        best = i;
                    }
                }
                cells[v * width + u] = best;
            }
        }
    }

    /** A value in [-1, 1] smooth enough over pixels that an edge wanders instead of fraying. */
    private static double noise(long seed, int u, int v, int cell)
    {
        double x = u / 2.5;
        double y = v / 2.5;
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        double fx = x - x0;
        double fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = lattice(seed, x0, y0, cell);
        double b = lattice(seed, x0 + 1, y0, cell);
        double c = lattice(seed, x0, y0 + 1, cell);
        double d = lattice(seed, x0 + 1, y0 + 1, cell);
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    private static double lattice(long seed, int x, int y, int cell)
    {
        long hash = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (cell * 0x165667B19E3779F9L);
        hash = (hash ^ (hash >>> 30)) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ (hash >>> 27)) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        return ((hash >>> 11) * 0x1.0p-53) * 2 - 1;
    }

    /** Hands every pixel cut off from the main body of its cell to a neighbouring cell, so each fragment is one piece. */
    private static void mendIslands(int[] cells, int width, int height, int pieces)
    {
        boolean changed = true;
        while (changed)
        {
            changed = false;
            var kept = new BitSet(cells.length);
            for (int cell = 0; cell < pieces; cell++)
            {
                // The largest connected part of the cell is the one kept
                var seen = new BitSet(cells.length);
                BitSet largest = null;
                int largestSize = 0;
                for (int i = 0; i < cells.length; i++)
                {
                    if (cells[i] != cell || seen.get(i))
                        continue;
                    var part = flood(cells, width, height, i, seen);
                    if (part.cardinality() > largestSize)
                    {
                        largest = part;
                        largestSize = part.cardinality();
                    }
                }
                if (largest != null)
                    kept.or(largest);
            }
            for (int i = 0; i < cells.length; i++)
            {
                if (kept.get(i))
                    continue;
                int u = i % width;
                int v = i / width;
                int[][] around = { { u - 1, v }, { u + 1, v }, { u, v - 1 }, { u, v + 1 } };
                for (var next : around)
                {
                    if (next[0] < 0 || next[1] < 0 || next[0] >= width || next[1] >= height)
                        continue;
                    int j = next[1] * width + next[0];
                    if (kept.get(j) && cells[j] != cells[i])
                    {
                        cells[i] = cells[j];
                        changed = true;
                        break;
                    }
                }
            }
        }
    }

    private static BitSet flood(int[] cells, int width, int height, int start, BitSet seen)
    {
        var part = new BitSet(cells.length);
        var queue = new ArrayDeque<Integer>();
        queue.add(start);
        seen.set(start);
        int cell = cells[start];
        while (!queue.isEmpty())
        {
            int i = queue.poll();
            part.set(i);
            int u = i % width;
            int v = i / width;
            if (u > 0)
                visit(cells, i - 1, cell, seen, queue);
            if (u < width - 1)
                visit(cells, i + 1, cell, seen, queue);
            if (v > 0)
                visit(cells, i - width, cell, seen, queue);
            if (v < height - 1)
                visit(cells, i + width, cell, seen, queue);
        }
        return part;
    }

    private static void visit(int[] cells, int i, int cell, BitSet seen, ArrayDeque<Integer> queue)
    {
        if (cells[i] == cell && !seen.get(i))
        {
            seen.set(i);
            queue.add(i);
        }
    }

    public int width()
    {
        return width;
    }

    public int height()
    {
        return height;
    }

    public int pieces()
    {
        return pieces;
    }

    public int cellAt(int u, int v)
    {
        return cells[v * width + u];
    }

    public int size(int cell)
    {
        return sizes[cell];
    }

    public double centreU(int cell)
    {
        return centreU[cell];
    }

    public double centreV(int cell)
    {
        return centreV[cell];
    }

    /** Whether the pixel lies on its cell's edge: some pixel beside it belongs to another cell, or it is on the carving's own edge. */
    public boolean isEdge(int u, int v)
    {
        int cell = cellAt(u, v);
        return u == 0 || v == 0 || u == width - 1 || v == height - 1
               || cellAt(u - 1, v) != cell || cellAt(u + 1, v) != cell || cellAt(u, v - 1) != cell || cellAt(u, v + 1) != cell;
    }

    /** Whether the pixel touches another cell, which is where a seam between two laid fragments shows. */
    public boolean bordersOther(int u, int v)
    {
        int cell = cellAt(u, v);
        return (u > 0 && cellAt(u - 1, v) != cell) || (u < width - 1 && cellAt(u + 1, v) != cell)
               || (v > 0 && cellAt(u, v - 1) != cell) || (v < height - 1 && cellAt(u, v + 1) != cell);
    }

    /**
     * The cell a fragment laid at a pixel fills: the one there if it is empty, or else the empty one whose middle is nearest.
     *
     * @return the cell, or -1 once every cell is filled
     */
    public int cellFor(int u, int v, BitSet filled)
    {
        int here = cellAt(u, v);
        if (!filled.get(here))
            return here;
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int cell = 0; cell < pieces; cell++)
        {
            if (filled.get(cell))
                continue;
            double du = centreU[cell] - (u + 0.5);
            double dv = centreV[cell] - (v + 0.5);
            double distance = du * du + dv * dv;
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = cell;
            }
        }
        return best;
    }

    /** Which of the carving's blocks the cell covers part of, as bits indexed by {@code row * blocksWide + column}, rows from the top. */
    public long blocksOf(int cell)
    {
        return blocks[cell];
    }
}
