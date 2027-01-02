package net.voxelindustry.voidheart.client.render.conquest;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jspecify.annotations.Nullable;

/** A box of coloured voxels, a world in small, and the mesh of its outer faces with its own sun baked into them. */
final class Voxels
{
    /** What the shader has each voxel do as the war goes on; the order is known to {@code war_land.fsh} and {@code adrift_land.fsh}. */
    enum Stuff
    {
        GROUND, WATER, LAVA, LEAF, BUILT, WINDOW, STONE, PORTAL, CLOUD;

        boolean glows()
        {
            return this == WINDOW || this == PORTAL || this == LAVA;
        }
    }

    static final int INTS_PER_QUAD = 8;

    /** Down, up, north, south, west, east: normal axis, its sign, then the axes u and v whose cross product is the normal. */
    private static final int[][] FACES = {
            { 1, -1, 0, 2 },
            { 1, 1, 2, 0 },
            { 2, -1, 1, 0 },
            { 2, 1, 0, 1 },
            { 0, -1, 2, 1 },
            { 0, 1, 1, 2 } };

    static final double[] SUN         = { -0.58, 0.65, 0.48 };
    private static final double[] SHADE   = { 0.45, 1, 0.66, 0.88, 0.8, 0.6 };
    private static final double SHADOW    = 0.66;
    private static final double CORNER    = 0.13;
    private static final double SUN_STEP  = 0.8;
    private static final int    SUN_STEPS = 40;

    final int           span;
    final int           tall;
    private final int[] colours;

    Voxels(int span, int tall)
    {
        this.span = span;
        this.tall = tall;
        this.colours = new int[span * span * tall];
    }

    void set(int x, int y, int z, int rgb, Stuff stuff)
    {
        if (inside(x, y, z))
            colours[index(x, y, z)] = stuff.ordinal() + 1 << 24 | rgb & 0xFFFFFF;
    }

    void box(int x, int y, int z, int wide, int high, int deep, int rgb, Stuff stuff)
    {
        for (int atX = x; atX < x + wide; atX++)
            for (int atY = y; atY < y + high; atY++)
                for (int atZ = z; atZ < z + deep; atZ++)
                    set(atX, atY, atZ, rgb, stuff);
    }

    int rgb(int x, int y, int z)
    {
        return colours[index(x, y, z)] & 0xFFFFFF;
    }

    /** Null where nothing is. */
    @Nullable Stuff stuff(int x, int y, int z)
    {
        return filled(x, y, z) ? Stuff.values()[(colours[index(x, y, z)] >>> 24) - 1] : null;
    }

    boolean filled(int x, int y, int z)
    {
        return inside(x, y, z) && colours[index(x, y, z)] != 0;
    }

    private boolean inside(int x, int y, int z)
    {
        return x >= 0 && y >= 0 && z >= 0 && x < span && y < tall && z < span;
    }

    private int index(int x, int y, int z)
    {
        return (y * span + z) * span + x;
    }

    /** Two ints a vertex: x, y, z and the face with the stuff over its three lowest bits, then red, green, blue and light. */
    int[] mesh()
    {
        var out = new IntArrayList();
        for (int y = 0; y < tall; y++)
            for (int z = 0; z < span; z++)
                for (int x = 0; x < span; x++)
                    if (colours[index(x, y, z)] != 0)
                        for (int face = y == 0 ? 1 : 0; face < FACES.length; face++)
                            face(out, new int[] { x, y, z }, face);
        return out.toIntArray();
    }

    private void face(IntArrayList out, int[] at, int face)
    {
        var side = FACES[face];
        var beyond = at.clone();
        beyond[side[0]] += side[1];
        if (filled(beyond[0], beyond[1], beyond[2]))
            return;
        int voxel = colours[index(at[0], at[1], at[2])];
        var stuff = Stuff.values()[(voxel >>> 24) - 1];
        double light = stuff.glows() ? 1 : SHADE[face] * (facesSun(side) && shadowed(beyond) ? SHADOW : 1);
        int rgb = voxel >> 16 & 0xFF | voxel & 0xFF00 | (voxel & 0xFF) << 16;
        for (int corner = 0; corner < 4; corner++)
        {
            int u = corner == 1 || corner == 2 ? 1 : 0;
            int v = corner >= 2 ? 1 : 0;
            var vertex = at.clone();
            vertex[side[0]] += side[1] > 0 ? 1 : 0;
            vertex[side[2]] += u;
            vertex[side[3]] += v;
            double shown = stuff.glows() ? light : light * (1 - CORNER * crowding(beyond, side[2], side[3], u * 2 - 1, v * 2 - 1));
            out.add(vertex[0] | vertex[1] << 8 | vertex[2] << 16 | (face | stuff.ordinal() << 3) << 24);
            out.add(rgb | (int) Math.round(shown * 255) << 24);
        }
    }

    private static boolean facesSun(int[] side)
    {
        return SUN[side[0]] * side[1] > 0;
    }

    private int crowding(int[] beyond, int uAxis, int vAxis, int u, int v)
    {
        var beside = beyond.clone();
        beside[uAxis] += u;
        boolean first = filled(beside[0], beside[1], beside[2]);
        beside[vAxis] += v;
        boolean across = filled(beside[0], beside[1], beside[2]);
        beside[uAxis] -= u;
        boolean second = filled(beside[0], beside[1], beside[2]);
        return first && second ? 3 : (first ? 1 : 0) + (second ? 1 : 0) + (across ? 1 : 0);
    }

    private boolean shadowed(int[] from)
    {
        double x = from[0] + 0.5;
        double y = from[1] + 0.5;
        double z = from[2] + 0.5;
        for (int step = 0; step < SUN_STEPS && y < tall; step++)
        {
            x += SUN[0] * SUN_STEP;
            y += SUN[1] * SUN_STEP;
            z += SUN[2] * SUN_STEP;
            if (filled((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)))
                return true;
        }
        return false;
    }
}
