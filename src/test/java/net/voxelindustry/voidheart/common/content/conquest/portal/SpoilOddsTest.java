package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SpoilOddsTest
{
    private static JsonObject table(String pools)
    {
        return JsonParser.parseString("{\"pools\":[" + pools + "]}").getAsJsonObject();
    }

    @Test
    void weightsAreSharesOfThePoolWhoseEmptyEntriesPayNothing()
    {
        var odds = SpoilOdds.of(table("""
                {"rolls": 1, "entries": [
                  {"type": "minecraft:item", "name": "minecraft:clay", "weight": 3, "modifier": {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}},
                  {"type": "minecraft:item", "name": "minecraft:bone"},
                  {"type": "minecraft:empty", "weight": 4}]}"""));
        assertThat(odds).containsExactly(new SpoilOdds(Identifier.withDefaultNamespace("clay"), 1, 4, 3 / 8F), new SpoilOdds(Identifier.withDefaultNamespace("bone"), 1, 1, 1 / 8F));
    }

    @Test
    void twoRollsAndTwoPoolsPayAnItemMoreOften()
    {
        var odds = SpoilOdds.of(table("""
                {"rolls": 2, "entries": [{"type": "minecraft:item", "name": "minecraft:clay"}, {"type": "minecraft:empty"}]},
                {"rolls": 1.0, "entries": [{"type": "minecraft:item", "name": "minecraft:clay", "modifier": [{"count": 2}]}, {"type": "minecraft:empty"}]}""")).getFirst();
        assertThat(odds.odds()).isCloseTo(7 / 8F, within(1e-5F));
        assertThat(odds.least()).isEqualTo(1);
        assertThat(odds.most()).isEqualTo(4);
    }

    @ParameterizedTest
    @EnumSource(Land.class)
    void everyLandPaysSomethingBeforeItIsDone(Land land) throws IOException
    {
        var written = Files.readString(Path.of("src/main/resources/data/voidheart/loot_table/conquest/land/" + land.name().toLowerCase(Locale.ROOT) + ".json"));
        var odds = SpoilOdds.of(JsonParser.parseString(written).getAsJsonObject());
        assertThat(odds).isNotEmpty().allSatisfy(paid -> assertThat(paid.odds()).isBetween(0.004F, 1F)).hasSizeLessThanOrEqualTo(18);
        assertThat(odds.stream().mapToDouble(SpoilOdds::odds).sum() * GateBalance.PAYS).isGreaterThanOrEqualTo(3);
    }
}
