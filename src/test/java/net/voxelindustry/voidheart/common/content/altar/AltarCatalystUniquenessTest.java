package net.voxelindustry.voidheart.common.content.altar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * No two altar recipes share a catalyst, so setting an item down names one rite. Only the rites taking a whole tag, such as a sin for any weapon, may share
 * theirs, and the player chooses among those at the altar. The Shatter Forge holds to the same rule for its inputs.
 */
class AltarCatalystUniquenessTest
{
    private static final Path ALTAR_RECIPES = Path.of("src/main/generated/data/voidheart/recipe/altar");
    private static final Path FORGE_RECIPES = Path.of("src/main/generated/data/voidheart/recipe/shatterforge");

    @Test
    void itemCatalysts_areNeverShared() throws IOException
    {
        assertNoneShared(ALTAR_RECIPES);
    }

    @Test
    void forgeInputs_areNeverShared() throws IOException
    {
        assertNoneShared(FORGE_RECIPES);
    }

    private static void assertNoneShared(Path folder) throws IOException
    {
        Map<String, List<String>> byCatalyst = new TreeMap<>();
        try (Stream<Path> files = Files.list(folder))
        {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
            {
                var recipe = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (!recipe.has("inputs"))
                    continue;
                JsonObject catalyst = recipe.getAsJsonObject("inputs").getAsJsonArray("minecraft:itemstack").get(0).getAsJsonObject();
                if (catalyst.has("tag"))
                    continue;
                byCatalyst.computeIfAbsent(catalyst.toString(), key -> new ArrayList<>()).add(file.getFileName().toString().replace(".json", ""));
            }
        }

        assertThat(byCatalyst).isNotEmpty();
        assertThat(byCatalyst.entrySet().stream().filter(entry -> entry.getValue().size() > 1).map(Map.Entry::toString).toList()).isEmpty();
    }
}
