package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.Collection;
import java.util.Set;
import java.util.function.LongPredicate;
import java.util.Arrays;

/**
 * A cell as it is seen from beyond the loaded land: its masses as voxels of 4, 8 or 16 blocks, the faces between mass and
 * air merged into rectangles, each carrying how much of it the halls' light covers. Whatever reaches the world's top or
 * bottom carries on past it, so piers rise out of sight and fall into the abyss.
 * <p>
 * A fine voxel stands where at least a quarter of its blocks are opaque, so walls, decks and plates keep their place
 * while rods and bits too thin to see from afar are left out; a coarser voxel stands where an eighth of its fine ones do,
 * so a wall never thins to nothing between two of them.
 */
public final class HorizonForm
{
    /** The finest voxel, in blocks. Coarser forms are drawn from it. */
    public static final int FINE = 4;
    public static final int COARSEST = 16;
    /** How far the frame runs on past the world's top and bottom. */
    public static final int EXTENT = 4096;
    /** Light is kept in this many steps over a face, a step its root share, so a thin line keeps a little light at a distance. */
    public static final int GLOW_LEVELS = 7;
    /** Ints a quad takes in {@link Form#quads}: face, the two corners, light step. */
    public static final int STRIDE = 8;

    /** How much of a face each lit material lights, beside the area it covers: a strip only along its filament, glyphs and grooves by their strokes. */
    private static final float LIGHT_SHARE = 0.15F;
    private static final float GLYPH_SHARE = 0.18F;
    private static final float CARVED_SHARE = 0.08F;
    private static final float SOCKET_SHARE = 0.3F;
    /** Opaque blocks of 64 a fine voxel needs to stand. */
    private static final int FINE_NEEDED = 16;
    /** At the coarser voxels, the share of a voxel's fine voxels that must stand for it to stand. */
    private static final int COARSE_SHARE = 8;
    private static final int CHUNK = 16;

    private static final boolean[] OPAQUE = new boolean[PalatineMaterial.values().length];
    private static final float[] SHARE = new float[PalatineMaterial.values().length];

    static
    {
        for (var material : PalatineMaterial.values())
        {
            OPAQUE[material.ordinal()] = material.isOpaque();
            SHARE[material.ordinal()] = switch (material)
            {
                case LIGHT -> LIGHT_SHARE;
                case GLYPH, SCRIPT -> GLYPH_SHARE;
                case CARVED -> CARVED_SHARE;
                case SOCKET -> SOCKET_SHARE;
                default -> 0;
            };
        }
    }

    // Faces in Direction order: down, up, north, south, west, east
    private static final int[] AXIS = { 1, 1, 2, 2, 0, 0 };
    private static final int[] SIGN = { -1, 1, -1, 1, -1, 1 };

    /**
     * The quads of a cell's form, {@link #STRIDE} ints each: the face in Direction order, then the lowest and highest corner
     * in blocks from the cell's lowest corner, x and z from {@link NodePos#minX}, {@link NodePos#minZ}, y as in the world,
     * equal along the face's axis, then the light step from 0 to {@link #GLOW_LEVELS}.
     */
    public record Form(NodePos node, int scale, int[] quads)
    {
        public int quadCount()
        {
            return quads.length / STRIDE;
        }
    }

    /**
     * A cell painted block by block: which fine voxels stand, and every face of a lit block that air or glass leaves
     * showing, packed by {@link #litFace} with the share of light it gives.
     */
    record Painted(Grid fine, IntArrayList litFaces, FloatArrayList shares)
    {
    }

    private HorizonForm()
    {
    }

    public static Form form(long key, NodePos node, int scale)
    {
        return form(VolumePlan.cell(key, node), scale);
    }

    public static Form form(CellPlan plan, int scale)
    {
        if (scale < FINE || scale > COARSEST || Integer.bitCount(scale) != 1)
            throw new IllegalArgumentException("No horizon form at a scale of " + scale);
        var painted = paint(plan);
        var grid = scale == FINE ? painted.fine() : painted.fine().coarsen(scale / FINE);
        var glow = glow(grid, painted);
        var quads = new IntArrayList();
        mesh(grid, glow, quads);
        extend(grid, glow, true, quads);
        extend(grid, glow, false, quads);
        return new Form(plan.node, scale, quads.toIntArray());
    }

