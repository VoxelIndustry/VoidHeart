package net.voxelindustry.voidheart.client.render.conquest.last;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.stream.IntStream;

/** The outer faces of a grid, none wider than a block, lit as the game lights its own: each corner by the four half blocks that meet before it. */
final class HallMesh
{
    /**
     * A vertex: its place; the light of the middle, left and right windows and of the opening; then what it is of, the way it faces, how many half blocks
     * across and down its block's picture it lies, and how open it is.
     */
    static final int INTS = 5, PER_QUAD = INTS * 4;

    private static final int BLOCK = 2;
    /** West, east, down, up, north, south: normal axis, its sign, then the axes u and v whose cross product is the normal. */
    private static final int[][] FACES = { { 0, -1, 2, 1 }, { 0, 1, 1, 2 }, { 1, -1, 0, 2 }, { 1, 1, 2, 0 }, { 2, -1, 1, 0 }, { 2, 1, 0, 1 } };

    private final HallGrid                       grid;
    private final HallLight                      light;
    private final IntArrayList                   out = new IntArrayList();
    private final Long2ObjectOpenHashMap<float[]> lit = new Long2ObjectOpenHashMap<>();

    private HallMesh(HallGrid grid, HallLight light)
    {
        this.grid = grid;
        this.light = light;
    }

    static int[] of(HallGrid grid)
    {
        var light = new HallLight(grid);
        var parts = IntStream.range(0, grid.deep / BLOCK).parallel().mapToObj(row -> new HallMesh(grid, light).row(grid.lowZ + row * BLOCK)).toList();
        var all = new IntArrayList(parts.stream().mapToInt(IntArrayList::size).sum());
        parts.forEach(all::addAll);
        return all.toIntArray();
    }

    /** One quad standing across the hall. */
    static int[] sheet(double x0, double y0, double x1, double y1, double z)
    {
        var out = new int[PER_QUAD];
        for (int corner = 0; corner < 4; corner++)
        {
            out[corner * INTS] = Float.floatToRawIntBits((float) (corner == 1 || corner == 2 ? x1 : x0));
            out[corner * INTS + 1] = Float.floatToRawIntBits((float) (corner >= 2 ? y1 : y0));
            out[corner * INTS + 2] = Float.floatToRawIntBits((float) z);
        }
        return out;
    }

    private IntArrayList row(int z)
    {
        for (int y = grid.lowY; y < grid.lowY + grid.tall; y += BLOCK)
            for (int x = grid.lowX; x < grid.lowX + grid.wide; x += BLOCK)
                for (int face = 0; face < FACES.length; face++)
                    for (int layer = 0; layer < BLOCK; layer++)
                        block(new int[] { x, y, z }, face, layer);
        return out;
    }

    /** One way a block faces, in one piece where all four of its half blocks are alike. */
    private void block(int[] low, int face, int layer)
    {
        var side = FACES[face];
        var at = low.clone();
        at[side[0]] += layer;
        var shown = new int[BLOCK * BLOCK];
        for (int half = 0; half < shown.length; half++)
        {
            at[side[2]] = low[side[2]] + (half & 1);
            at[side[3]] = low[side[3]] + (half >> 1);
            shown[half] = bare(at, side) ? grid.mark(at[0], at[1], at[2]) : HallGrid.NOTHING;
        }
        boolean whole = shown[0] != HallGrid.NOTHING && shown[0] == shown[1] && shown[0] == shown[2] && shown[0] == shown[3];
        for (int half = 0; half < (whole ? 1 : shown.length); half++)
            if (shown[half] != HallGrid.NOTHING)
            {
                at[side[2]] = low[side[2]] + (half & 1);
                at[side[3]] = low[side[3]] + (half >> 1);
                quad(at, face, whole ? BLOCK : 1, shown[half]);
            }
    }

    private boolean bare(int[] at, int[] side)
    {
        var before = at.clone();
        before[side[0]] += side[1];
        return grid.filled(at[0], at[1], at[2]) && !grid.filled(before[0], before[1], before[2]);
    }

    private void quad(int[] low, int face, int size, int mark)
    {
        var side = FACES[face];
        for (int corner = 0; corner < 4; corner++)
        {
            var at = low.clone();
            at[side[0]] += side[1] > 0 ? 1 : 0;
            at[side[2]] += corner == 1 || corner == 2 ? size : 0;
            at[side[3]] += corner >= 2 ? size : 0;
            var falls = corner(low[side[0]] + side[1], at, face);
            for (int axis : at)
                out.add(Float.floatToRawIntBits(axis));
            out.add(dim(falls[0]) | dim(falls[1]) << 8 | dim(falls[2]) << 16 | dim(falls[3]) << 24);
            int across = side[0] == 0 ? 2 : 0, down = side[0] == 1 ? 2 : 1;
            int u = at[across] - Math.floorDiv(low[across], BLOCK) * BLOCK, v = at[down] - Math.floorDiv(low[down], BLOCK) * BLOCK;
            out.add(mark | face << 8 | (u | (down == 1 ? BLOCK - v : v) << 4) << 16 | part(falls[4]) << 24);
        }
    }

    /** The mean of what falls on the four half blocks round a corner, what is filled there taking none. */
    private float[] corner(int before, int[] at, int face)
    {
        var side = FACES[face];
        var mean = new float[HallLight.KINDS];
        var cell = new int[3];
        cell[side[0]] = before;
        for (int round = 0; round < 4; round++)
        {
            cell[side[2]] = at[side[2]] - (round & 1);
            cell[side[3]] = at[side[3]] - (round >> 1);
            if (grid.filled(cell[0], cell[1], cell[2]))
                continue;
            long key = (long) (cell[0] + 64) | (long) (cell[1] + 64) << 16 | (long) (cell[2] + 64) << 32 | (long) face << 48;
            var falls = lit.computeIfAbsent(key, _ -> light.at(cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5,
                    side[0] == 0 ? side[1] : 0, side[0] == 1 ? side[1] : 0, side[0] == 2 ? side[1] : 0));
            for (int kind = 0; kind < mean.length; kind++)
                mean[kind] += falls[kind] / 4;
        }
        return mean;
    }

    /** Told by its root, which keeps what is nearly dark from stepping. */
    private static int dim(float light)
    {
        return part((float) Math.sqrt(Math.max(0, light)));
    }

    private static int part(float share)
    {
        return Math.round(Math.clamp(share, 0, 1) * 255);
    }
}
