package net.voxelindustry.voidheart.client.glebe;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Every feed's leaves have to be drawn, sheet for sheet, as a face is moved from the grey copy straight onto them. */
class GlebeSheetsTest
{
    private static final Path TEXTURES = Path.of("src/main/resources/assets/voidheart/textures/block");

    @Test
    void everyFeedHasEverySheetTheSizeOfTheGreyOne() throws IOException
    {
        for (var name : GlebeFoliage.PAINTED)
        {
            var grey = read(name);
            var looks = new HashSet<Integer>();
            for (var feed : Allele.of(Locus.FEED))
            {
                var own = name + "_" + feed.name().toLowerCase(Locale.ROOT);
                var painted = read(own);
                assertThat(painted.getWidth()).as(own).isEqualTo(grey.getWidth());
                assertThat(painted.getHeight()).as(own).isEqualTo(grey.getHeight());
                assertThat(looks.add(java.util.Arrays.hashCode(pixels(painted)))).as(own + " looks like another feed's").isTrue();
                if (!GlebeFoliage.TRIMMED.contains(name) || !GlebeSheets.lights(feed))
                    continue;
                // What lights itself lies on the leaf it trims, never past its edge
                var lit = pixels(read(own + "_lit"));
                var under = pixels(painted);
                assertThat(lit).as(own + "_lit").hasSameSizeAs(under);
                for (int i = 0; i < lit.length; i++)
                    if (lit[i] >>> 24 != 0)
                        assertThat(under[i] >>> 24).as(own + "_lit at " + i).isEqualTo(255);
            }
        }
    }

    private static int[] pixels(BufferedImage image)
    {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static BufferedImage read(String name) throws IOException
    {
        var file = TEXTURES.resolve(name + ".png");
        assertThat(Files.exists(file)).as(file.toString()).isTrue();
        return ImageIO.read(file.toFile());
    }
}
