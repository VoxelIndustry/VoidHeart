package net.voxelindustry.voidheart.client.render.conquest.portal;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/** Quads of a landing as they are gathered, a vertex told in {@link #INTS} ints. Which texture one shows is told by its stuff, and placed as it is uploaded. */
final class FarMesh
{
    /** A place, its tint and light, its marks, one more number of its kind's own, and two for its texture's corners. */
    static final int INTS = 8, PER_QUAD = INTS * 4, SPRITE = 6;

    private static final float EYES = 1.6F;

    static final int LEVEL = 0, ACROSS = 1, TOWARD = 2, LEANING = 3;

    private int[] data = new int[1 << 16];
    private int   size;

    /** All of it that is ever seen, or the whole of it, the nearest to the door first, so that what lies behind something is never worked out pixel by pixel. */
    int[] finished(@Nullable FarSight sight)
    {
        var order = IntStream.range(0, quads()).filter(quad -> sight == null || seen(quad * PER_QUAD, sight))
                .mapToLong(quad -> (long) Float.floatToIntBits(away(quad * PER_QUAD)) << 32 | quad).sorted().toArray();
        var sorted = new int[order.length * PER_QUAD];
        for (int quad = 0; quad < order.length; quad++)
            System.arraycopy(data, (int) order[quad] * PER_QUAD, sorted, quad * PER_QUAD, PER_QUAD);
        return sorted;
    }

    private boolean seen(int at, FarSight sight)
    {
        int marks = data[at + 4], looks = marks >> 8 & 0xFF;
        if ((marks & 0xFF) == FarStuff.PUFF.kind.ordinal())
            return true;
        float[] low = { Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE }, high = { -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE };
        for (int corner = at; corner < at + PER_QUAD; corner += INTS)
            for (int axis = 0; axis < 3; axis++)
            {
                float place = Float.intBitsToFloat(data[corner + axis]);
                low[axis] = Math.min(low[axis], place);
                high[axis] = Math.max(high[axis], place);
            }
        // A snowed tree shows its snow from below as well, through the holes in its leaves
        boolean through = looks == LEVEL && data[at + SPRITE] == FarStuff.WHITE_LEAVES.ordinal();
        return sight.sees(through ? LEANING : looks, (marks >> 16 & 1) == 1, low, high);
    }

    private float away(int at)
    {
        float x = 0, y = 0, z = 0;
        for (int corner = at; corner < at + PER_QUAD; corner += INTS)
        {
            x += Float.intBitsToFloat(data[corner]) / 4;
            y += Float.intBitsToFloat(data[corner + 1]) / 4;
            z += Float.intBitsToFloat(data[corner + 2]) / 4;
        }
        return x * x + (y - EYES) * (y - EYES) + z * z;
    }

    int quads()
    {
        return size / PER_QUAD;
    }

    /** Its corners run counter-clockwise as seen, flipped if it looks the lower way along its axis. */
    void quad(float[] at, float[] light, FarStuff stuff, int looks, boolean flip, float[] own)
    {
        if (size + PER_QUAD > data.length)
            data = Arrays.copyOf(data, data.length * 2);
        int tint = looks == LEVEL ? stuff.topTint : stuff.sideTint;
        int first = light[0] + light[2] < light[1] + light[3] ? 1 : 0;
        for (int i = 0; i < 4; i++)
        {
            int corner = (i + first) % 4;
            put(at[corner * 3], at[corner * 3 + 1], at[corner * 3 + 2], tint, light[corner], stuff, looks, flip ? 1 : 0, own[corner]);
        }
    }

    private void put(float x, float y, float z, int tint, float light, FarStuff stuff, int looks, int way, float own)
    {
        data[size++] = Float.floatToRawIntBits(x);
        data[size++] = Float.floatToRawIntBits(y);
        data[size++] = Float.floatToRawIntBits(z);
        data[size++] = tint >> 16 & 0xFF | tint & 0xFF00 | (tint & 0xFF) << 16 | Math.round(Math.clamp(light, 0, 1) * 255) << 24;
        data[size++] = stuff.kind.ordinal() | looks << 8 | way << 16;
        data[size++] = Float.floatToRawIntBits(own);
        data[size++] = stuff.ordinal();
        data[size++] = looks == LEVEL ? 1 : 0;
    }

    /** What moves by itself: a chimney's smoke, a flame of the camp's, or the smoke over one. */
    static final int SMOKE = 0, FLAME = 1, WISP = 2;

    /** A cube that moves by itself: all its corners lie at its middle, and its tint tells the shader which way each goes from there. */
    void puff(float x, float y, float z, float size, float phase, int moves)
    {
        for (int face = 0; face < FACES.length; face++)
        {
            if (this.size + PER_QUAD > data.length)
                data = Arrays.copyOf(data, data.length * 2);
            for (int corner : FACES[face])
            {
                int corners = ((corner & 1) != 0 ? 0xFF0000 : 0) | ((corner & 2) != 0 ? 0xFF00 : 0) | ((corner & 4) != 0 ? 0xFF : 0);
                put(x, y, z, corners, size, FarStuff.PUFF, face == 0 ? LEVEL : face == 1 ? TOWARD : ACROSS, moves, phase);
            }
        }
    }

    private static final int[][] FACES = { { 2, 6, 7, 3 }, { 4, 5, 7, 6 }, { 5, 1, 3, 7 }, { 0, 4, 6, 2 }, { 0, 1, 5, 4 } };
}
