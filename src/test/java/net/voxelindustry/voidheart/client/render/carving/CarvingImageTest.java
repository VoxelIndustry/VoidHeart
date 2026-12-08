package net.voxelindustry.voidheart.client.render.carving;

import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.*;

class CarvingImageTest
{
    private static final CarvingKind KIND = CarvingKind.DAEDALUS;

    private static int[] mural() throws IOException
    {
        try (var stream = CarvingImageTest.class.getResourceAsStream("/assets/voidheart/textures/carving/daedalus.png"))
        {
            assertNotNull(stream);
            var image = ImageIO.read(stream);
            var pattern = KIND.pattern();
            assertEquals(pattern.width(), image.getWidth());
            assertEquals(pattern.height(), image.getHeight());
            return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        }
    }

    @Test
    void onlyLaidFragmentsShow() throws IOException
    {
        var pattern = KIND.pattern();
        var filled = new BitSet();
        filled.set(3);
        var pixels = CarvingImage.laid(mural(), pattern, filled);
        for (int v = 0; v < pattern.height(); v++)
            for (int u = 0; u < pattern.width(); u++)
                assertEquals(pattern.cellAt(u, v) == 3, pixels[v * pattern.width() + u] >>> 24 == 0xFF);
    }

    @Test
    void seamsShowUntilTheCarvingIsWholeAndThenVanish() throws IOException
    {
        var pattern = KIND.pattern();
        var mural = mural();
        var almost = new BitSet();
        almost.set(1, pattern.pieces());
        var whole = new BitSet();
        whole.set(0, pattern.pieces());

        var seamed = CarvingImage.laid(mural, pattern, almost);
        var clean = CarvingImage.laid(mural, pattern, whole);
        int darkened = 0;
        for (int i = 0; i < clean.length; i++)
        {
            assertEquals(0xFF000000 | mural[i] & 0xFFFFFF, clean[i]);
            if (seamed[i] != 0 && seamed[i] != clean[i])
                darkened++;
        }
        assertTrue(darkened > 200, darkened + " seam pixels");
    }

    @Test
    void aGhostOutlinesItsCell()
    {
        var pattern = KIND.pattern();
        var ghost = CarvingImage.ghost(pattern, 5);
        int edge = 0;
        for (int v = 0; v < pattern.height(); v++)
        {
            for (int u = 0; u < pattern.width(); u++)
            {
                int pixel = ghost[v * pattern.width() + u];
                if (pattern.cellAt(u, v) != 5)
                    assertEquals(0, pixel);
                else if (pixel == 0xFFFFFFFF)
                    edge++;
            }
        }
        assertTrue(edge > 8);
    }

    /** Draws half-laid and whole carvings, scaled up, into build/carving-preview. */
    @Test
    void preview() throws IOException
    {
        if (!"true".equals(System.getenv("DUNGEON_PREVIEW")))
            return;
        var pattern = KIND.pattern();
        var mural = mural();
        var half = new BitSet();
        for (int cell = 0; cell < pattern.pieces(); cell += 2)
            half.set(cell);
        half.set(5);
        half.set(7);
        var almost = new BitSet();
        almost.set(1, pattern.pieces());
        var whole = new BitSet();
        whole.set(0, pattern.pieces());

        int scale = 8;
        int gap = 8;
        var sheet = new BufferedImage((pattern.width() * scale + gap) * 3, pattern.height() * scale, BufferedImage.TYPE_INT_ARGB);
        var steps = new BitSet[] { half, almost, whole };
        for (int s = 0; s < steps.length; s++)
        {
            var pixels = CarvingImage.laid(mural, pattern, steps[s]);
            for (int y = 0; y < pattern.height() * scale; y++)
                for (int x = 0; x < pattern.width() * scale; x++)
                {
                    int pixel = pixels[(y / scale) * pattern.width() + x / scale];
                    sheet.setRGB(s * (pattern.width() * scale + gap) + x, y, pixel == 0 ? 0xFF6E6A62 : pixel);
                }
        }
        var out = new File("build/carving-preview/daedalus.png");
        out.getParentFile().mkdirs();
        ImageIO.write(sheet, "png", out);
    }
}
