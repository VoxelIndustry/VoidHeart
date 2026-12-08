package net.voxelindustry.voidheart.client.render.carving;

import net.voxelindustry.voidheart.common.content.carving.CarvingPattern;

import java.util.BitSet;

/**
 * The pictures a carving is drawn from, as ARGB pixels: the fragments in place cut from the mural, and the ghost of the one a held fragment would fill.
 */
public final class CarvingImage
{
    /** How dark a seam between laid fragments is, from 0 for none to 1 for black. */
    static final float SEAM_SHADE = 0.75F;
    /** How far toward white the broken edge across a seam, or along a fragment's rim where the bare wall shows, is lit. */
    static final float BREAK_LIGHT = 0.22F;
    /** How strongly the inside of a ghost shows, against its edge. */
    static final int GHOST_FILL_ALPHA = 60;

    private CarvingImage()
    {
    }

    /**
     * The laid fragments: the mural where a fragment lies and nothing elsewhere. Until the carving is whole, fragments show where they broke: a dark seam
     * along one side of where two meet and a lit edge along the other, and a lit rim where the bare wall shows beside them.
     */
    public static int[] laid(int[] mural, CarvingPattern pattern, BitSet filled)
    {
        int width = pattern.width();
        int height = pattern.height();
        boolean whole = filled.cardinality() >= pattern.pieces();
        var pixels = new int[width * height];
        for (int v = 0; v < height; v++)
        {
            for (int u = 0; u < width; u++)
            {
                int cell = pattern.cellAt(u, v);
                if (!filled.get(cell))
                    continue;
                int color = 0xFF000000 | mural[v * width + u] & 0xFFFFFF;
                if (!whole)
                    color = broken(pattern, filled, u, v, cell, color);
                pixels[v * width + u] = color;
            }
        }
        return pixels;
    }

    private static int broken(CarvingPattern pattern, BitSet filled, int u, int v, int cell, int color)
    {
        boolean seam = false;
        boolean edge = false;
        int[][] around = { { u - 1, v }, { u + 1, v }, { u, v - 1 }, { u, v + 1 } };
        for (int i = 0; i < around.length; i++)
        {
            int nu = around[i][0];
            int nv = around[i][1];
            if (nu < 0 || nv < 0 || nu >= pattern.width() || nv >= pattern.height())
                continue;
            int other = pattern.cellAt(nu, nv);
            if (other == cell)
                continue;
            // Between two laid fragments the seam is dark on the side to the left and above, and the break catches light on the other
            if (!filled.get(other) || i == 0 || i == 2)
                edge = true;
            else
                seam = true;
        }
        if (seam)
            return darken(color, SEAM_SHADE);
        return edge ? lighten(color, BREAK_LIGHT) : color;
    }

    /** One cell as a ghost: its edge white, its inside faint, the rest clear, for drawing in light. */
    public static int[] ghost(CarvingPattern pattern, int cell)
    {
        int width = pattern.width();
        int height = pattern.height();
        var pixels = new int[width * height];
        for (int v = 0; v < height; v++)
        {
            for (int u = 0; u < width; u++)
            {
                if (pattern.cellAt(u, v) != cell)
                    continue;
                pixels[v * width + u] = pattern.isEdge(u, v) ? 0xFFFFFFFF : GHOST_FILL_ALPHA << 24 | 0xFFFFFF;
            }
        }
        return pixels;
    }

    static int lighten(int argb, float light)
    {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r += Math.round((255 - r) * light);
        g += Math.round((255 - g) * light);
        b += Math.round((255 - b) * light);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    static int darken(int argb, float shade)
    {
        float keep = 1 - shade;
        int r = Math.round(((argb >> 16) & 0xFF) * keep);
        int g = Math.round(((argb >> 8) & 0xFF) * keep);
        int b = Math.round((argb & 0xFF) * keep);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }
}
