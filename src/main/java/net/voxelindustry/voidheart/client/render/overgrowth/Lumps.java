package net.voxelindustry.voidheart.client.render.overgrowth;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Masses built of whole lumps, and the faces of theirs that show, those of one kind side by side merged into rectangles. Pure. */
public final class Lumps
{
    /** What fills the lump whose middle is at a place, in pixels, or null for nothing. */
    public interface Filler<K>
    {
        @Nullable K at(float x, float y, float z);
    }

    /**
     * A rectangle of the surface, in pixels. {@code axis} is the one it faces along (0 X, 1 Y, 2 Z), {@code plane} where it lies on it. {@code a} and
     * {@code b} span the other two axes in order.
     */
    public record Face<K>(K kind, int axis, boolean positive, int plane, int a0, int b0, int a1, int b1)
    {
    }

    private Lumps()
    {
    }

    /**
     * @param lump  how wide a lump is, in pixels
     * @param side  the first lump along X and Z, and {@code low} along Y
     * @param sides past the last along X and Z, and {@code high} along Y
     */
    public static <K> List<Face<K>> faces(int lump, int side, int low, int sides, int high, Filler<K> filler)
    {
        int[] from = { side, low, side }, many = { sides - side, high - low, sides - side };
        var filled = new Object[many[0] * many[1] * many[2]];
        for (int x = 0; x < many[0]; x++)
            for (int y = 0; y < many[1]; y++)
                for (int z = 0; z < many[2]; z++)
                    filled[(x * many[1] + y) * many[2] + z] = filler.at((x + from[0] + 0.5F) * lump, (y + from[1] + 0.5F) * lump, (z + from[2] + 0.5F) * lump);
        var faces = new ArrayList<Face<K>>();
        for (int axis = 0; axis < 3; axis++)
        {
            int first = axis == 0 ? 1 : 0, second = axis == 2 ? 1 : 2;
            var at = new int[3];
            for (int way = -1; way <= 1; way += 2)
                for (int layer = 0; layer < many[axis]; layer++)
                {
                    var open = new Object[many[first]][many[second]];
                    for (int a = 0; a < many[first]; a++)
                        for (int b = 0; b < many[second]; b++)
                        {
                            at[first] = a;
                            at[second] = b;
                            at[axis] = layer + way;
                            boolean buried = at[axis] >= 0 && at[axis] < many[axis] && filled[(at[0] * many[1] + at[1]) * many[2] + at[2]] != null;
                            at[axis] = layer;
                            open[a][b] = buried ? null : filled[(at[0] * many[1] + at[1]) * many[2] + at[2]];
                        }
                    merge(faces, open, axis, way > 0, (from[axis] + layer + (way > 0 ? 1 : 0)) * lump, from[first], from[second], lump);
                }
        }
        return List.copyOf(faces);
    }

    @SuppressWarnings("unchecked")
    private static <K> void merge(List<Face<K>> faces, Object[][] open, int axis, boolean positive, int plane, int fromA, int fromB, int lump)
    {
        for (int a = 0; a < open.length; a++)
            for (int b = 0; b < open[a].length; b++)
            {
                var kind = open[a][b];
                if (kind == null)
                    continue;
                int b1 = b + 1, a1 = a + 1;
                while (b1 < open[a].length && open[a][b1] == kind)
                    b1++;
                while (a1 < open.length && all(open[a1], b, b1, kind))
                    a1++;
                for (int clear = a; clear < a1; clear++)
                    Arrays.fill(open[clear], b, b1, null);
                faces.add(new Face<>((K) kind, axis, positive, plane, (fromA + a) * lump, (fromB + b) * lump, (fromA + a1) * lump, (fromB + b1) * lump));
            }
    }

    private static boolean all(Object[] row, int from, int to, Object kind)
    {
        for (int b = from; b < to; b++)
            if (row[b] != kind)
                return false;
        return true;
    }
}
