package net.voxelindustry.voidheart.client.render.abysswell;

import net.voxelindustry.voidheart.common.content.abysswell.WellBalance;
import net.voxelindustry.voidheart.common.content.abysswell.WellMaze;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class WellPictureTest
{
    private static int alpha(int[] pixels, int x, int y)
    {
        return pixels[x + (WellPicture.SIZE - 1 - y) * WellPicture.SIZE] >>> 24;
    }

    @Test
    void showsNothingBeforeASearchAndNothingOverAPortal()
    {
        var picture = new WellPicture(3);
        assertThat(Arrays.stream(picture.paint(Phase.STILL, 0, 5, 0, 1)).allMatch(pixel -> pixel == 0)).isTrue();
        assertThat(Arrays.stream(picture.paint(Phase.OPEN, 1, 5, 0, 1)).allMatch(pixel -> pixel == 0)).isTrue();
    }

    @Test
    void anAstraBurnsOnlyOnceKindled()
    {
        var picture = new WellPicture(3);
        var astra = picture.maze().astras().get(3);
        int before = alpha(picture.paint(Phase.SEARCHING, astra.when() - 0.002F, 0, 0, 1), astra.x(), astra.y());
        int after = alpha(picture.paint(Phase.SEARCHING, astra.when() + 0.002F, 0, 0, 1), astra.x(), astra.y());
        assertThat(before).isLessThan(after);
        assertThat(after).isEqualTo(255);
    }

    /** Most of a line's own pixels lie on a crack, or right beside one. */
    @Test
    void theMirrorCracksAlongTheConstellation()
    {
        for (long seed = 0; seed < 20; seed++)
        {
            var picture = new WellPicture(seed);
            var astras = picture.maze().astras();
            int on = 0, of = 0;
            for (int index = 0; index + 1 < astras.size(); index++)
            {
                var a = astras.get(index);
                var b = astras.get(index + 1);
                for (int part = 2; part <= 8; part++)
                {
                    int x = Math.round(a.x() + (b.x() - a.x()) * part / 10F);
                    int y = Math.round(a.y() + (b.y() - a.y()) * part / 10F);
                    of++;
                    boolean split = false;
                    for (int dy = -1; dy <= 1; dy++)
                    {
                        for (int dx = -1; dx <= 1; dx++)
                            split |= picture.shardOf(x + dx, y + dy) != picture.shardOf(x, y);
                    }
                    if (split)
                        on++;
                }
            }
            assertThat(on / (double) of).as("seed " + seed).isGreaterThan(0.75);
        }
    }

    @Test
    void theCollapseLeavesLessAndLessOfTheMirror()
    {
        var picture = new WellPicture(9);
        long before = Long.MAX_VALUE;
        for (int age = 5; age <= WellBalance.COLLAPSE_TICKS; age += 3)
        {
            long left = Arrays.stream(picture.paint(Phase.COLLAPSING, 1, age, 0, 1)).filter(pixel -> pixel >>> 24 == 255).count();
            assertThat(left).isLessThan(before);
            before = left;
        }
        assertThat(before).isLessThan(WellMaze.GRID * 2L);
    }

    /** Draws a few searches' mirrors at their moments into {@code build/well-preview}. */
    @Test
    @EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
    void drawPreview() throws IOException
    {
        int zoom = 6, gap = 12, size = WellPicture.SIZE * zoom + gap;
        float[] shares = { 0.05F, 0.13F, 0.22F, 0.45F, 0.7F, 0.97F };
        float[] found = { 15, 45 };
        float[] falling = { 3, 6, 9, 11, 13 };
        int columns = shares.length + found.length + falling.length;
        int seeds = 4;
        var image = new BufferedImage(columns * size, seeds * size, BufferedImage.TYPE_INT_RGB);
        for (int seed = 0; seed < seeds; seed++)
        {
            var picture = new WellPicture(seed * 31L + 5);
            int column = 0;
            for (float share : shares)
                draw(image, picture.paint(Phase.SEARCHING, share, 0, 40, 1), column++ * size, seed * size, zoom);
            for (float age : found)
                draw(image, picture.paint(Phase.FOUND, 1, age, 40, 1), column++ * size, seed * size, zoom);
            for (float age : falling)
                draw(image, picture.paint(Phase.COLLAPSING, 1, age, 40, 1), column++ * size, seed * size, zoom);
        }
        var folder = Files.createDirectories(Path.of("build", "well-preview"));
        ImageIO.write(image, "png", folder.resolve("mirror.png").toFile());
    }

    private static void draw(BufferedImage image, int[] pixels, int left, int top, int zoom)
    {
        for (int y = 0; y < WellPicture.SIZE * zoom; y++)
        {
            for (int x = 0; x < WellPicture.SIZE * zoom; x++)
            {
                int pixel = pixels[x / zoom + y / zoom * WellPicture.SIZE];
                int alpha = pixel >>> 24;
                int r = ((pixel >> 16 & 255) * alpha + 3 * (255 - alpha)) / 255;
                int g = ((pixel >> 8 & 255) * alpha + 6 * (255 - alpha)) / 255;
                int b = ((pixel & 255) * alpha + 8 * (255 - alpha)) / 255;
                image.setRGB(left + x, top + y, r << 16 | g << 8 | b);
            }
        }
    }
}
