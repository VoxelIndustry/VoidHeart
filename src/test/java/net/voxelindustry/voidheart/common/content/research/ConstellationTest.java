package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Constellations are ids an addon can add to: research files name the mod's own bare, as before, and others in full; each id is one instance; the mod's
 * own keep their order ahead of an addon's; and every one but the hidden constellation has its look in data.
 */
class ConstellationTest
{
    private static final Path STYLES = Path.of("src/main/resources/data/voidheart/voidheart/constellation");

    @Test
    void codec_readsABareNameAsTheModsOwn()
    {
        assertThat(Constellation.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("rites")).getOrThrow()).isSameAs(Constellation.RITES);
        assertThat(Constellation.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("voidheart:runes")).getOrThrow()).isSameAs(Constellation.RUNES);
    }

    @Test
    void codec_readsAnAddonsConstellationInFull_andWritesItBack()
    {
        var addon = Constellation.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("example:husbandry")).getOrThrow();
        assertThat(addon.id()).isEqualTo(Identifier.fromNamespaceAndPath("example", "husbandry"));
        assertThat(addon).isSameAs(Constellation.of(Identifier.fromNamespaceAndPath("example", "husbandry")));
        assertThat(Constellation.CODEC.encodeStart(JsonOps.INSTANCE, addon).getOrThrow().getAsString()).isEqualTo("example:husbandry");
        assertThat(Constellation.CODEC.encodeStart(JsonOps.INSTANCE, Constellation.RITES).getOrThrow().getAsString()).isEqualTo("rites");
    }

    @Test
    void codec_refusesWhatIsNoId()
    {
        assertThat(Constellation.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("Not An Id")).isError()).isTrue();
    }

    @Test
    void nameKey_isUnderTheConstellationsNamespace()
    {
        assertThat(Constellation.RITES.nameKey()).isEqualTo("voidheart.research.constellation.rites");
        assertThat(Constellation.parse("example:husbandry").nameKey()).isEqualTo("example.research.constellation.husbandry");
    }

    @Test
    void order_keepsTheModsOwnFirstInTheirOrder_thenAddonsById()
    {
        var sorted = new TreeSet<Constellation>(List.of(Constellation.parse("zeta:z"), Constellation.ABOMINATIONS, Constellation.parse("alpha:a"),
                Constellation.RITES, Constellation.DEITIES));
        assertThat(sorted).containsExactly(Constellation.RITES, Constellation.DEITIES, Constellation.ABOMINATIONS, Constellation.parse("alpha:a"),
                Constellation.parse("zeta:z"));
    }

    @Test
    void styles_coverEveryBuiltInButTheHiddenOne_andParse() throws IOException
    {
        var styled = new ArrayList<Constellation>();
        try (var files = Files.list(STYLES))
        {
            for (var file : files.toList())
            {
                var style = Constellations.Style.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow();
                assertThat(style.sigil()).as(file.toString()).isEmpty();
                styled.add(Constellation.parse(file.getFileName().toString().replace(".json", "")));
            }
        }
        var expected = new ArrayList<>(Constellation.BUILT_IN);
        expected.remove(Constellation.DEITIES);
        // The star's constellations have looks too, checked against the tree by ResearchTreeDataTest
        assertThat(styled).containsAll(expected).doesNotContain(Constellation.DEITIES);
        assertThat(Constellations.style(Constellation.DEITIES)).isPresent();
    }

    @Test
    void style_readsHexColours_andAnAddonsSigil()
    {
        var json = JsonParser.parseString("{\"colour\": \"#7FB2EA\", \"light\": \"1E4060\", \"sigil\": \"example:textures/gui/sigil.png\"}");
        var style = Constellations.Style.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(style.colour()).isEqualTo(0x7FB2EA);
        assertThat(style.light()).isEqualTo(0x1E4060);
        assertThat(style.sigil()).contains(Identifier.fromNamespaceAndPath("example", "textures/gui/sigil.png"));
        assertThat(style.sigilU()).isZero();
        assertThat(Constellations.Style.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"colour\": \"#7FB2E\", \"light\": \"#000000\"}")).isError()).isTrue();
    }
}
