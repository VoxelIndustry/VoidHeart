package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.rune.complex.NodeSquare;

import java.util.ArrayList;
import java.util.List;

/**
 * A rune graved into block faces as the Graving Table's screen draws it, at the screen's own sixteen pixels a cell: each glyph a sunk piece in a dark shade
 * of its colour and its characters carved across it a cell each, painted at twice that resolution, every pixel doubled. The rims round each glyph and the
 * border round the whole rune are drawn as lines over it, so they stay straight and unbroken at any distance; the painting reaches a little past the
 * rune's faces where the border runs. The block's stone shows around the pieces. What moves, the rims' glint and the strokes' sparkles, is drawn over it
 * each frame, from the strokes this also lists.
 */
public final class FaceRuneImage
{
    /** Pixels the rune is drawn in across a block. */
    public static final int  PIXELS     = (int) Math.round(GravingScreen.CELL / NodeSquare.CELL);
    /** Painted pixels to a drawn one, so the rim can be a fraction of a pixel. */
    public static final int  FINE       = 2;
    private static final int CLEAR      = 0;
    /** The sunk piece behind the strokes is only a faint shade over the stone. */
    private static final int PIECE_ALPHA = 0x2C;
    // Strokes muted toward the grey of stone and a little see-through, their grooves only a soft shadow, so the characters read engraved rather than bold
    private static final int   STROKE_GREY   = 0xFFB4B0B8;
    private static final float STROKE_MUTE   = 0.45F;
    private static final int   STROKE_ALPHA  = 0xC8;
    private static final int   GROOVE_ALPHA  = 0x68;
    /** Painted pixels the painting reaches past the rune's faces on every side, for the outer border to fit round glyphs at their edge. */
    public static final int  PAD         = 4;

    /** A pixel of a stroke, where a sparkle may catch, in painted pixels from the painting's top left, with the colour of its glyph. */
    public record Stroke(int x, int y, int rgb)
    {
    }

    /**
     * @param lit what lights up when the rune fires: its strokes in their full colour, clear elsewhere, laid over the painting
     */
    public record Painted(NativeImage image, NativeImage lit, List<Stroke> strokes)
    {
    }

    private FaceRuneImage()
    {
    }

    public static Painted paint(Rune rune, int span, byte[][][] carvings)
    {
        int size = span * PIXELS;
        int cell = GravingScreen.CELL;
        int margin = (int) Math.round(NodeSquare.margin(rune, span) * PIXELS);
        var image = new NativeImage(size, size, true);
        image.fillRect(0, 0, size, size, CLEAR);
        var litImage = new NativeImage(size, size, true);
        litImage.fillRect(0, 0, size, size, CLEAR);
        var strokes = new ArrayList<Stroke>();

        for (var placement : rune.placements())
        {
            int rgb = 0xFF000000 | GravingScreen.rgb(placement.glyph());
            int fill = ARGB.color(PIECE_ALPHA, ARGB.srgbLerp(GravingScreen.CARVED_TINT, GravingScreen.PLATE_COLOR, rgb));
            var cells = placement.cells();
            for (var c : cells)
                fill(image, size, margin + c.x() * cell, margin + c.y() * cell, cell, fill);
            for (var mark : RuneScript.marks(placement.glyph(), placement.rotation()))
            {
                var carving = carvings[mark.character()][mark.turn()];
                int cx = margin + (placement.x() + mark.x()) * cell;
                int cy = margin + (placement.y() + mark.y()) * cell;
                for (int y = 0; y < cell; y++)
                    for (int x = 0; x < cell; x++)
                    {
                        byte tone = carving[y * cell + x];
                        if (tone == RuneCarving.EMPTY || !inside(size, cx + x, cy + y))
                            continue;
                        if (tone == RuneCarving.GROOVE)
                            image.setPixel(cx + x, cy + y, ARGB.color(GROOVE_ALPHA, GravingScreen.GROOVE_COLOR));
                        else
                        {
                            image.setPixel(cx + x, cy + y, ARGB.color(STROKE_ALPHA, ARGB.srgbLerp(STROKE_MUTE, SlateImage.tone(tone, rgb), STROKE_GREY)));
                            litImage.setPixel(cx + x, cy + y, SlateImage.tone(tone, rgb));
                            if (tone == RuneCarving.BODY || tone == RuneCarving.LIGHT)
                                strokes.add(new Stroke(PAD + (cx + x) * FINE + FINE / 2, PAD + (cy + y) * FINE + FINE / 2, rgb & 0xFFFFFF));
                        }
                    }
            }
        }

        // Doubled, then each piece's outermost painted pixels laid as its rim
        int whole = size * FINE + 2 * PAD;
        var fine = new NativeImage(whole, whole, true);
        fine.fillRect(0, 0, whole, whole, CLEAR);
        var lit = new NativeImage(whole, whole, true);
        lit.fillRect(0, 0, whole, whole, CLEAR);
        for (int y = 0; y < size * FINE; y++)
            for (int x = 0; x < size * FINE; x++)
            {
                fine.setPixel(PAD + x, PAD + y, image.getPixel(x / FINE, y / FINE));
                lit.setPixel(PAD + x, PAD + y, litImage.getPixel(x / FINE, y / FINE));
            }
        image.close();
        litImage.close();
        return new Painted(fine, lit, strokes);
    }

    private static void fill(NativeImage image, int size, int x0, int y0, int side, int color)
    {
        for (int y = y0; y < y0 + side; y++)
            for (int x = x0; x < x0 + side; x++)
                if (inside(size, x, y))
                    image.setPixel(x, y, color);
    }

    private static boolean inside(int size, int x, int y)
    {
        return x >= 0 && y >= 0 && x < size && y < size;
    }
}
