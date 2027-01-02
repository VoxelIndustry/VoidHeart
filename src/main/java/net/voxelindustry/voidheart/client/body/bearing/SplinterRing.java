package net.voxelindustry.voidheart.client.body.bearing;

import net.voxelindustry.voidheart.common.content.body.bearing.Splinters;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** How the splinters behind a bearer's head are laid out, in pixels round its middle: a ring, tallest at its top, with a stretch of it missing. */
public final class SplinterRing
{
    /** How far round from straight up each stands, in degrees, and how long it is. */
    private static final int[]   ANGLES  = {-112, -89, -65, -41, -19, 4, 25, 45, 90, 111};
    private static final int[]   LENGTHS = {6, 5, 7, 6, 8, 10, 7, 7, 5, 4};
    private static final float[] INNER   = {6.5F, 7, 6.5F, 6.5F, 6.5F, 6.5F, 6.5F, 7, 7, 6.5F};

    private static final int  PIECE = 2;
    private static final long SEED  = 41;

    public static final List<Splinter> SPLINTERS = lay();

    /** One box of a splinter, standing {@code from} to {@code to} out along it, {@code wide} across and {@code deep} through, set {@code aside} of its middle. */
    public record Piece(float aside, float ahead, int from, int to, int wide, int deep)
    {
    }

    public record Splinter(float degrees, float inner, int length, List<Piece> pieces)
    {
    }

    private SplinterRing()
    {
    }

    private static List<Splinter> lay()
    {
        var random = new Random(SEED);
        var splinters = new ArrayList<Splinter>();
        for (int i = 0; i < Splinters.COUNT; i++)
            splinters.add(new Splinter(ANGLES[i], INNER[i], LENGTHS[i], chip(LENGTHS[i], random)));
        return List.copyOf(splinters);
    }

    /** Thickest a little way up, a pixel wide at its tip, and no piece quite in line with the last. */
    private static List<Piece> chip(int length, Random random)
    {
        var pieces = new ArrayList<Piece>();
        for (int from = 0; from < length; from += PIECE)
        {
            int to = Math.min(length, from + PIECE);
            float along = (float) from / length;
            int wide = along < 0.2F ? 2 : along < 0.5F ? 3 : along < 0.75F ? 2 : 1;
            float aside = (random.nextInt(3) - 1) * 0.5F, ahead = (random.nextInt(3) - 1) * 0.25F;
            pieces.add(new Piece(aside, ahead, from, to, wide, Math.min(wide, 2)));
        }
        return List.copyOf(pieces);
    }
}
