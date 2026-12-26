package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.RecipeSheet;
import net.voxelindustry.voidheart.common.content.research.Research;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ReadingDestinationTest
{
    private static final Identifier ALTAR_RITE = ResearchTrees.id("altar_rite");
    private static final Identifier SECRET     = ResearchTrees.id("secret");
    private static final Identifier FORGE      = ResearchTrees.id("shatter_forge");

    private static final Identifier VOID_ALTAR = ResearchTrees.id("void_altar");
    private static final Identifier SHARD      = ResearchTrees.id("azurium_shard");
    private static final Identifier INGOT      = ResearchTrees.id("seething_steel_ingot");
    private static final Identifier IDOL       = ResearchTrees.id("idol");
    private static final Identifier DECOR      = ResearchTrees.id("rime_stone_bricks");

    private static Research research(List<Identifier> unlocks, List<Identifier> pages)
    {
        return new Research(1, Constellation.RITES, Identifier.withDefaultNamespace("stone"), 1, 1, 1, List.of(), 0, 0, 0, 0, unlocks, List.of()).describing(pages);
    }

    private static Map<Identifier, Research> tree()
    {
        var tree = new TreeMap<Identifier, Research>();
        tree.put(ALTAR_RITE, research(List.of(VOID_ALTAR), List.of(SHARD)));
        tree.put(FORGE, research(List.of(), List.of()));
        tree.put(SECRET, research(List.of(IDOL), List.of()));
        return tree;
    }

    private static RecipeSheet makes(Identifier item, Identifier research)
    {
        return new RecipeSheet(RecipeSheet.Kind.FORGE, List.of(), Optional.of(new RecipeSheet.Part(item, 1)), 0, Optional.of(research));
    }

    private static ReadingDestination read(Identifier item, Set<Identifier> hidden, RecipeSheet... sheets)
    {
        return ReadingDestination.of(item, tree(), List.of(sheets), hidden::contains);
    }

    @Test
    void anUnlockedItemOpensItsPage()
    {
        assertEquals(new ReadingDestination.Page(VOID_ALTAR), read(VOID_ALTAR, Set.of()));
    }

    @Test
    void anItemDescribedWithoutBeingMadeOpensItsPage()
    {
        assertEquals(new ReadingDestination.Page(SHARD), read(SHARD, Set.of()));
        assertEquals(Optional.of(ALTAR_RITE), ReadingDestination.owner(SHARD, tree()));
    }

    @Test
    void anItemOnlyARecipeMakesShowsThatResearchOnTheMap()
    {
        assertEquals(new ReadingDestination.OnMap(FORGE), read(INGOT, Set.of(), makes(INGOT, FORGE)));
    }

    @Test
    void anItemWhosePageIsUnderAHiddenResearchLeadsNowhere()
    {
        assertEquals(ReadingDestination.NONE, read(IDOL, Set.of(SECRET)));
        // Even when a research in sight has a recipe making it, the hidden page says nothing of it
        assertEquals(ReadingDestination.NONE, read(IDOL, Set.of(SECRET), makes(IDOL, FORGE)));
    }

    @Test
    void anItemUnderSeveralResearchesOpensOnceOneIsInSight()
    {
        var tree = tree();
        tree.put(FORGE, research(List.of(VOID_ALTAR), List.of()));

        assertEquals(new ReadingDestination.Page(VOID_ALTAR), ReadingDestination.of(VOID_ALTAR, tree, List.of(), Set.of(ALTAR_RITE)::contains));
        assertEquals(Optional.of(FORGE), ReadingDestination.owner(VOID_ALTAR, tree, Set.of(ALTAR_RITE)::contains));
        assertEquals(ReadingDestination.NONE, ReadingDestination.of(VOID_ALTAR, tree, List.of(), Set.of(ALTAR_RITE, FORGE)::contains));
    }

    @Test
    void anItemOnlyAHiddenResearchMakesLeadsNowhere()
    {
        assertEquals(ReadingDestination.NONE, read(INGOT, Set.of(FORGE), makes(INGOT, FORGE)));
    }

    @Test
    void aRecipeNamingNoKnownResearchLeadsNowhere()
    {
        assertEquals(ReadingDestination.NONE, read(INGOT, Set.of(), makes(INGOT, ResearchTrees.id("removed"))));
    }

    @Test
    void anItemTheResearchNeverMentionsLeadsNowhere()
    {
        assertFalse(read(DECOR, Set.of()).leadsAnywhere());
    }

    @Test
    void severalRecipesShowTheFirstResearchInSight()
    {
        assertEquals(new ReadingDestination.OnMap(ALTAR_RITE), read(INGOT, Set.of(), makes(INGOT, FORGE), makes(INGOT, ALTAR_RITE)));
        assertEquals(new ReadingDestination.OnMap(FORGE), read(INGOT, Set.of(ALTAR_RITE), makes(INGOT, FORGE), makes(INGOT, ALTAR_RITE)));
    }
}
