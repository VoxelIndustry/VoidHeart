package net.voxelindustry.voidheart.common.content.glebe.herbal;

import com.google.gson.JsonParser;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Every gene the Herbal's pages show has a look of its own and a line telling where it lives. */
class GeneSketchTest
{
    private static final Path LANG = Path.of("src/main/resources/assets/voidheart/lang/en_us.json");

    /** What breeding gives, and what else has a place there once a strain is known to bear it. */
    private static List<Allele> shown(Locus locus)
    {
        return Allele.of(locus).stream().filter(gene -> gene.bred || gene == Allele.TEEMING || gene == Allele.BARREN).toList();
    }

    @Test
    void everyGeneIsDrawnApartFromTheOthersOfItsLocus()
    {
        for (var locus : Locus.values())
        {
            Map<String, Allele> drawn = new HashMap<>();
            for (var gene : shown(locus))
            {
                if (gene.kind() == null)
                    continue;
                var pixels = GeneSketch.draw(gene);
                assertThat(pixels).hasDimensions(StrainSketch.SIZE, StrainSketch.SIZE);
                long plant = Arrays.stream(pixels).flatMapToInt(Arrays::stream)
                        .filter(colour -> colour != 0 && colour != StrainSketch.OUTLINE && colour != StrainSketch.GROUND).count();
                assertThat(plant).as("%s", gene).isGreaterThan(8);
                var same = drawn.put(Arrays.deepToString(pixels), gene);
                assertThat(same).as("%s looks like", gene).isNull();
            }
        }
    }

    @Test
    void everyGeneHasALineTellingWhereItLives() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (var locus : Locus.values())
            for (var gene : shown(locus))
                if (gene.kind() != null)
                    assertThat(lang.has("voidheart.glebe.hint." + gene.id().getPath())).as("%s", gene).isTrue();
        assertThat(lang.has("voidheart.glebe.hint.unknown")).isTrue();
    }
}
