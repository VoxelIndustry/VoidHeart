package net.voxelindustry.voidheart.common.content.altar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every altar rite a research of tier 3 or above unlocks drinks essence, and no earlier rite does but the few named in {@link #EARLY_DRAUGHTS}, read from the
 * research and the generated recipes.
 */
class AltarDraughtCoverageTest
{
    private static final Path RESEARCH = Path.of("src/main/resources/data/voidheart/voidheart/research");
    private static final Path ALTAR_RECIPES = Path.of("src/main/generated/data/voidheart/recipe/altar");
    /**
     * Early rites that make what vanilla only gives from mobs some players never find, paid in essence so they wait for the relays all the same.
     */
    private static final Set<String> EARLY_DRAUGHTS = Set.of("ender_pearl", "blaze_rod");

    private static JsonObject read(Path path)
    {
        try
        {
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        }
        catch (IOException e)
        {
            throw new AssertionError(path.toString(), e);
        }
    }

    private static Set<String> tierThreeAltarRecipes() throws IOException
    {
        var recipes = new TreeSet<String>();
        try (Stream<Path> files = Files.list(RESEARCH))
        {
            files.filter(file -> file.toString().endsWith(".json")).map(AltarDraughtCoverageTest::read)
                    .filter(research -> research.has("tier") && research.get("tier").getAsInt() >= 3 && research.has("recipes"))
                    .forEach(research -> research.getAsJsonArray("recipes").forEach(recipe ->
                    {
                        var id = recipe.getAsString();
                        if (id.startsWith("voidheart:altar/"))
                            recipes.add(id.substring("voidheart:altar/".length()));
                    }));
        }
        return recipes;
    }

    private static Set<String> drinkingRecipes() throws IOException
    {
        var recipes = new TreeSet<String>();
        try (Stream<Path> files = Files.list(ALTAR_RECIPES))
        {
            files.filter(file -> file.toString().endsWith(".json"))
                    .filter(file -> read(file).has("aspects"))
                    .forEach(file -> recipes.add(file.getFileName().toString().replace(".json", "")));
        }
        return recipes;
    }

    @Test
    void draughts_matchTheTierThreeRites() throws IOException
    {
        var tierThree = tierThreeAltarRecipes();

        assertThat(tierThree).isNotEmpty().doesNotContainAnyElementsOf(EARLY_DRAUGHTS);
        var expected = new TreeSet<>(tierThree);
        expected.addAll(EARLY_DRAUGHTS);
        assertThat(drinkingRecipes()).isEqualTo(expected);
    }

    private static final String EVERY_ESSENCE = "creation_thread";

    @Test
    void draughts_eachTakeOneLeyAspect_andOfferingWhereExperienceWas() throws IOException
    {
        var aspects = new HashSet<String>();
        for (var recipe : drinkingRecipes())
        {
            var drunk = read(ALTAR_RECIPES.resolve(recipe + ".json")).getAsJsonObject("aspects");
            // The one rite that drinks every essence there is, as a world is made of all of them
            if (recipe.equals(EVERY_ESSENCE))
            {
                assertThat(drunk.keySet()).as(recipe).containsExactlyInAnyOrder("voidheart:fiery", "voidheart:stillness", "voidheart:suffering",
                        "voidheart:contravoid", "voidheart:void", "voidheart:offering");
                continue;
            }
            // Offering stands in for the experience the rites once drank from skulls, beside their one ley aspect
            assertThat(drunk.keySet().stream().filter(aspect -> !aspect.equals("voidheart:offering")).count()).as(recipe).isLessThanOrEqualTo(1);
            assertThat(drunk.size()).as(recipe).isPositive();
            drunk.entrySet().forEach(entry -> assertThat(entry.getValue().getAsInt()).as(recipe).isPositive());
            aspects.addAll(drunk.keySet());
        }
        assertThat(aspects).containsExactlyInAnyOrder("voidheart:fiery", "voidheart:stillness", "voidheart:suffering", "voidheart:contravoid",
                "voidheart:void", "voidheart:offering");
    }
}
