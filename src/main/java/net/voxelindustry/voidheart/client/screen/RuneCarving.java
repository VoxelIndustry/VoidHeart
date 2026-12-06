package net.voxelindustry.voidheart.client.screen;

/**
 * A character of the Kernacian script cut into a slate at twice its drawn size: each stroke two pixels wide, lit along its upper and left edges, shaded along
 * its lower and right ones, and sunk in a dark groove. Turning happens before the cut, so the light always falls from the top left.
 */
public final class RuneCarving
{
    public static final int SOURCE = 8;
    public static final int SIZE   = SOURCE * 2;

    public static final byte EMPTY  = 0;
    public static final byte GROOVE = 1;
    public static final byte BODY   = 2;
    public static final byte LIGHT  = 3;
    public static final byte SHADE  = 4;
    /** A lesser stroke of the character, cut fainter than its main strokes. */
    public static final byte LESSER = 5;

    private RuneCarving()
    {
    }

    /**
     * @param source one of {@link #EMPTY}, {@link #BODY} or {@link #LESSER} for each pixel of an 8x8 character, row by row
     * @param turn   clockwise quarter turns
     * @return the tone of each pixel of the 16x16 cut, row by row
     */
    public static byte[] carve(byte[] source, int turn)
    {
        var turned = source;
        for (int i = 0; i < Math.floorMod(turn, 4); i++)
        {
            var next = new byte[SOURCE * SOURCE];
            for (int y = 0; y < SOURCE; y++)
                for (int x = 0; x < SOURCE; x++)
                    next[x * SOURCE + (SOURCE - 1 - y)] = turned[y * SOURCE + x];
            turned = next;
        }

        var stroke = new byte[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++)
                stroke[y * SIZE + x] = turned[(y / 2) * SOURCE + x / 2];

        var cut = new byte[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++)
            {
                byte here = stroke[y * SIZE + x];
                if (here == EMPTY)
                {
                    if (filled(stroke, x - 1, y) || filled(stroke, x + 1, y) || filled(stroke, x, y - 1) || filled(stroke, x, y + 1))
                        cut[y * SIZE + x] = GROOVE;
                    continue;
                }
                if (here == LESSER)
                    cut[y * SIZE + x] = LESSER;
                else if (!filled(stroke, x - 1, y) || !filled(stroke, x, y - 1))
                    cut[y * SIZE + x] = LIGHT;
                else if (!filled(stroke, x + 1, y) || !filled(stroke, x, y + 1))
                    cut[y * SIZE + x] = SHADE;
                else
                    cut[y * SIZE + x] = BODY;
            }
        return cut;
    }

    private static boolean filled(byte[] stroke, int x, int y)
    {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE && stroke[y * SIZE + x] != EMPTY;
    }
}