    /** Which voxels stand, at a scale, for a cell. */
    static final class Grid
    {
        final int scale;
        final int sizeX;
        final int sizeY;
        final int sizeZ;
        final byte[] solid;

        Grid(int scale)
        {
            this.scale = scale;
            sizeX = Palatine.PITCH / scale;
            sizeY = Palatine.HEIGHT / scale;
            sizeZ = Palatine.PITCH / scale;
            solid = new byte[sizeX * sizeY * sizeZ];
        }

        int index(int x, int y, int z)
        {
            return (y * sizeZ + z) * sizeX + x;
        }

        boolean inside(int x, int y, int z)
        {
            return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
        }

        boolean solid(int x, int y, int z)
        {
            return inside(x, y, z) && solid[index(x, y, z)] != 0;
        }

        void set(int x0, int y0, int z0, int x1, int y1, int z1, byte value)
        {
            x0 = Math.max(x0, 0);
            y0 = Math.max(y0, 0);
            z0 = Math.max(z0, 0);
            x1 = Math.min(x1, sizeX - 1);
            y1 = Math.min(y1, sizeY - 1);
            z1 = Math.min(z1, sizeZ - 1);
            if (x0 > x1)
                return;
            for (int y = y0; y <= y1; y++)
            {
                for (int z = z0; z <= z1; z++)
                {
                    int row = index(0, y, z);
                    Arrays.fill(solid, row + x0, row + x1 + 1, value);
                }
            }
        }

        /** Each voxel of factor³ fine ones stands where enough of them do. */
        Grid coarsen(int factor)
        {
            var coarse = new Grid(scale * factor);
            int needed = Math.max(1, factor * factor * factor / COARSE_SHARE);
            for (int y = 0; y < coarse.sizeY; y++)
            {
                for (int z = 0; z < coarse.sizeZ; z++)
                {
                    for (int x = 0; x < coarse.sizeX; x++)
                    {
                        int count = 0;
                        for (int fy = y * factor; fy < (y + 1) * factor; fy++)
                        {
                            for (int fz = z * factor; fz < (z + 1) * factor; fz++)
                            {
                                int row = index(0, fy, fz);
                                for (int fx = x * factor; fx < (x + 1) * factor; fx++)
                                    count += solid[row + fx];
                            }
                        }
                        if (count >= needed)
                            coarse.solid[coarse.index(x, y, z)] = 1;
                    }
                }
            }
            return coarse;
        }

        boolean exposed(int x, int y, int z, int face)
        {
            if (!solid(x, y, z))
                return false;
            int nx = x, ny = y, nz = z;
            switch (AXIS[face])
            {
                case 0 -> nx += SIGN[face];
                case 1 -> ny += SIGN[face];
                default -> nz += SIGN[face];
            }
            // Past the cell's sides the neighbour cell carries on, and past the world's top and bottom the frame does
            return inside(nx, ny, nz) && !solid(nx, ny, nz);
        }
    }

    static int litFace(int x, int y, int z, int face)
    {
        return x | z << 9 | y << 18 | face << 28;
    }

    /** The machines' sites the server says are mended, on the client. */
    private static volatile LongPredicate mended = id -> false;

    public static void mended(Collection<Long> ids)
    {
        var known = Set.copyOf(ids);
        mended = known::contains;
    }

    /** Paints the cell a chunk at a time as the chunk writer does, counting each fine voxel's opaque blocks and finding the lit faces. */
    static Painted paint(CellPlan plan)
    {
        var node = plan.node;
        var fine = new Grid(FINE);
        var litFaces = new IntArrayList();
        var shares = new FloatArrayList();
        byte[] column = new byte[CHUNK * CHUNK * Palatine.HEIGHT];
        int across = CHUNK / FINE;
        int[] counts = new int[across * across * fine.sizeY];
        for (int chunkZ = 0; chunkZ < Palatine.CHUNKS_PER_CELL; chunkZ++)
        {
            for (int chunkX = 0; chunkX < Palatine.CHUNKS_PER_CELL; chunkX++)
            {
                int blockX = node.minX() + chunkX * CHUNK;
                int blockZ = node.minZ() + chunkZ * CHUNK;
                plan.paintChunk(blockX, blockZ, column, mended);
                Arrays.fill(counts, 0);
                for (int y = 0; y < Palatine.HEIGHT; y++)
                {
                    int countRow = (y / FINE) * across * across;
                    for (int z = 0; z < CHUNK; z++)
                    {
                        int row = (y * CHUNK + z) * CHUNK;
                        int countZ = countRow + (z / FINE) * across;
                        for (int x = 0; x < CHUNK; x++)
                        {
                            int material = column[row + x];
                            if (OPAQUE[material])
                                counts[countZ + x / FINE]++;
                            float share = SHARE[material];
                            if (share > 0)
                                findLitFaces(plan, column, x, y, z, blockX, blockZ, share, litFaces, shares, mended);
                        }
                    }
                }
                for (int vy = 0; vy < fine.sizeY; vy++)
                {
                    for (int vz = 0; vz < across; vz++)
                    {
                        for (int vx = 0; vx < across; vx++)
                        {
                            if (counts[(vy * across + vz) * across + vx] >= FINE_NEEDED)
                                fine.solid[fine.index(chunkX * across + vx, vy, chunkZ * across + vz)] = 1;
                        }
                    }
                }
            }
        }
        return new Painted(fine, litFaces, shares);
    }

