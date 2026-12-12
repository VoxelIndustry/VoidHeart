package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each vein or flesh face shows one of several drawings of its sheet, picked at random, so they must all meet each other. The veins' drawings keep the
 * same pixels along the edges of every block, so their vessels run on; flesh is noise of one grain and colour, so only its count and opacity are checked.
 */
class SheetTextureTest
{
    private static final Path TEXTURES = Path.of("src/main/resources/assets/voidheart/textures/block");
    private static final int  BLOCK    = 16;

    private static BufferedImage sheet(String name, int variant) throws IOException
    {
        return ImageIO.read(TEXTURES.resolve(name + "_" + variant + ".png").toFile());
    }

    @Test
    void everyVeinDrawingKeepsTheSameBlockEdges() throws IOException
    {
        var first = sheet("breach_vein", 0);
        int size = BLOCK * SheetTiling.PERIOD;
        assertThat(first.getWidth()).isEqualTo(size);
        assertThat(first.getHeight()).isEqualTo(size);
        for (int variant = 1; variant < SheetTiling.VEIN_WEIGHTS.length; variant++)
        {
            var other = sheet("breach_vein", variant);
            assertThat(other.getWidth()).isEqualTo(size);
            assertThat(other.getHeight()).isEqualTo(size);
            for (int y = 0; y < size; y++)
                for (int x = 0; x < size; x++)
                {
                    int lx = x % BLOCK, ly = y % BLOCK;
                    boolean edge = lx == 0 || lx == BLOCK - 1 || ly == 0 || ly == BLOCK - 1;
                    if (edge)
                        assertThat(Integer.toHexString(other.getRGB(x, y))).as("Drawing %d at %d %d", variant, x, y)
                                .isEqualTo(Integer.toHexString(first.getRGB(x, y)));
                }
        }
    }

    @Test
    void veinsAreClearOrOpaqueAndFleshIsSolid() throws IOException
    {
        int size = BLOCK * SheetTiling.PERIOD;
        for (int variant = 0; variant < SheetTiling.VEIN_WEIGHTS.length; variant++)
        {
            var image = sheet("breach_vein", variant);
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                {
                    int alpha = image.getRGB(x, y) >>> 24;
                    assertThat(alpha == 0 || alpha == 255).as("Vein drawing %d at %d %d has alpha %d", variant, x, y, alpha).isTrue();
                }
        }
        for (int variant = 0; variant < SheetTiling.BLOAT_WEIGHTS.length; variant++)
        {
            var image = sheet("breach_bloat", variant);
            assertThat(image.getWidth()).isEqualTo(size);
            assertThat(image.getHeight()).isEqualTo(size);
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                    assertThat(image.getRGB(x, y) >>> 24).as("Raft drawing %d at %d %d", variant, x, y).isEqualTo(255);
        }
        for (int variant = 0; variant < SheetTiling.FLESH_WEIGHTS.length; variant++)
        {
            var image = sheet("breach_flesh", variant);
            assertThat(image.getWidth()).isEqualTo(size);
            assertThat(image.getHeight()).isEqualTo(size);
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                    assertThat(image.getRGB(x, y) >>> 24).as("Flesh drawing %d at %d %d", variant, x, y).isEqualTo(255);
        }
    }

    @Test
    void thereAreNoDrawingsBeyondTheWeighedOnes()
    {
        assertThat(TEXTURES.resolve("breach_vein_" + SheetTiling.VEIN_WEIGHTS.length + ".png").toFile()).doesNotExist();
        assertThat(TEXTURES.resolve("breach_flesh_" + SheetTiling.FLESH_WEIGHTS.length + ".png").toFile()).doesNotExist();
        assertThat(TEXTURES.resolve("breach_bloat_" + SheetTiling.BLOAT_WEIGHTS.length + ".png").toFile()).doesNotExist();
    }
}
