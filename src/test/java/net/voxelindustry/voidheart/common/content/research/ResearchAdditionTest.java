package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What an addition to an existing research may say, and that laying it over the tree only ever adds.
 */
class ResearchAdditionTest
{
    private static final Identifier LANTERN = Identifier.fromNamespaceAndPath("voidheart", "azurium_lantern");

    private static Identifier addon(String path)
    {
        return Identifier.fromNamespaceAndPath("addon", path);
    }

    private static DataResult<ResearchAddition> read(String json)
    {
        return ResearchAddition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static Research research(String more)
    {
        return Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 2, "constellation": "rites", "icon": "voidheart:azurium_lantern", "insight_cost": 6, "knowledge_cost": 200,
                 "knowledge_per_second": 0.75, "requires": ["voidheart:void_energy"], "strain": 3, "unlocks": ["voidheart:azurium_lantern"],
                 "recipes": ["voidheart:azurium_lantern"], "passive_bonus": 0.5, "golden": 2, "column_limit": 4%s}""".formatted(more))).getOrThrow();
    }

    private static Research with(Research research, String... additions)
    {
        var tree = new HashMap<>(Map.of(LANTERN, research));
        ResearchAddition.addTo(tree, List.of(additions).stream().map(json -> read(json).getOrThrow()).toList());
        assertThat(tree).containsOnlyKeys(LANTERN);
        return tree.get(LANTERN);
    }

    @Test
    void anAdditionJoinsWhatTheResearchGives()
    {
        var added = with(research(""), """
                {"research": "voidheart:azurium_lantern", "unlocks": ["addon:lamp"], "recipes": ["addon:lamp"], "pages": ["addon:oil"], "grants": ["addon:wick"],
                 "litanies": ["addon:glow"], "glyphs": ["fiery"], "passive_bonus": 0.25, "column_capacity": 10, "cogitant_rate": 0.1}""");

        assertThat(added.unlocks()).containsExactly(LANTERN, addon("lamp"));
        assertThat(added.recipes()).containsExactly(LANTERN, addon("lamp"));
        assertThat(added.grants()).containsExactly(addon("wick"));
        assertThat(added.pages()).containsExactly(addon("oil"), addon("wick"));
        assertThat(added.litanies()).containsExactly(addon("glow"));
        assertThat(added.glyphs()).containsExactly(Glyph.FIERY);
        assertThat(added.passiveBonus()).isEqualTo(0.75);
        assertThat(added.columnCapacity()).isEqualTo(10);
        assertThat(added.cogitantRate()).isEqualTo(0.1);
    }

    @Test
    void everythingElseStaysTheResearchsOwn()
    {
        var own = research("""
                , "offerings": [{"item": "voidheart:rubrum", "count": 2}], "hidden_until": ["voidheart:grafting"], "blueprint": "voidheart:lamp", "beacon": true""");
        // Giving only what it already gives, an addition must leave every other field as it was
        assertThat(with(own, "{\"research\": \"voidheart:azurium_lantern\", \"unlocks\": [\"voidheart:azurium_lantern\"]}")).isEqualTo(own);
    }

    @Test
    void additionsToOneResearchStack()
    {
        var added = with(research(""),
                "{\"research\": \"voidheart:azurium_lantern\", \"unlocks\": [\"addon:lamp\"], \"passive_bonus\": 0.5}",
                "{\"research\": \"voidheart:azurium_lantern\", \"unlocks\": [\"addon:lamp\", \"other:lamp\"], \"passive_bonus\": 0.5}");

        assertThat(added.unlocks()).containsExactly(LANTERN, addon("lamp"), Identifier.fromNamespaceAndPath("other", "lamp"));
        assertThat(added.passiveBonus()).isEqualTo(1.5);
    }

    @Test
    void whatItUnlocksIsNotShownAgain()
    {
        var added = with(research(""),
                "{\"research\": \"voidheart:azurium_lantern\", \"grants\": [\"voidheart:azurium_lantern\"], \"pages\": [\"voidheart:azurium_lantern\"]}");

        assertThat(added.grants()).isEmpty();
        assertThat(added.pages()).isEmpty();
    }

    @Test
    void whatItGrantsIsNotUnlockedToo()
    {
        var added = with(research(", \"grants\": [\"addon:wick\"]"), "{\"research\": \"voidheart:azurium_lantern\", \"unlocks\": [\"addon:wick\", \"addon:lamp\"]}");

        assertThat(added.unlocks()).containsExactly(LANTERN, addon("lamp"));
        assertThat(added.grants()).containsExactly(addon("wick"));
    }

    @Test
    void aRecipeStaysWithTheResearchAlreadyNamingIt()
    {
        // First by id, so naming the lantern's recipe too would take its lock
        var first = addon("first");
        var bare = Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 1, "constellation": "rites", "icon": "voidheart:azurium_lantern", "insight_cost": 1, "knowledge_cost": 1, "knowledge_per_second": 1}""")).getOrThrow();
        var tree = new HashMap<>(Map.of(LANTERN, research(""), first, bare));
        ResearchAddition.addTo(tree, List.of(read("{\"research\": \"addon:first\", \"recipes\": [\"voidheart:azurium_lantern\", \"addon:lamp\"]}").getOrThrow()));

        assertThat(tree.get(first).recipes()).containsExactly(addon("lamp"));
        assertThat(tree.get(LANTERN).recipes()).containsExactly(LANTERN);
    }

    @Test
    void aRecipeTwoAdditionsNameStaysWithTheFirst()
    {
        var other = addon("other");
        var tree = new HashMap<>(Map.of(LANTERN, research(""), other, research("")));
        ResearchAddition.addTo(tree, List.of(
                // Added to nothing, so it keeps nothing from those after it
                read("{\"research\": \"other:nowhere\", \"recipes\": [\"addon:lamp\"]}").getOrThrow(),
                read("{\"research\": \"voidheart:azurium_lantern\", \"recipes\": [\"addon:lamp\"]}").getOrThrow(),
                read("{\"research\": \"addon:other\", \"recipes\": [\"addon:lamp\", \"addon:oil\"]}").getOrThrow()));

        assertThat(tree.get(LANTERN).recipes()).containsExactly(LANTERN, addon("lamp"));
        assertThat(tree.get(other).recipes()).containsExactly(LANTERN, addon("oil"));
    }

    @Test
    void anAdditionToAMissingResearchIsSkipped()
    {
        var own = research("");
        assertThat(with(own, "{\"research\": \"other:nowhere\", \"unlocks\": [\"addon:lamp\"]}")).isEqualTo(own);
    }

    @Test
    void anAdditionMustGiveSomethingAndNeverTakeAway()
    {
        assertThat(read("{\"research\": \"voidheart:azurium_lantern\"}").error()).isPresent();
        assertThat(read("{\"research\": \"voidheart:azurium_lantern\", \"unlock\": [\"addon:lamp\"]}").error()).isPresent();
        assertThat(read("{\"unlocks\": [\"addon:lamp\"]}").error()).isPresent();
        assertThat(read("{\"research\": \"voidheart:azurium_lantern\", \"passive_bonus\": -1}").error()).isPresent();
    }
}
