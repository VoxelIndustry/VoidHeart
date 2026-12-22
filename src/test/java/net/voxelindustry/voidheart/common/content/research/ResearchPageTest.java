package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ResearchPageTest
{
    private static final Identifier ISLAND    = Identifier.fromNamespaceAndPath("voidheart", "island");
    private static final Identifier THRESHOLD = Identifier.fromNamespaceAndPath("voidheart", "threshold");
    private static final Identifier LATE      = Identifier.fromNamespaceAndPath("voidheart", "late");

    private static Research research(ResearchPage page, Constellation constellation, Identifier... requires)
    {
        return new Research(1, constellation, Identifier.withDefaultNamespace("stone"), 1, 1, 1, List.of(requires), 0, 0, 0, 0, List.of(), List.of()).onPage(page);
    }

    private static final Map<Identifier, Research> TREE = Map.of(
            ISLAND, research(ResearchPage.EYE, Constellation.RITES),
            THRESHOLD, research(ResearchPage.THRESHOLD, Constellation.NONE),
            LATE, research(ResearchPage.STAR, Constellation.RITES, THRESHOLD));

    @Test
    void eachFace_laysOutOnlyItsOwnIslands()
    {
        assertThat(ResearchPage.laidOut(TREE, ResearchPage.EYE)).containsOnlyKeys(ISLAND);
        assertThat(ResearchPage.laidOut(TREE, ResearchPage.STAR)).containsOnlyKeys(LATE);
        assertThat(ResearchPage.laidOut(TREE, ResearchPage.THRESHOLD)).isEmpty();
        assertThat(ResearchPage.thresholds(TREE)).containsOnlyKeys(THRESHOLD);
        assertThat(ResearchPage.THRESHOLD.face()).isEqualTo(ResearchPage.EYE);
    }

    @Test
    void star_opensOnceEveryThresholdIsFinished()
    {
        assertThat(ResearchPage.starOpen(TREE, List.of(ISLAND))).isFalse();
        assertThat(ResearchPage.starOpen(TREE, List.of(THRESHOLD))).isTrue();
        assertThat(ResearchPage.starOpen(Map.of(ISLAND, TREE.get(ISLAND)), List.of(ISLAND))).as("no threshold, no star").isFalse();
    }

    @Test
    void file_namingNoConstellationOrPage_isOnTheEyeOrInNone()
    {
        var plain = Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 1, "constellation": "rites", "icon": "minecraft:stone", "insight_cost": 1, "knowledge_cost": 1, "knowledge_per_second": 1}""")).getOrThrow();
        assertThat(plain.page()).isEqualTo(ResearchPage.EYE);
        assertThat(plain.constellation()).isEqualTo(Constellation.RITES);

        var threshold = Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 4, "page": "threshold", "icon": "minecraft:stone", "insight_cost": 1, "knowledge_cost": 1, "knowledge_per_second": 1}""")).getOrThrow();
        assertThat(threshold.page()).isEqualTo(ResearchPage.THRESHOLD);
        assertThat(threshold.constellation()).isEqualTo(Constellation.NONE);
        assertThat(threshold.constellation().isNamed()).isFalse();

        // Written back, neither is spelled out when it is the default
        var written = Research.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().getAsJsonObject();
        assertThat(written.has("page")).isFalse();
        var writtenThreshold = Research.CODEC.encodeStart(JsonOps.INSTANCE, threshold).getOrThrow().getAsJsonObject();
        assertThat(writtenThreshold.has("constellation")).isFalse();
        assertThat(writtenThreshold.get("page").getAsString()).isEqualTo("threshold");
    }

    @Test
    void file_namingNoConstellationOffTheThreshold_isRefused()
    {
        var island = Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 1, "icon": "minecraft:stone", "insight_cost": 1, "knowledge_cost": 1, "knowledge_per_second": 1}"""));
        assertThat(island.isError()).isTrue();
        var late = Research.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"tier": 1, "page": "star", "icon": "minecraft:stone", "insight_cost": 1, "knowledge_cost": 1, "knowledge_per_second": 1}"""));
        assertThat(late.isError()).isTrue();
    }
}
