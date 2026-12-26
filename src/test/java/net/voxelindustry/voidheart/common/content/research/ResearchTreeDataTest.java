package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks the shipped tree, whose numbers are all data and easily thrown out of balance.
 */
class ResearchTreeDataTest
{
    private static final Path DATA      = Path.of("src/main/resources/data/voidheart");
    private static final Path GENERATED = Path.of("src/main/generated/data/voidheart");

    private static final Identifier BOUNDLESS_ARCHIVE = Identifier.fromNamespaceAndPath("voidheart", "boundless_archive");


    private static final Map<Identifier, Research> TREE = new HashMap<>();

    @BeforeAll
    static void loadTree() throws IOException
    {
        try (var files = Files.list(DATA.resolve("voidheart/research")))
        {
            for (var file : files.toList())
            {
                var name = file.getFileName().toString().replace(".json", "");
                var json = JsonParser.parseString(Files.readString(file));
                TREE.put(Identifier.fromNamespaceAndPath("voidheart", name), Research.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
            }
        }
    }

    @Test
    void tree_hasUpToFourTiersPricedAsDesigned()
    {
        assertThat(TREE.values().stream().map(Research::tier).distinct()).contains(1, 2, 3).isSubsetOf(1, 2, 3, 4);

        TREE.forEach((id, research) ->
        {
            switch (research.tier())
            {
                case 1 -> assertThat(research.insightCost()).as("price of %s", id).isBetween(1, 2);
                // The way down to the dungeons is priced under its tier, so the golden path stays the quickest way into the mod
                case 2 -> assertThat(research.insightCost()).as("price of %s", id).isBetween(research.guide().isGolden() ? 3 : 6, 8);
                case 3 -> assertThat(research.insightCost()).as("price of %s", id).isGreaterThan(8);
                default ->
                {
                    // What lies on the star's face is paid in its constellation's breakthroughs, never insights
                    if (research.revealedByBreakthroughs())
                        assertThat(research.breakthroughCost()).as("breakthroughs of %s", id).isBetween(1, 3);
                    else
                        assertThat(research.insightCost()).as("price of %s", id).isBetween(72, 96);
                    assertThat(research.knowledgeCost()).as("knowledge of %s", id).isBetween(30_000D, 60_000D);
                    assertThat(research.knowledgePerSecond()).as("pace of %s", id).isBetween(5D, 6D);
                    assertThat(research.strain()).as("strain of %s", id).isBetween(95, 100);
                }
            }
        });
    }

    @Test
    void fourthTier_standsAboveEveryThirdTierResearch()
    {
        var third = TREE.values().stream().filter(research -> research.tier() == 3).toList();
        int insights = third.stream().mapToInt(Research::insightCost).max().orElseThrow();
        double knowledge = third.stream().mapToDouble(Research::knowledgeCost).max().orElseThrow();
        int strain = third.stream().mapToInt(Research::strain).max().orElseThrow();

        TREE.forEach((id, research) ->
        {
            if (research.tier() < 4)
                return;
            if (!research.revealedByBreakthroughs())
                assertThat(research.insightCost()).as("price of %s", id).isGreaterThan(insights);
            assertThat(research.knowledgeCost()).as("knowledge of %s", id).isGreaterThan(knowledge);
            assertThat(research.strain()).as("strain of %s", id).isGreaterThan(strain);
        });
    }

    @Test
    void offerings_areOnlyAskedInTheFourthTier()
    {
        TREE.forEach((id, research) ->
        {
            if (research.tier() < 4)
                assertThat(research.offerings()).as("offerings of %s", id).isEmpty();
        });
    }

    @Test
    void saltRite_isFoundThroughEitherSaltDungeon()
    {
        var saltRite = TREE.get(Identifier.fromNamespaceAndPath("voidheart", "salt_rite"));
        var completed = List.of(Identifier.fromNamespaceAndPath("voidheart", "tria_prima"));

        assertThat(saltRite.isDiscoverable(completed, List.of(), List.of())).isFalse();
        // The Still Depths' silt, or any salt block of the Salt Pits
        for (var clue : List.of("abyssal_silt", "rock_salt", "cut_salt", "carved_salt", "salt_bricks", "salt_brick_stairs", "salt_brick_slab", "salt_brick_wall",
                "salt_pillar", "salt_glow"))
            assertThat(saltRite.isDiscoverable(completed, List.of(), List.of(Identifier.fromNamespaceAndPath("voidheart", clue)))).as(clue).isTrue();
    }

    @Test
    void wayDown_keepsItsReducedInsightPrices()
    {
        assertThat(TREE.get(id("shatter_forge")).insightCost()).isEqualTo(4);
        assertThat(TREE.get(id("void_energy")).insightCost()).isEqualTo(4);
        assertThat(TREE.get(id("armillary")).insightCost()).isEqualTo(3);
    }

    @Test
    void tree_requirementsAllExistAndRootsAreInFirstTier()
    {
        TREE.forEach((id, research) ->
        {
            assertThat(TREE.keySet()).as("requirements of %s", id).containsAll(research.requires());
            assertThat(TREE.keySet()).as("what hides %s", id).containsAll(research.hiddenUntil());
            // A root hidden until something late is done is as late as what hides it
            if (research.requires().isEmpty() && research.hiddenUntil().isEmpty())
                assertThat(research.tier()).as("tier of root %s", id).isEqualTo(1);
        });
    }

    @Test
    void tree_everyConstellationHasResearch()
    {
        var pages = TREE.values().stream().filter(research -> research.constellation().isNamed())
                .collect(Collectors.groupingBy(Research::constellation, Collectors.mapping(Research::page, Collectors.toSet())));
        assertThat(pages.keySet()).containsAll(Constellation.BUILT_IN);
        // Past the mod's own on the eye's map, a constellation is the star's alone, and has a look of its own
        pages.forEach((constellation, on) ->
        {
            if (Constellation.BUILT_IN.contains(constellation))
                return;
            assertThat(on).as("pages of %s", constellation).containsOnly(ResearchPage.STAR);
            assertThat(DATA.resolve("voidheart/constellation/" + constellation.id().getPath() + ".json")).as("look of %s", constellation).exists();
        });
    }

    @Test
    void threshold_standsAloneOverTheEyeOnceTheShoresAreReached()
    {
        var thresholds = ResearchPage.thresholds(TREE);
        assertThat(thresholds).containsOnlyKeys(id("rubicon"));
        var threshold = thresholds.get(id("rubicon"));
        assertThat(threshold.constellation()).isEqualTo(Constellation.NONE);
        assertThat(threshold.requires()).as("nothing on the map leads to it").isEmpty();
        assertThat(threshold.blueprint()).contains(Blueprints.RUBICON);
        assertThat(Blueprints.STUDIED).contains(threshold.blueprint().orElseThrow());
        assertThat(threshold.hiddenUntil()).containsExactly(id("the_shores"));
        // Only what stands over the eye is in no constellation
        TREE.forEach((id, research) -> assertThat(research.constellation() == Constellation.NONE).as("constellation of %s", id)
                .isEqualTo(research.page() == ResearchPage.THRESHOLD));
    }

    /** A design taught in play under another id than its research asks for never reveals it, and contraptions offer it instead. */
    @Test
    void blueprints_taughtInPlayAreEachAskedForByAResearch()
    {
        assertThat(Blueprints.all(TREE)).containsAll(Blueprints.STUDIED);
    }

    @Test
    void blueprints_areAllNamedAndDescribed() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        assertThat(Blueprints.all(TREE)).allSatisfy(blueprint ->
                assertThat(lang.keySet()).contains(Blueprints.nameKey(blueprint), Blueprints.loreKey(blueprint)));
    }

