package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphCarving;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Graven Tongue as shipped: every glyph has one way to be learned, slates come with the research that unlocks larger runes, and every litany is taught.
 */
class RuneResearchDataTest
{
    private static final Path DATA = Path.of("src/main/resources/data/voidheart/voidheart");

    private static final Identifier LEY_GLYPHS = id("ley_glyphs");

    private static final Map<Identifier, Research> TREE = new HashMap<>();

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    @BeforeAll
    static void loadTree() throws IOException
    {
        try (var files = Files.list(DATA.resolve("research")))
        {
            for (var file : files.toList())
            {
                var json = JsonParser.parseString(Files.readString(file));
                TREE.put(id(file.getFileName().toString().replace(".json", "")), Research.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
            }
        }
    }

    @Test
    void everyGlyphIsLearnedOneWayOnly()
    {
        for (var glyph : Glyph.values())
        {
            var teachers = TREE.entrySet().stream().filter(entry -> entry.getValue().glyphs().contains(glyph)).map(Map.Entry::getKey).toList();
            var carvings = List.of(GlyphCarving.values()).stream().filter(carving -> carving.glyphs().contains(glyph)).toList();
            assertThat(teachers.size() + carvings.size()).as("ways to learn %s: %s and %s", glyph, teachers, carvings).isEqualTo(1);
        }
    }

    @Test
    void theLeyScriptTeachesTheFirstRune()
    {
        var script = TREE.get(LEY_GLYPHS);
        assertThat(script.constellation()).isEqualTo(Constellation.RUNES);
        assertThat(script.glyphs()).contains(Glyph.FIERY, Glyph.TOUCH, Glyph.CAST);
        assertThat(script.recipes()).contains(id("graving_table"), id("altar/lesser_slate"), id("altar/rune_staff"), id("athanor/graving_ink"));
    }

    @Test
    void largerSlatesComeWithTheirResearch()
    {
        assertThat(TREE.get(id("greater_glyphs")).recipes()).containsExactly(id("altar/greater_slate"), id("altar/armor_rune_mount"));
        assertThat(TREE.get(id("supreme_glyphs")).recipes()).containsExactly(id("altar/supreme_slate"));
        assertThat(TREE.get(id("supreme_glyphs")).requires()).contains(id("greater_glyphs"), id("contravoid_reactor"));
        assertThat(TREE.get(id("greater_glyphs")).strain()).isLessThan(TREE.get(id("supreme_glyphs")).strain());
    }

    @Test
    void everyRuneResearchGrowsFromTheLeyScript()
    {
        TREE.forEach((id, research) ->
        {
            if (research.constellation() != Constellation.RUNES || id.equals(LEY_GLYPHS))
                return;
            assertThat(leadsTo(id, LEY_GLYPHS)).as("%s grows from the ley script", id).isTrue();
        });
    }

    private static boolean leadsTo(Identifier from, Identifier root)
    {
        if (from.equals(root))
            return true;
        var research = TREE.get(from);
        return research != null && research.requires().stream().anyMatch(parent -> leadsTo(parent, root));
    }

    @Test
    void theDeitiesTeachTheProfaneGlyphsOneAtATime()
    {
        var taught = new LinkedHashMap<String, Glyph>();
        taught.put("hunger_beneath", Glyph.HUNGER);
        taught.put("litany_of_teeth", Glyph.TEETH);
        taught.put("gullet", Glyph.GULLET);
        taught.put("maw", Glyph.GLUT);
        taught.forEach((name, glyph) ->
        {
            var research = TREE.get(id(name));
            assertThat(research.constellation()).as(name).isEqualTo(Constellation.DEITIES);
            assertThat(research.glyphs()).as(name).containsExactly(glyph);
        });
        // Every profane glyph is the Deities' to teach, and no carved wall holds one
        for (var glyph : Glyph.values())
            if (glyph.counterpart() != null)
                assertThat(taught).as("%s is taught by the Deities", glyph).containsValue(glyph);
        TREE.forEach((id, research) ->
        {
            if (research.constellation() != Constellation.DEITIES)
                assertThat(research.glyphs()).as("%s teaches no profane glyph", id).noneMatch(glyph -> glyph.counterpart() != null);
        });
    }

    @Test
    void theKleinStarHangsFromTheLeyScript()
    {
        var klein = TREE.get(id("klein_star"));
        assertThat(klein.requires()).contains(LEY_GLYPHS);
        assertThat(klein.litanies()).contains(id("klein_star"));
    }

    @Test
    void everyLitanyIsTaught() throws IOException
    {
        try (var files = Files.list(DATA.resolve("litany")))
        {
            for (var file : files.toList())
            {
                var litany = id(file.getFileName().toString().replace(".json", ""));
                assertThat(TREE.values().stream().anyMatch(research -> research.litanies().contains(litany))).as("research teaching %s", litany).isTrue();
            }
        }
    }

    @Test
    void bossLitaniesAreDrawnFromContraptions()
    {
        var pool = Blueprints.pool(TREE);
        for (var name : List.of("funerary_flame", "bile", "dragoon_beam"))
        {
            var research = TREE.get(id(name));
            assertThat(research.blueprint()).as(name).contains(id(name));
            assertThat(research.litanies()).as(name).containsExactly(id(name));
            assertThat(research.constellation()).as(name).isEqualTo(Constellation.RUNES);
            assertThat(pool).contains(id(name));
        }
    }

    @Test
    void eachBossFavoursALitanyInThePool()
    {
        assertThat(Blueprints.pool(TREE)).contains(Blueprints.FUNERARY_FLAME, Blueprints.BILE, Blueprints.DRAGOON_BEAM);
    }
}
