package net.voxelindustry.voidheart.client.render.conquest.portal;

import org.jspecify.annotations.Nullable;

/**
 * The blocks of a landing near its portal. Its places are told from the middle of the opening's sill: x to the right as one looks in, y up, and z out toward
 * whoever looks, so that all of the landing lies below 0. Lights them as well, by one sun and by what stands round each corner.
 */
final class FarGrid
{
    static final int SIDE = 64, FAR = 104, LOW = -12, HIGH = 60;

    /** The way to the sun, over the left shoulder of whoever looks in, so that what they see is lit. */
    static final float SUN_X = -0.47F, SUN_Y = 0.71F, SUN_Z = 0.52F;

    private static final float   SHADED = 0.6F, TOP = 1, FRONT = 0.86F, FLANK = 0.7F, UNDER = 0.55F;
    private static final float[] CROWDED = { 1, 0.84F, 0.7F, 0.56F };
    private static final int     SUN_STEPS = 34;
    /** The widest an opening is to either side of its middle, past which nothing's outer flank is ever seen. */
    static final int             OPENS = 8;
    private static final int     BENDS_FINE = 32;

    private final byte[] cells = new byte[SIDE * 2 * FAR * (HIGH - LOW)];

    private static int index(int x, int y, int z)
    {
        return ((-1 - z) * (HIGH - LOW) + y - LOW) * SIDE * 2 + x + SIDE;
    }

    static boolean holds(int x, int y, int z)
    {
        return x >= -SIDE && x < SIDE && z < 0 && z >= -FAR && y >= LOW && y < HIGH;
    }