    @Test
    void starFace_onlyOpensOnceTheThresholdIsFinished()
    {
        assertThat(ResearchPage.starOpen(TREE, List.of(id("the_shores")))).isFalse();
        assertThat(ResearchPage.starOpen(TREE, List.of(id("the_shores"), id("rubicon")))).isTrue();
        // What lies on the star's face hangs from the threshold or from itself, so nothing there shows before the star can be turned to
        var star = ResearchPage.laidOut(TREE, ResearchPage.STAR);
        star.keySet().forEach(id -> assertThat(alwaysBefore(id)).as("what comes before %s", id).contains(id("rubicon")));
    }

    @Test
    void tree_lockedRecipesAllExist()
    {
        TREE.forEach((id, research) -> research.recipes().forEach(recipe ->
        {
            var path = "recipe/" + recipe.getPath() + ".json";
            assertThat(Files.exists(DATA.resolve(path)) || Files.exists(GENERATED.resolve(path))).as("recipe %s of %s", recipe, id).isTrue();
        }));
    }

    /**
     * Clients are not told recipes, so what a research shows as unlocked is written beside them and has to keep up.
     */
    @Test
    void tree_unlocksNameWhatItsRecipesMake() throws IOException
    {
        for (var entry : TREE.entrySet())
        {
            var made = new HashSet<String>();
            for (var recipe : entry.getValue().recipes())
            {
                var item = madeBy(recipe);
                if (item != null)
                    made.add(item);
            }

            assertThat(entry.getValue().unlocks().stream().map(Identifier::toString)).as("unlocks of %s", entry.getKey()).containsExactlyInAnyOrderElementsOf(made);
        }
    }