    private static void findLitFaces(CellPlan plan, byte[] column, int x, int y, int z, int blockX, int blockZ, float share, IntArrayList litFaces, FloatArrayList shares, LongPredicate mended)
    {
        var node = plan.node;
        for (int face = 0; face < 6; face++)
        {
            int nx = x + (AXIS[face] == 0 ? SIGN[face] : 0);
            int ny = y + (AXIS[face] == 1 ? SIGN[face] : 0);
            int nz = z + (AXIS[face] == 2 ? SIGN[face] : 0);
            if (ny < 0 || ny >= Palatine.HEIGHT)
                continue;
            boolean opaque;
            if (nx >= 0 && nx < CHUNK && nz >= 0 && nz < CHUNK)
                opaque = OPAQUE[column[(ny * CHUNK + nz) * CHUNK + nx]];
            else
            {
                int wx = blockX + nx;
                int wz = blockZ + nz;
                if (wx < node.minX() || wx > node.maxX() || wz < node.minZ() || wz > node.maxZ())
                    continue;
                opaque = plan.materialAt(wx, ny + Palatine.MIN_Y, wz, mended).isOpaque();
            }
            if (!opaque)
            {
                litFaces.add(litFace(blockX - node.minX() + x, y, blockZ - node.minZ() + z, face));
                shares.add(share);
            }
        }
    }

    /** Light over each voxel face, keyed by voxel index times six plus the face, as a share of the face. */
    static Int2FloatOpenHashMap glow(Grid grid, Painted painted)
    {
        var glow = new Int2FloatOpenHashMap();
        int s = grid.scale;
        float area = s * (float) s;
        var faces = painted.litFaces();
        for (int i = 0; i < faces.size(); i++)
        {
            int packed = faces.getInt(i);
            int x = (packed & 511) / s;
            int z = (packed >>> 9 & 511) / s;
            int y = (packed >>> 18 & 1023) / s;
            int face = packed >>> 28;
            glow.addTo(grid.index(x, y, z) * 6 + face, painted.shares().getFloat(i) / area);
        }
        return glow;
    }

    static int level(float glow)
    {
        if (glow <= 0)
            return 0;
        return Math.clamp((int) Math.ceil(Math.sqrt(Math.min(1, glow)) * GLOW_LEVELS), 1, GLOW_LEVELS);
    }

    private static int levelAt(Grid grid, Int2FloatOpenHashMap glow, int x, int y, int z, int face)
    {
        return level(glow.get(grid.index(x, y, z) * 6 + face));
    }

