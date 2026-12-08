package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.client.screen.ResearchSearch.Entry;
import net.voxelindustry.voidheart.client.screen.ResearchSearch.Kind;
import net.voxelindustry.voidheart.client.screen.ResearchSearch.Rank;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResearchSearchTest
{
    private static final Entry ALTAR      = new Entry(Kind.ITEM, ResearchTrees.id("void_altar"), "Void Altar", "An altar of voidstone. Lay an item on it to begin a rite.");
    private static final Entry ALTAR_RITE = new Entry(Kind.RESEARCH, ResearchTrees.id("altar_rite"), "Altar Rite", "The first rite, worked on the altar.");
    private static final Entry PILLAR     = new Entry(Kind.ITEM, ResearchTrees.id("void_pillar"), "Void Pillar", "Stands around an altar and feeds its rites with essence.");
    private static final Entry RITES      = new Entry(Kind.CONSTELLATION, ResearchTrees.id("rites"), "The Rites", "");
    private static final Entry FORGE      = new Entry(Kind.RESEARCH, ResearchTrees.id("shatter_forge"), "Shatter Forge", "Crystals broken under a hammer of void.");
    private static final Entry ACCENTED   = new Entry(Kind.LITANY, ResearchTrees.id("eclat"), "Éclat Été", "Une litanie qui brûle.");

    private static final ResearchSearch SEARCH = new ResearchSearch(List.of(ALTAR, ALTAR_RITE, PILLAR, RITES, FORGE, ACCENTED));

    private static List<Entry> found(String query)
    {
        return SEARCH.search(query, 8).stream().map(ResearchSearch.Hit::entry).toList();
    }

    @Test
    void foldingKeepsEveryIndexInPlace()
    {
        assertEquals("eclat ete", ResearchSearch.fold("Éclat Été"));
        assertEquals("Éclat Été".length(), ResearchSearch.fold("Éclat Été").length());
        assertEquals("straße", ResearchSearch.fold("STRAßE"));
    }

    @Test
    void caseAndAccentsDoNotMatter()
    {
        assertEquals(List.of(ACCENTED), found("ECLAT"));
        assertEquals(List.of(ACCENTED), found("été"));
        assertEquals(List.of(ACCENTED), found("brule"));
    }

    @Test
    void eachWordMustBeginAWord()
    {
        assertEquals(List.of(), found("ltar"));
        assertTrue(found("alt").contains(ALTAR));
        assertEquals(List.of(PILLAR), found("pil void"));
    }

    @Test
    void exactNamesComeFirstThenPrefixesThenNameWordsThenTexts()
    {
        var hits = SEARCH.search("altar", 8);
        assertEquals(ALTAR_RITE, hits.get(0).entry());
        assertEquals(Rank.NAME_PREFIX, hits.get(0).rank());
        assertEquals(ALTAR, hits.get(1).entry());
        assertEquals(Rank.NAME_WORDS, hits.get(1).rank());
        assertEquals(PILLAR, hits.get(2).entry());
        assertEquals(Rank.BODY, hits.get(2).rank());

        assertEquals(Rank.EXACT, SEARCH.search("void altar", 8).getFirst().rank());
        assertEquals(ALTAR, SEARCH.search("void altar", 8).getFirst().entry());
    }

    @Test
    void tiesGoByKindThenName()
    {
        // Both texts hold "rite", the research before the item
        var hits = SEARCH.search("rite", 8);
        assertEquals(List.of(ALTAR_RITE, RITES, ALTAR, PILLAR), hits.stream().map(ResearchSearch.Hit::entry).toList());
    }

    @Test
    void whatIsNotIndexedIsNeverFound()
    {
        assertEquals(List.of(), found("idol"));
        assertEquals(List.of(), found(""));
        assertEquals(List.of(), found("  -- "));
    }

    @Test
    void aLimitKeepsTheBest()
    {
        assertEquals(List.of(ALTAR_RITE), found("a").subList(0, 1));
        assertEquals(1, SEARCH.search("altar", 1).size());
    }

    @Test
    void anExcerptMarksTheMatchInItsText()
    {
        var hit = SEARCH.search("essence", 8).getFirst();
        var excerpt = hit.excerpt(24);
        assertEquals("essence", excerpt.text().substring(excerpt.matchStart(), excerpt.matchEnd()));
        assertTrue(excerpt.text().startsWith("…"), excerpt.text());
        assertTrue(excerpt.text().length() <= 24 + 2 + "essence".length(), excerpt.text());
    }
}