    /**
     * An altar recipe with no output gives back a block entity's own item through its first input, as the Void Heart does. One that transforms its catalyst
     * without changing its item, as a sin infusion does, makes nothing new.
     */
    private static String madeBy(Identifier recipe) throws IOException
    {
        var path = "recipe/" + recipe.getPath() + ".json";
        var file = Files.exists(DATA.resolve(path)) ? DATA.resolve(path) : GENERATED.resolve(path);
        var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();

        if (json.has("result"))
            return json.getAsJsonObject("result").get("id").getAsString();

        var outputs = json.getAsJsonObject("outputs").getAsJsonArray("minecraft:itemstack");
        if (outputs != null)
        {
            var output = outputs.get(0).getAsJsonObject();
            return output.has("item") ? output.get("item").getAsString() : null;
        }
        return json.getAsJsonObject("inputs").getAsJsonArray("minecraft:itemstack").get(0).getAsJsonObject().get("item").getAsString();
    }

    /**
     * Each reagent an organ takes is granted by the research that teaches its part, read from where the reagent is registered.
     */
    @Test
    void tree_grantsEachReagentWithItsPart() throws IOException
    {
        var content = Files.readString(Path.of("src/main/java/net/voxelindustry/voidheart/common/content/abomination/AbominationContent.java"));
        var reagent = java.util.regex.Pattern.compile("registerItem\\(\"([a-z_]+)\", properties -> new ReagentItem\\(properties, AbominationPart\\.([A-Z_]+)\\)").matcher(content);
        var granted = new HashMap<Identifier, Identifier>();
        TREE.forEach((id, research) -> research.grants().forEach(item -> granted.put(item, id)));
        int reagents = 0;
        while (reagent.find())
        {
            var item = Identifier.fromNamespaceAndPath("voidheart", reagent.group(1));
            var part = net.voxelindustry.voidheart.common.content.abomination.AbominationPart.valueOf(reagent.group(2));
            assertThat(granted.get(item)).as("research granting %s", item).isEqualTo(part.research());
            reagents++;
        }
        // Every part but the graft, which is paid with a scion of the strain it grows
        assertThat(reagents).isEqualTo(net.voxelindustry.voidheart.common.content.abomination.AbominationPart.values().length - 1);
    }

    /**
     * Whatever a research unlocks or describes can be clicked on, so it needs something to say.
     */
    @Test
    void tree_everyUnlockHasAPage() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();