    void set(int x, int y, int z, @Nullable FarStuff stuff)
    {
        if (holds(x, y, z))
            cells[index(x, y, z)] = stuff == null ? 0 : stuff.cell();
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, @Nullable FarStuff stuff)
    {
        for (int z = z0; z <= z1; z++)
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++)
                    set(x, y, z, stuff);
    }

    @Nullable FarStuff at(int x, int y, int z)
    {
        byte cell = holds(x, y, z) ? cells[index(x, y, z)] : 0;
        return cell == 0 ? null : FarStuff.of(cell);
    }

    boolean empty(int x, int y, int z)
    {
        return !holds(x, y, z) || cells[index(x, y, z)] == 0;
    }

    /** Whether nothing stands between two places. */
    boolean sees(double fromX, double fromY, double fromZ, double toX, double toY, double toZ)
    {
        double far = Math.sqrt((toX - fromX) * (toX - fromX) + (toY - fromY) * (toY - fromY) + (toZ - fromZ) * (toZ - fromZ));
        for (double along = 0; along < far; along += 0.25)
        {
            double share = along / far;
            if (!empty((int) Math.floor(fromX + (toX - fromX) * share), (int) Math.floor(fromY + (toY - fromY) * share), (int) Math.floor(fromZ + (toZ - fromZ) * share)))
                return false;
        }
        return true;
    }

    /**
     * Every face of it that can be seen through the opening, the nearest first.
     *
     * @param bends whether it is to fold up, when a long face cuts across the curve and leaves cracks beside shorter ones
     */
    void mesh(FarMesh mesh, boolean bends)
    {
        for (int z = -1; z >= -FAR; z--)
            for (int y = LOW + 1; y < HIGH; y++)
                for (int x = -SIDE; x < SIDE; x++)
                {
                    var stuff = at(x, y, z);
                    if (stuff == null)
                        continue;
                    if (empty(x, y + 1, z))
                        x = level(mesh, x, y, z, stuff, !bends ? SIDE * 2 : Math.max(Math.abs(x), -z) < BENDS_FINE ? 1 : 2) - 1;
                }
        for (int z = -1; z >= -FAR; z--)
            for (int y = LOW + 1; y < HIGH; y++)
                for (int x = -SIDE; x < SIDE; x++)
                {
                    var stuff = at(x, y, z);
                    if (stuff == null)
                        continue;
                    if (z < -1 && empty(x, y, z + 1))
                        face(mesh, stuff, new int[] { x, y, z }, new int[] { 0, 0, 1 }, FarMesh.TOWARD, FRONT);
                    if (x < OPENS && empty(x + 1, y, z))
                        face(mesh, stuff, new int[] { x, y, z }, new int[] { 1, 0, 0 }, FarMesh.ACROSS, FLANK);
                    if (x >= -OPENS && empty(x - 1, y, z))
                        face(mesh, stuff, new int[] { x, y, z }, new int[] { -1, 0, 0 }, FarMesh.ACROSS, FLANK);
                    if (y > 1 && empty(x, y - 1, z))
                        face(mesh, stuff, new int[] { x, y, z }, new int[] { 0, -1, 0 }, FarMesh.LEVEL, UNDER);
                }
    }

    /** Lays tops lit alike side by side as one, and gives how far along it came. */
    private int level(FarMesh mesh, int x, int y, int z, FarStuff stuff, int most)
    {
        float[] light = topLight(x, y, z);
        int end = x + 1;
        if (even(light))
            while (end < SIDE && Math.floorMod(end, most) != 0 && at(end, y, z) == stuff && empty(end, y + 1, z) && java.util.Arrays.equals(topLight(end, y, z), light))
                end++;
        mesh.quad(new float[] { x, y + 1, z + 1, end, y + 1, z + 1, end, y + 1, z, x, y + 1, z }, light, stuff, FarMesh.LEVEL, false, new float[4]);
        return end;
    }

    private static boolean even(float[] light)
    {
        return light[0] == light[1] && light[1] == light[2] && light[2] == light[3];
    }

    private float[] topLight(int x, int y, int z)
    {
        float sun = TOP * (lit(x + 0.5F, y + 1.05F, z + 0.5F) ? 1 : SHADED);
        return new float[] { sun * corner(x, y + 1, z, -1, 0, 0, 0, 0, 1), sun * corner(x, y + 1, z, 1, 0, 0, 0, 0, 1),
                sun * corner(x, y + 1, z, 1, 0, 0, 0, 0, -1), sun * corner(x, y + 1, z, -1, 0, 0, 0, 0, -1) };
    }

    private void face(FarMesh mesh, FarStuff stuff, int[] cell, int[] out, int looks, float shade)
    {
        // The two ways along the face, the first to the right as it is looked at and the second up
        int[] right = out[2] != 0 ? new int[] { 1, 0, 0 } : out[0] > 0 ? new int[] { 0, 0, -1 } : out[0] < 0 ? new int[] { 0, 0, 1 } : new int[] { 1, 0, 0 };
        int[] up = out[1] != 0 ? new int[] { 0, 0, 1 } : new int[] { 0, 1, 0 };
        float[] at = new float[12], light = new float[4];
        float sun = shade * (out[1] < 0 || out[0] > 0 || !lit(cell[0] + 0.5F + out[0] * 0.55F, cell[1] + 0.5F, cell[2] + 0.5F + out[2] * 0.55F) ? SHADED : 1);
        for (int corner = 0; corner < 4; corner++)
        {
            int along = corner == 1 || corner == 2 ? 1 : -1, over = corner >= 2 ? 1 : -1;
            for (int axis = 0; axis < 3; axis++)
                at[corner * 3 + axis] = cell[axis] + 0.5F + (out[axis] + right[axis] * along + up[axis] * over) * 0.5F;
            light[corner] = sun * corner(cell[0] + out[0], cell[1] + out[1], cell[2] + out[2], right[0] * along, right[1] * along, right[2] * along,
                    up[0] * over, up[1] * over, up[2] * over);
        }
        mesh.quad(at, light, stuff, looks, out[0] < 0 || out[1] < 0, new float[4]);
    }

    /** How open a corner of a face is, by the three blocks before it that touch the corner. */
    private float corner(int x, int y, int z, int ax, int ay, int az, int bx, int by, int bz)
    {
        boolean one = !empty(x + ax, y + ay, z + az), other = !empty(x + bx, y + by, z + bz);
        if (one && other)
            return CROWDED[3];
        return CROWDED[(one ? 1 : 0) + (other ? 1 : 0) + (empty(x + ax + bx, y + ay + by, z + az + bz) ? 0 : 1)];
    }

    boolean lit(float x, float y, float z)
    {
        for (int step = 0; step < SUN_STEPS; step++)
        {
            if (!empty((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)))
                return false;
            x += SUN_X;
            y += SUN_Y;
            z += SUN_Z;
        }
        return true;
    }
}
