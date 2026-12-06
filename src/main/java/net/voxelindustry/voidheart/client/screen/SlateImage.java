package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;

/**
 * A graved slate painted as the Graving Table's screen draws it, pixel for pixel, for the slate lying on the table in the world: the stone with its memoriam
 * corners and sunk cells as one opaque image, and what glows, the characters' strokes and each piece's rim, as a second one laid over it. The screen's light and
 * glints are left out, since they follow the pointer.
 */
public final class SlateImage
{
    private static final int CLEAR = 0;

    private SlateImage()
    {
    }

    public static int size(Rune rune)
    {
        return rune.slate().grid() * GravingScreen.CELL + 2 * GravingScreen.SLATE_LIP;
    }

    /**
     * @return the stone, then the glowing layer
     */
    public static NativeImage[] paint(Rune rune, byte[][][] carvings)
    {
        int size = size(rune);
        int lip = GravingScreen.SLATE_LIP;
        int cell = GravingScreen.CELL;
        var stone = new NativeImage(size, size, false);
        var glow = new NativeImage(size, size, true);
        glow.fillRect(0, 0, size, size, CLEAR);

        int cellBack = ARGB.srgbLerp(ARGB.alpha(GravingScreen.CELL_BACK) / 255F, GravingScreen.SLATE_COLOR, 0xFF000000 | GravingScreen.CELL_BACK);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++)
            {
                int color = GravingScreen.SLATE_COLOR;
                if (x == 0 || y == 0 || x == size - 1 || y == size - 1)
                    color = GravingScreen.SLATE_EDGE;
                else if (y == 1)
                    color = GravingScreen.SLATE_LIGHT;
                else if (x >= lip && y >= lip && x < size - lip && y < size - lip)
                {
                    int inX = (x - lip) % cell;
                    int inY = (y - lip) % cell;
                    color = inX == 0 || inY == 0 || inX == cell - 1 || inY == cell - 1 ? GravingScreen.CELL_LINE : cellBack;
                }
                stone.setPixel(x, y, color);
            }
        int memoriam = 0xFF000000 | GravingScreen.MEMORIAM_RGB;
        for (int[] corner : new int[][] { { 1, 1 }, { size - 3, 1 }, { 1, size - 3 }, { size - 3, size - 3 } })
            stone.fillRect(corner[0], corner[1], 2, 2, memoriam);

        for (var placement : rune.placements())
        {
            int rgb = 0xFF000000 | GravingScreen.rgb(placement.glyph());
            int fill = ARGB.srgbLerp(GravingScreen.CARVED_TINT, GravingScreen.PLATE_COLOR, rgb);
            var shape = placement.shape();
            int x0 = lip + placement.x() * cell;
            int y0 = lip + placement.y() * cell;
            for (var mark : RuneScript.marks(placement.glyph(), placement.rotation()))
            {
                var cut = carvings[mark.character()][mark.turn()];
                int cx = x0 + mark.x() * cell;
                int cy = y0 + mark.y() * cell;
                for (int y = 0; y < cell; y++)
                    for (int x = 0; x < cell; x++)
                    {
                        if (!inside(size, cx + x, cy + y))
                            continue;
                        byte tone = cut[y * cell + x];
                        stone.setPixel(cx + x, cy + y, tone == RuneCarving.GROOVE ? 0xFF000000 | GravingScreen.GROOVE_COLOR : fill);
                        if (tone != RuneCarving.EMPTY && tone != RuneCarving.GROOVE)
                            glow.setPixel(cx + x, cy + y, tone(tone, rgb));
                    }
            }
            paintRim(glow, size, shape, x0, y0, ARGB.srgbLerp(GravingScreen.RIM_TINT, rgb, 0xFFFFFFFF));
        }
        return new NativeImage[] { stone, glow };
    }

    static int tone(byte tone, int rgb)
    {
        return switch (tone)
        {
            case RuneCarving.LIGHT -> ARGB.srgbLerp(GravingScreen.LIGHT_TINT, rgb, 0xFFFFFFFF);
            case RuneCarving.SHADE -> ARGB.srgbLerp(GravingScreen.SHADE_TINT, GravingScreen.PLATE_COLOR, rgb);
            case RuneCarving.LESSER -> ARGB.srgbLerp(GravingScreen.LESSER_TINT, GravingScreen.PLATE_COLOR, rgb);
            default -> rgb;
        };
    }

    private static void paintRim(NativeImage glow, int size, ComponentShape shape, int x0, int y0, int color)
    {
        int cell = GravingScreen.CELL;
        var cells = new boolean[shape.width()][shape.height()];
        for (var c : shape.cells())
            cells[c.x()][c.y()] = true;
        for (int y = 0; y < shape.height() * cell; y++)
            for (int x = 0; x < shape.width() * cell; x++)
            {
                if (!in(cells, x, y) || in(cells, x - 1, y) && in(cells, x + 1, y) && in(cells, x, y - 1) && in(cells, x, y + 1))
                    continue;
                if (inside(size, x0 + x, y0 + y))
                    glow.setPixel(x0 + x, y0 + y, color);
            }
    }

    private static boolean in(boolean[][] cells, int x, int y)
    {
        int cell = GravingScreen.CELL;
        return x >= 0 && y >= 0 && x / cell < cells.length && y / cell < cells[0].length && cells[x / cell][y / cell];
    }

    private static boolean inside(int size, int x, int y)
    {
        return x >= 0 && y >= 0 && x < size && y < size;
    }
}
