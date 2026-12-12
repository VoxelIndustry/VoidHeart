package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The drifts of gold the Almoner's hall fills with as its runes break: heaps scattered over its open floor, apart enough that bare stone always wanders
 * between them. More heaps start at its first runes, and each spreads wider and heaps deeper at every rune until it is as wide as it grows. The dais and
 * the raised slabs stay bare.
 */
public final class AlmonerDrifts
{
    /** How far apart the hearts of two heaps lie at the least, and how wide a heap grows, so two never meet. */
    public static final double SPACING = 7;
    public static final double WIDEST  = 3;
    /** How wide a heap is at the rune it starts at, and how much wider at each rune after. */
    public static final double FIRST   = 1.2;
    public static final double GROW    = 0.45;
    /** By which rune every heap has started. */
    public static final int    STARTS  = 6;
    /** How deep a heap lies at the most, in layers, and how far in from its edge each layer deeper begins. */
    public static final int    DEPTHS  = 3;
    public static final double LAYER   = 1;
    /** How much a cell's own noise roughens a heap's edge, in blocks. */
    public static final double RAGGED  = 0.7;

    /** A heap's heart, and the rune it starts at. */
    public record Heap(double x, double z, int from)
    {
    }

    /** One cell of drift as it lies: where, and how deep. */
    public record Cell(int x, int z, int depth)
    {
    }

    private AlmonerDrifts()
    {
    }

    /** Where the heaps of a hall's open floor lie, and when each starts: scattered over its floor at random, apart. */
    public static List<Heap> heaps(List<int[]> floor, long seed)
    {
        var random = new Random(seed);
        var cells = new ArrayList<>(floor);
        Collections.shuffle(cells, random);
        var hearts = new ArrayList<double[]>();
        for (int[] cell : cells)
        {
            double x = cell[0] + 0.5, z = cell[1] + 0.5;
            if (hearts.stream().allMatch(heart -> Math.hypot(heart[0] - x, heart[1] - z) >= SPACING))
                hearts.add(new double[] { x, z });
        }
        var heaps = new ArrayList<Heap>(hearts.size());
        for (int i = 0; i < hearts.size(); i++)
            heaps.add(new Heap(hearts.get(i)[0], hearts.get(i)[1], 1 + i * STARTS / Math.max(1, hearts.size())));
        return heaps;
    }

    /** How wide a heap is with that many runes broken, 0 before it starts. */
    public static double radius(Heap heap, int broken)
    {
        if (broken < heap.from())
            return 0;
        return Math.min(WIDEST, FIRST + GROW * (broken - heap.from()));
    }

    /** How deep the drift lies on a cell with that many runes broken, in layers, or 0 for bare stone. */
    public static int depth(List<Heap> heaps, int x, int z, int broken, long seed)
    {
        double ragged = RAGGED * own(x, z, seed);
        int deepest = 0;
        for (var heap : heaps)
        {
            double radius = radius(heap, broken);
            if (radius <= 0)
                continue;
            double inside = radius - Math.hypot(x + 0.5 - heap.x(), z + 0.5 - heap.z()) - ragged;
            if (inside < 0)
                continue;
            deepest = Math.max(deepest, Math.min(DEPTHS, 1 + (int) (inside / LAYER)));
        }
        return deepest;
    }

    /** Every cell of drift on a hall's open floor with that many runes broken, the hearts of the heaps first, out to their edges. */
    public static List<Cell> lying(List<int[]> floor, List<Heap> heaps, int broken, long seed)
    {
        var cells = new ArrayList<Cell>();
        for (int[] cell : floor)
        {
            int depth = depth(heaps, cell[0], cell[1], broken, seed);
            if (depth > 0)
                cells.add(new Cell(cell[0], cell[1], depth));
        }
        cells.sort(Comparator.comparingInt(Cell::depth).reversed().thenComparingDouble(cell -> nearest(heaps, cell)));
        return cells;
    }

    private static double nearest(List<Heap> heaps, Cell cell)
    {
        double nearest = Double.MAX_VALUE;
        for (var heap : heaps)
            nearest = Math.min(nearest, Math.hypot(cell.x() + 0.5 - heap.x(), cell.z() + 0.5 - heap.z()));
        return nearest;
    }

    private static double own(int x, int z, long seed)
    {
        long hash = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        hash = (hash ^ (hash >>> 31)) * 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 29;
        return (hash >>> 11) / (double) (1L << 53);
    }
}
