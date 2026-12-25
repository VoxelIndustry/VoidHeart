package net.voxelindustry.voidheart.common.content.rune.complex;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ComplexPatternsTest
{
    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static JsonObject json(String path) throws IOException
    {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources").resolve(path))).getAsJsonObject();
    }

    /** What a research and every research before it, those it stays hidden until included, teach, with all of those researches. */
    private static void taught(Identifier research, Set<Identifier> done, Set<String> glyphs) throws IOException
    {
        if (!done.add(research))
            return;
        var json = json("data/voidheart/voidheart/research/" + research.getPath() + ".json");
        if (json.has("glyphs"))
            json.getAsJsonArray("glyphs").forEach(glyph -> glyphs.add(glyph.getAsString()));
        for (var before : List.of("requires", "hidden_until"))
            if (json.has(before))
                for (var parent : json.getAsJsonArray(before))
                    taught(Identifier.parse(parent.getAsString()), done, glyphs);
    }

    private static List<ComplexPattern> everyPattern()
    {
        return Stream.concat(ComplexPatterns.all().stream(), ComplexPatterns.found().stream()).toList();
    }

    /** Whoever a pattern is taught to must be able to lay it, but for the strain they bear. */
    @Test
    void everyPattern_isWithinReachOfWhoeverItsResearchTeaches() throws IOException
    {
        for (var pattern : everyPattern())
        {
            var done = new HashSet<Identifier>();
            var glyphs = new HashSet<String>();
            for (var research : pattern.research())
                taught(research, done, glyphs);

            assertThat(ComplexRules.flaw(pattern.design(), ComplexRules.largest(done::contains), 85)).as("%s", pattern.id()).isNull();
            assertThat(glyphs).as("%s", pattern.id()).containsAll(pattern.glyphs().stream().map(Glyph::getSerializedName).toList());
        }
    }

    /** What Woven Runes teaches must not wait for a fourth graft: the crop farm weighs just what the third bears. */
    @Test
    void patternsOfWovenRunes_areBorneAtAttunementThree()
    {
        for (var path : List.of("item_line", "crop_farm", "kiln_line"))
            assertThat(ComplexPatterns.named(path).design().weight()).as(path).isLessThanOrEqualTo(Strain.tolerance(3));
    }

    @Test
    void everyPattern_isNamedAndSaysWhereEachRuneGoes() throws IOException
    {
        var text = json("assets/voidheart/lang/en_us.json");
        for (var pattern : everyPattern())
        {
            String key = "voidheart.pattern." + pattern.id().getPath();
            assertThat(text.has(key)).as(key).isTrue();
            assertThat(text.has(key + ".does")).as(key + ".does").isTrue();
            for (int rune = 1; rune <= pattern.design().size(); rune++)
                assertThat(text.has(key + ".rune." + rune)).as(key + ".rune." + rune).isTrue();
            assertThat(text.has(key + ".rune." + (pattern.design().size() + 1))).as(key).isFalse();
        }
    }

    /** The table and the client name a pattern by its place, sent in a word of 16 bits and a button's 6, so an order is never changed and few fit. */
    @Test
    void order_isTheOneTheTableNamesPatternsBy()
    {
        assertThat(ComplexPatterns.all().stream().map(pattern -> pattern.id().getPath()).toList())
                .startsWith("smelter", "item_line", "crop_farm", "tree_farm", "quarry").doesNotHaveDuplicates().hasSizeLessThanOrEqualTo(15);
        assertThat(ComplexPatterns.at(-1)).isNull();
        assertThat(ComplexPatterns.at(ComplexPatterns.all().size())).isNull();
    }

    @Test
    void found_areListedApartSoNoPlaceMoves()
    {
        assertThat(ComplexPatterns.all()).doesNotContainAnyElementsOf(ComplexPatterns.found());
        for (var pattern : everyPattern())
            assertThat(ComplexPatterns.matching(pattern.design())).as("%s", pattern.id()).isSameAs(pattern);
    }

    @Test
    void rubbing_isTheKnownPatternOrOneOfItsOwn()
    {
        var kiln = ComplexPatterns.named("kiln_line");
        var own = kiln.design().toggled(0, 2);

        assertThat(RuneRubbings.pattern(new ComplexDesign(kiln.design().nodes(), kiln.design().edges().reversed()))).isSameAs(kiln);
        assertThat(RuneRubbings.pattern(own).design()).isEqualTo(own);
        assertThat(RuneRubbings.pattern(own).id().getPath()).isEqualTo("rubbing");
    }

    @Test
    void smelter_readsOnAFaceAlone()
    {
        var smelter = ComplexPatterns.named("smelter");

        assertThat(smelter.single()).isTrue();
        assertThat(RuneGrammar.reads(smelter.design().nodes().getFirst(), RuneCarrier.FACE)).isTrue();
    }

    @Test
    void matches_ignoresSerialsAndTheOrderEdgesWereDrawn()
    {
        var quarry = ComplexPatterns.named("quarry");
        var drawn = ComplexDesign.EMPTY.withNode(quarry.design().nodes().getFirst()).withoutNode(0);
        for (var rune : quarry.design().nodes())
            drawn = drawn.withNode(rune);
        for (var edge : quarry.design().edges().reversed())
            drawn = drawn.toggled(edge.from(), edge.to());

        assertThat(quarry.matches(drawn)).isTrue();
        assertThat(quarry.matches(drawn.toggled(0, 2))).isFalse();
        assertThat(quarry.matches(ComplexPatterns.named("tree_farm").design())).isFalse();
    }

    @Test
    void matches_whicheverGlyphWasSetFirstButNotInAnotherOrderOfRunes()
    {
        var line = ComplexPatterns.named("item_line");
        var nodes = line.design().nodes();
        var reset = nodes.stream().map(rune -> new Rune(rune.slate(), rune.placements().reversed())).toList();

        assertThat(reset).isNotEqualTo(nodes);
        assertThat(line.matches(new ComplexDesign(reset, line.design().edges()))).isTrue();
        assertThat(line.matches(new ComplexDesign(nodes.reversed(), line.design().edges()))).isFalse();
    }

    @Test
    void matches_aSlateOfAnySizeHoldingItsOneRune()
    {
        var rune = ComplexPatterns.named("smelter").design().nodes().getFirst();

        assertThat(ComplexPatterns.named("smelter").matches(new Rune(SlateSize.GREATER, rune.placements()))).isTrue();
        assertThat(ComplexPatterns.named("smelter").matches(Rune.blank(SlateSize.LESSER))).isFalse();
        assertThat(ComplexPatterns.named("item_line").matches(ComplexPatterns.named("item_line").design().nodes().getFirst())).isFalse();
    }

    @Test
    void price_isWhatGravingTheQuarryByHandTakes()
    {
        var design = ComplexPatterns.named("quarry").design();
        var price = GravingPrice.of(design);
        int ink = design.nodes().stream().flatMap(rune -> rune.placements().stream()).map(placement -> RuneBalance.cost(placement.glyph()))
                .filter(cost -> cost.payment() == RuneBalance.Payment.INK).mapToInt(RuneBalance.Cost::amount).sum();

        assertThat(price.slates()).isEqualTo(Map.of(SlateSize.GREATER, 2, SlateSize.LESSER, 2));
        assertThat(price.memoriam()).isEqualTo(4 * RuneBalance.TABLET_NODE_MEMORIAM);
        assertThat(price.ink()).isEqualTo(ink + 4 * RuneBalance.TABLET_NODE_INK);
        assertThat(price.essence()).isEqualTo(Map.of(Glyph.SUFFERING, 4 * RuneBalance.cost(Glyph.SUFFERING).amount()));
        assertThat(price.shards()).isEmpty();
        assertThat(price.corruption()).isZero();
    }
}