        for (var research : TREE.values())
        {
            for (var unlock : research.unlocks())
                assertThat(lang.has("voidheart.page." + unlock.getPath())).as("page of %s", unlock).isTrue();
            for (var page : research.pages())
                assertThat(lang.has("voidheart.page." + page.getPath())).as("page of %s", page).isTrue();
        }
    }

    /**
     * A page described without being made belongs to one research alone, never one that also makes it, and names an item the mod has.
     */
    @Test
    void tree_describesEachPageOnceAndOnlyRealItems()
    {
        var described = new HashSet<Identifier>();
        var unlocked = TREE.values().stream().flatMap(research -> research.unlocks().stream()).collect(java.util.stream.Collectors.toSet());

        for (var entry : TREE.entrySet())
        {
            for (var page : entry.getValue().pages())
            {
                assertThat(described.add(page)).as("%s is described by more than one research", page).isTrue();
                assertThat(unlocked).as("%s describes %s, which a research already unlocks", entry.getKey(), page).doesNotContain(page);
                assertThat(Files.exists(Path.of("src/main/generated/assets/voidheart/items/" + page.getPath() + ".json"))
                           || Files.exists(Path.of("src/main/resources/assets/voidheart/items/" + page.getPath() + ".json")))
                        .as("%s describes %s, which is no item", entry.getKey(), page).isTrue();
            }
        }
    }

    /**
     * A mention of a research that does not exist would read as a raw key instead of a link.
     */
    @Test
    void texts_onlyMentionResearchesThatExist() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        var mention = java.util.regex.Pattern.compile("\\[\\[([a-z0-9_]+)]]");

        for (var entry : lang.entrySet())
        {
            var matcher = mention.matcher(entry.getValue().getAsString());
            while (matcher.find())
                assertThat(TREE).as("%s mentions %s", entry.getKey(), matcher.group(1)).containsKey(Identifier.fromNamespaceAndPath("voidheart", matcher.group(1)));
        }
    }

    /**
     * A mention of an item links to its page, which only what a research unlocks or describes has.
     */
    @Test
    void texts_onlyMentionItemsWithPages() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        var mention = java.util.regex.Pattern.compile("\\{\\{([a-z0-9_]+)}}");
        var unlocked = TREE.values().stream().flatMap(research -> java.util.stream.Stream.concat(research.unlocks().stream(), research.pages().stream())).toList();

        for (var entry : lang.entrySet())
        {
            var matcher = mention.matcher(entry.getValue().getAsString());
            while (matcher.find())
                assertThat(unlocked).as("%s mentions %s", entry.getKey(), matcher.group(1)).contains(Identifier.fromNamespaceAndPath("voidheart", matcher.group(1)));
        }
    }

    /**
     * Mouse buttons are shown as icons from the controls font wherever the repository explains something.
     */
    @Test
    void texts_showMouseButtonsAsIcons() throws IOException
    {
        var lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();

        for (var entry : lang.entrySet())
        {
            if (entry.getKey().startsWith("voidheart.page.") || entry.getKey().startsWith("voidheart.scene."))
                assertThat(entry.getValue().getAsString().toLowerCase(java.util.Locale.ROOT)).as(entry.getKey()).doesNotContain("right-click", "left-click", "middle-click");
        }
    }

    @Test
    void tree_neverLocksWhatARepositoryIsMadeOf()
    {
        var locked = TREE.values().stream().flatMap(research -> research.recipes().stream()).map(Identifier::getPath).toList();

        assertThat(locked).doesNotContain("void_pillars", "voidstone_bricks");
    }



    @Test
    void boundlessArchive_holdsNoPlainCapacityAndWaitsForTheCradle()
    {
        var archive = TREE.get(BOUNDLESS_ARCHIVE);
        assertThat(archive.columnCapacity()).isZero();
        assertThat(archive.hiddenUntil()).contains(Identifier.fromNamespaceAndPath("voidheart", "crystal_cradle"));
    }

    /**
     * The Underway is reached through the key alone, so its research must come into sight from the Core a Dragoon leaves and never from a contraption.
     */
    @Test
    void underwayKey_waitsForAKernacianCoreAndIsNeverOffered()
    {
        var key = TREE.get(Identifier.fromNamespaceAndPath("voidheart", "underway_key"));
        assertThat(key.constellation()).isEqualTo(Constellation.ARTIFICES);
        assertThat(key.blueprint()).contains(Blueprints.UNDERWAY_KEY);
        assertThat(key.unlocks()).contains(Identifier.fromNamespaceAndPath("voidheart", "underway_key"));
        assertThat(Blueprints.pool(TREE))
                .doesNotContain(Blueprints.UNDERWAY_KEY);
    }

    /**
     * Every rite of the altar is taught, so nothing built at it goes without a page or a place in the tree.
     */
    @Test
    void tree_locksEveryAltarRite() throws IOException
    {
        var locked = TREE.values().stream().flatMap(research -> research.recipes().stream()).map(Identifier::toString).collect(Collectors.toSet());

        for (var recipe : recipes().keySet())
            if (recipe.startsWith("voidheart:altar/"))
                assertThat(locked).as("research teaching %s", recipe).contains(recipe);
    }

    /**
     * A recipe needing an ingredient that only another research teaches must wait for that research. Requirements are met by any one of them, so only
     * what every way to a research passes through counts, and what is found in the world never waits.
     */
    @Test
    void tree_neverTeachesARecipeBeforeItsIngredients() throws IOException
    {
        var recipes = recipes();
        var lockOf = new HashMap<String, Set<Identifier>>();
        TREE.forEach((id, research) -> research.recipes().forEach(recipe -> lockOf.computeIfAbsent(recipe.toString(), key -> new HashSet<>()).add(id)));

        var madeBy = new HashMap<String, List<String>>();
        recipes.forEach((id, json) -> outputsOf(json).forEach(item -> madeBy.computeIfAbsent(item, key -> new ArrayList<>()).add(id)));
        var found = foundInWorld();

        var problems = new ArrayList<String>();
        TREE.forEach((id, research) ->
        {
            var before = alwaysBefore(id);
            for (var recipe : research.recipes())
            {
                var json = recipes.get(recipe.toString());
                if (json == null)
                    continue;
                for (var ingredient : inputsOf(json))
                {
                    var sources = madeBy.getOrDefault(ingredient, List.of());
                    if (found.contains(ingredient) || sources.isEmpty() || sources.stream().anyMatch(source -> !lockOf.containsKey(source)))
                        continue;
                    if (sources.stream().flatMap(source -> lockOf.get(source).stream()).noneMatch(before::contains))
                        problems.add(id + " teaches " + recipe + " before " + ingredient);
                }
            }
        });
        assertThat(problems).isEmpty();
    }

    /** Where what is found below is first found, reached once that research is done. */
    private static final Map<String, Identifier> FOUND_BELOW_IN = Map.of("voidheart:kernacian_core", id("daedalus"));
    private static final Identifier              BELOW          = id("armillary");

    /** Researches shown though some of their rites wait on what is found below, which their page marks as not yet found. */
    private static final Map<Identifier, Set<String>> PARTLY_MAKEABLE = Map.of(
            id("avenging_reach"), Set.of("voidheart:altar/avenging_reach_2", "voidheart:altar/avenging_reach_3", "voidheart:altar/avenging_reach_4"),
            id("void_husbandry"), Set.of("voidheart:altar/experience_skull"),
            id("kindred_oils"), Set.of("voidheart:athanor/kernacian_oil"),
            // Kneaded earth is worked with abyssal silt; flesh and metal makers rise through the ranks without it
            id("second_rank"), Set.of("voidheart:kneaded_earth_from_clay"),
            // Bulwark Elixir is made from what the surface gives
            id("quicksilver_rite"), Set.of("voidheart:athanor/ember_draught", "voidheart:athanor/stillwater", "voidheart:athanor/insight_elixir",
                    "voidheart:athanor/clarity_draught"));

    /**
     * A research needing what is found only below must carry one of those items as its clue, or follow one that does, or come from a blueprint, itself
     * found below. Researching the way there is not enough. What is found deeper still, such as a Kernacian Core, must also wait for the research that
     * reaches it. Otherwise it would offer what cannot be made yet.
     */
    @Test
    void tree_neverOffersWhatIsFoundBelowBeforeItsPlace() throws IOException
    {
        var below = tagValues("found_below");
        var recipes = recipes();
        var problems = new ArrayList<String>();
        TREE.forEach((id, research) ->
        {
            var before = alwaysBefore(id);
            // A clue held for anything on every way to it, or a blueprint learned there, shows the player has been below
            // A clue list only shows the player has been below when every one of its items is found there: any one of them reveals the research
            boolean clued = before.stream().map(TREE::get).anyMatch(step -> !step.guide().clues().isEmpty()
                                                                             && step.guide().clues().stream().map(Identifier::toString).allMatch(below::contains));
            boolean blueprinted = before.stream().map(TREE::get).anyMatch(step -> step.blueprint().isPresent());
            for (var recipe : research.recipes())
            {
                var json = recipes.get(recipe.toString());
                if (json == null || PARTLY_MAKEABLE.getOrDefault(id, Set.of()).contains(recipe.toString()))
                    continue;
                for (var ingredient : inputsOf(json))
                {
                    if (!below.contains(ingredient) || blueprinted)
                        continue;
                    // Researching the way there is not enough: the player may not have gone yet, so it waits as a shadow until something from there is held
                    var place = FOUND_BELOW_IN.getOrDefault(ingredient, BELOW);
                    if (!clued || !place.equals(BELOW) && !before.contains(place))
                        problems.add(id + " offers " + recipe + " before " + ingredient + " has been found");
                }
            }
        });
        assertThat(problems).isEmpty();
    }

    /** What only the Shatter Forge makes waits for the forge, though the dungeons' chests hold some of it too. */
    @Test
    void tree_neverOffersWhatTheForgeMakesBeforeTheForge() throws IOException
    {
        var recipes = recipes();
        var madeBy = new HashMap<String, List<String>>();
        recipes.forEach((recipe, json) -> outputsOf(json).forEach(item -> madeBy.computeIfAbsent(item, key -> new ArrayList<>()).add(recipe)));
        var forge = id("shatter_forge");

        var problems = new ArrayList<String>();
        TREE.forEach((id, research) ->
        {
            var before = alwaysBefore(id);
            for (var recipe : research.recipes())
            {
                var json = recipes.get(recipe.toString());
                if (json == null || PARTLY_MAKEABLE.getOrDefault(id, Set.of()).contains(recipe.toString()) || research.blueprint().isPresent())
                    continue;
                for (var ingredient : inputsOf(json))
                {
                    var sources = madeBy.getOrDefault(ingredient, List.of());
                    boolean forgeOnly = !sources.isEmpty() && sources.stream().allMatch(source -> "voidheart:shatter_forge".equals(recipes.get(source).get("type").getAsString()));
                    if (forgeOnly && !before.contains(forge))
                        problems.add(id + " offers " + recipe + " before the forge makes " + ingredient);
                }
            }
        });
        assertThat(problems).isEmpty();
    }

    private static Set<String> tagValues(String tag) throws IOException
    {
        var json = JsonParser.parseString(Files.readString(DATA.resolve("tags/item/" + tag + ".json"))).getAsJsonObject();
        var values = new HashSet<String>();
        json.getAsJsonArray("values").forEach(value -> values.add(value.getAsString()));
        return values;
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    /**
     * Researches done before this one on every way to it: what hides it, and what all of its requirements have in common.
     */
    private static Set<Identifier> alwaysBefore(Identifier id)
    {
        var research = TREE.get(id);
        var before = new HashSet<Identifier>();
        before.add(id);
        // A design studied from a Kernacian Core does not wait for the Daedalus: a covenant mate can hand the Core over
        research.hiddenUntil().forEach(hider -> before.addAll(alwaysBefore(hider)));
        Set<Identifier> shared = null;
        for (var required : research.requires())
        {
            var chain = alwaysBefore(required);
            if (shared == null)
                shared = chain;
            else
                shared.retainAll(chain);
        }
        if (shared != null)
            before.addAll(shared);
        return before;
    }

    private static Map<String, JsonObject> recipes() throws IOException
    {
        var recipes = new HashMap<String, JsonObject>();
        for (var root : List.of(DATA.resolve("recipe"), GENERATED.resolve("recipe")))
        {
            try (var files = Files.walk(root))
            {
                for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
                {
                    var name = root.relativize(file).toString().replace('\\', '/').replace(".json", "");
                    recipes.put("voidheart:" + name, JsonParser.parseString(Files.readString(file)).getAsJsonObject());
                }
            }
        }
        return recipes;
    }

    /**
     * Items dropped by mobs, chests or blocks other than their own.
     */
    private static Set<String> foundInWorld() throws IOException
    {
        // Crystal bundles grow in every pocket and dungeon and come away whole, though no loot table names them
        var found = new HashSet<String>();
        for (var kind : List.of("azurium", "rubrum", "memoriam"))
            for (var size : List.of("small", "medium", "large"))
                found.add("voidheart:" + size + "_" + kind + "_bundle");
        for (var root : List.of(DATA.resolve("loot_table"), GENERATED.resolve("loot_table")))
        {
            try (var files = Files.walk(root))
            {
                for (var file : files.filter(path -> path.toString().endsWith(".json")).toList())
                {
                    var name = root.relativize(file).toString().replace('\\', '/').replace(".json", "");
                    var items = new HashSet<String>();
                    collectItems(JsonParser.parseString(Files.readString(file)), items);
                    if (name.startsWith("blocks/"))
                        items.remove("voidheart:" + name.substring("blocks/".length()));
                    found.addAll(items);
                }
            }
        }
        return found;
    }

    private static Set<String> outputsOf(JsonObject recipe)
    {
        var items = new HashSet<String>();
        if (recipe.has("outputs"))
            collectItems(recipe.get("outputs"), items);
        else if (recipe.has("result"))
            collectItems(recipe.get("result"), items);
        return items;
    }

    private static Set<String> inputsOf(JsonObject recipe)
    {
        var items = new HashSet<String>();
        for (var key : List.of("inputs", "key", "ingredients", "ingredient"))
            if (recipe.has(key))
                collectItems(recipe.get(key), items);
        return items;
    }

    private static void collectItems(JsonElement element, Set<String> items)
    {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() && element.getAsString().startsWith("voidheart:"))
            items.add(element.getAsString());
        else if (element.isJsonArray())
            element.getAsJsonArray().forEach(child -> collectItems(child, items));
        else if (element.isJsonObject())
            element.getAsJsonObject().entrySet().stream().filter(entry -> !entry.getKey().equals("identifier")).forEach(entry -> collectItems(entry.getValue(), items));
    }
}