    /** Every exposed voxel face, merged into rectangles of one light step a layer at a time. */
    private static void mesh(Grid grid, Int2FloatOpenHashMap glow, IntArrayList quads)
    {
        int[] size = { grid.sizeX, grid.sizeY, grid.sizeZ };
        for (int f = 0; f < 6; f++)
        {
            int face = f;
            int axis = AXIS[face];
            int u = axis == 0 ? 1 : 0;
            int v = axis == 2 ? 1 : 2;
            int[] mask = new int[size[u] * size[v]];
            int[] at = new int[3];
            for (int layer = 0; layer < size[axis]; layer++)
            {
                at[axis] = layer;
                boolean any = false;
                for (int b = 0; b < size[v]; b++)
                {
                    for (int a = 0; a < size[u]; a++)
                    {
                        at[u] = a;
                        at[v] = b;
                        int code = grid.exposed(at[0], at[1], at[2], face) ? 1 + levelAt(grid, glow, at[0], at[1], at[2], face) : 0;
                        mask[b * size[u] + a] = code;
                        any |= code != 0;
                    }
                }
                if (!any)
                    continue;
                int plane = (SIGN[face] > 0 ? layer + 1 : layer) * grid.scale;
                greedy(mask, size[u], size[v], (a0, b0, a1, b1, code) ->
                {
                    int[] low = new int[3];
                    int[] high = new int[3];
                    low[axis] = high[axis] = plane;
                    low[u] = a0 * grid.scale;
                    high[u] = a1 * grid.scale;
                    low[v] = b0 * grid.scale;
                    high[v] = b1 * grid.scale;
                    emit(quads, face, low[0], low[1] + Palatine.MIN_Y, low[2], high[0], high[1] + Palatine.MIN_Y, high[2], code - 1);
                });
            }
        }
    }

    /**
     * The masses standing in the top or bottom layer carry on past the world for {@link #EXTENT} blocks: their sides,
     * lit as the layer's own sides are, with no end.
     */
    private static void extend(Grid grid, Int2FloatOpenHashMap glow, boolean up, IntArrayList quads)
    {
        int layer = up ? grid.sizeY - 1 : 0;
        int y0 = up ? Palatine.MAX_Y + 1 : Palatine.MIN_Y - EXTENT;
        int y1 = up ? Palatine.MAX_Y + 1 + EXTENT : Palatine.MIN_Y;
        for (int face = 2; face < 6; face++)
        {
            int axis = AXIS[face];
            // Rows run across the face's axis: along x for north and south, along z for west and east
            int rows = axis == 2 ? grid.sizeZ : grid.sizeX;
            int along = axis == 2 ? grid.sizeX : grid.sizeZ;
            for (int row = 0; row < rows; row++)
            {
                int start = -1;
                int startCode = 0;
                for (int i = 0; i <= along; i++)
                {
                    int code = 0;
                    if (i < along)
                    {
                        int x = axis == 2 ? i : row;
                        int z = axis == 2 ? row : i;
                        if (grid.exposed(x, layer, z, face))
                            code = 1 + levelAt(grid, glow, x, layer, z, face);
                    }
                    if (code == startCode && start >= 0)
                        continue;
                    if (start >= 0)
                    {
                        int plane = (SIGN[face] > 0 ? row + 1 : row) * grid.scale;
                        int a0 = start * grid.scale;
                        int a1 = i * grid.scale;
                        if (axis == 2)
                            emit(quads, face, a0, y0, plane, a1, y1, plane, startCode - 1);
                        else
                            emit(quads, face, plane, y0, a0, plane, y1, a1, startCode - 1);
                    }
                    start = code != 0 ? i : -1;
                    startCode = code;
                }
            }
        }
    }

    private static void emit(IntArrayList quads, int face, int x0, int y0, int z0, int x1, int y1, int z1, int level)
    {
        quads.add(face);
        quads.add(x0);
        quads.add(y0);
        quads.add(z0);
        quads.add(x1);
        quads.add(y1);
        quads.add(z1);
        quads.add(level);
    }

    private interface RectSink
    {
        /** A rectangle from (a0, b0) to (a1, b1), the high corner exclusive. */
        void accept(int a0, int b0, int a1, int b1, int code);
    }

    /** Merges equal non-zero cells of a mask into rectangles, widest first along a, clearing the mask. */
    private static void greedy(int[] mask, int width, int height, RectSink sink)
    {
        for (int b = 0; b < height; b++)
        {
            for (int a = 0; a < width; )
            {
                int code = mask[b * width + a];
                if (code == 0)
                {
                    a++;
                    continue;
                }
                int a1 = a + 1;
                while (a1 < width && mask[b * width + a1] == code)
                    a1++;
                int b1 = b + 1;
                rows:
                while (b1 < height)
                {
                    for (int i = a; i < a1; i++)
                    {
                        if (mask[b1 * width + i] != code)
                            break rows;
                    }
                    b1++;
                }
                for (int j = b; j < b1; j++)
                    Arrays.fill(mask, j * width + a, j * width + a1, 0);
                sink.accept(a, b, a1, b1, code);
                a = a1;
            }
        }
    }
}
