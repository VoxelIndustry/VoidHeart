package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin.Where;
import net.voxelindustry.voidheart.common.content.glebe.herbal.StrainNames.Given;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.herbal.GeneCluesTest.feeding;
import static org.assertj.core.api.Assertions.assertThat;

/** What a gardener's Herbal writes, and what a copy of it reads. */
class HerbalTest
{
    @Test
    void aStrainGrownKeepsWhereItsScionCameFrom()
    {
        var herbal = new Herbal();
        var mother = feeding(LIGHT, DARK);
        var father = feeding(LIGHT, WATER);
        var child = feeding(WATER, DARK);
        herbal.cut(mother, Origin.wild(WildStock.Source.WEED), false);
        herbal.graft(mother, father, child, null, false);
        assertThat(herbal.grown()).as("Nothing was planted yet").isEmpty();
        assertThat(herbal.grow(mother, false)).isTrue();
        assertThat(herbal.grow(child, false)).isTrue();
        assertThat(herbal.grow(father, false)).isTrue();
        assertThat(herbal.grow(child, false)).as("Grown before").isFalse();
        assertThat(herbal.grown().get(mother)).isEqualTo(Origin.wild(WildStock.Source.WEED));
        assertThat(herbal.grown().get(child)).isEqualTo(Origin.graft(mother, father));
        assertThat(herbal.grown().get(father)).isEqualTo(Origin.UNKNOWN);
    }

    @Test
    void aHarmonyIsFoundOnceAsAStrainRipensWithIt()
    {
        var herbal = new Herbal();
        var strain = Genome.pure(SESSILE, STALK, ARMED);
        assertThat(herbal.ripen(strain)).extracting(Harmony.Chord::id).containsExactly("great_head", "thistle.stalk", "barb.inert");
        assertThat(herbal.ripen(strain)).isEmpty();
        assertThat(herbal.ripen(Genome.pure(ARMED, CREEPER))).extracting(Harmony.Chord::id).as("another way of the same harmony").containsExactly("thistle.creeper");
        var page = herbal.news();
        assertThat(page.found()).hasSize(4);
        assertThat(herbal.news()).as("Told once").isNull();
        var copy = new Herbal();
        copy.read(page);
        assertThat(copy.found()).containsExactlyElementsOf(herbal.found());
    }

    @Test
    void aGeneIsMetOnceShownAndHiddenOnesOnlyByWhoSeesThem()
    {
        var herbal = new Herbal();
        herbal.cut(feeding(LIGHT, DARK), Origin.wild(WildStock.Source.WEED), false);
        assertThat(herbal.met()).containsKey(LIGHT).doesNotContainKey(DARK);
        herbal.cut(feeding(LIGHT, DARK), Origin.GLEBE, true);
        assertThat(herbal.met().get(DARK).where()).isEqualTo(Where.GLEBE);
        assertThat(herbal.met().get(LIGHT).source()).as("Where it was met first stays").isEqualTo(WildStock.Source.WEED);
        herbal.graft(feeding(LIGHT, DARK), feeding(LIGHT, DARK), feeding(SEEP, SEEP), SEEP, false);
        assertThat(herbal.met().get(SEEP).where()).isEqualTo(Where.MUTAGEN);
    }

    @Test
    void whatIsHiddenIsKnownByProofOrBySight()
    {
        var herbal = new Herbal();
        var parent = feeding(LIGHT, DARK);
        assertThat(herbal.hidden(parent, Locus.FEED, false).gene()).isNull();
        assertThat(herbal.hidden(parent, Locus.FEED, true).gene()).isEqualTo(DARK);
        herbal.graft(parent, feeding(LIGHT, WATER), feeding(DARK, WATER), null, false);
        herbal.graft(parent, parent, feeding(DARK, DARK), null, false);
        assertThat(herbal.hidden(parent, Locus.FEED, false).gene()).isEqualTo(DARK);
        assertThat(herbal.hidden(parent, Locus.FEED, false).sure()).isTrue();
    }

    @Test
    void aCopyKeepsUpFromPages()
    {
        var herbal = new Herbal();
        var copy = new Herbal();
        var parent = feeding(LIGHT, DARK);
        herbal.cut(parent, Origin.wild(WildStock.Source.WEED), false);
        herbal.grow(parent, false);
        copy.read(herbal.whole());
        herbal.news();
        assertThat(herbal.news()).as("Nothing new was written").isNull();
        herbal.graft(parent, parent, feeding(DARK, DARK), null, false);
        herbal.grow(feeding(DARK, DARK), false);
        copy.read(herbal.news());
        assertThat(copy.grown()).isEqualTo(herbal.grown());
        assertThat(copy.met()).isEqualTo(herbal.met());
        assertThat(copy.hidden(parent, Locus.FEED, false).gene()).isEqualTo(DARK);
        copy.read(new Herbal().whole());
        assertThat(copy.grown()).isEmpty();
        assertThat(copy.hidden(parent, Locus.FEED, false).gene()).isNull();
    }

    @Test
    void theOldestStrainWithoutANameGoesFirst()
    {
        var herbal = new Herbal();
        var random = new SplittableRandom(3);
        var first = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
        herbal.grow(first, false);
        herbal.name(first, "Firstborn", 1);
        var second = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
        herbal.grow(second, false);
        while (herbal.grown().containsKey(second))
            herbal.grow(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), false);
        assertThat(herbal.grown()).hasSize(Herbal.MOST_GROWN).containsKey(first);

        // Its name taken back, it is the oldest without one
        herbal.name(first, "", 2);
        for (int more = 0; more < 40 && herbal.grown().containsKey(first); more++)
            herbal.grow(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), false);
        assertThat(herbal.grown()).hasSize(Herbal.MOST_GROWN).doesNotContainKey(first);
    }

    @Test
    void aCopyLosesTheStrainsTheHerbalLetGo()
    {
        var herbal = new Herbal();
        var copy = new Herbal();
        var random = new SplittableRandom(4);
        for (int i = 0; i < Herbal.MOST_GROWN + 60; i++)
        {
            herbal.grow(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), false);
            var news = herbal.news();
            if (news != null)
                copy.read(news);
        }
        assertThat(copy.grown().keySet()).containsExactlyElementsOf(herbal.grown().keySet());

        // One let go and grown again before the copy hears of it is the newest in both
        var oldest = herbal.grown().keySet().iterator().next();
        while (herbal.grown().containsKey(oldest))
            herbal.grow(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), false);
        herbal.grow(oldest, false);
        copy.read(herbal.news());
        assertThat(copy.grown().keySet()).containsExactlyElementsOf(herbal.grown().keySet());
        assertThat(copy.grown().keySet()).last().isEqualTo(oldest);
    }

    @Test
    void ofTwoNamesGivenOnOneTickTheLastHolds()
    {
        var mine = new Herbal();
        var mates = new Herbal();
        var strain = feeding(LIGHT, DARK);
        mine.name(strain, "Pale Runner", StrainNames.next(10, List.of(mine.named(), mates.named())));
        mates.name(strain, "Dusk", StrainNames.next(10, List.of(mine.named(), mates.named())));
        assertThat(standing(mine, mates)).containsEntry(strain, "Dusk");
        assertThat(standing(mates, mine)).containsEntry(strain, "Dusk");
        mine.name(strain, "", StrainNames.next(10, List.of(mine.named(), mates.named())));
        assertThat(standing(mine, mates)).isEmpty();
        assertThat(StrainNames.latest(strain, List.of(mates.named(), mine.named()))).isNull();
        assertThat(StrainNames.next(500, List.of(mine.named(), mates.named()))).as("Else it is the time it is").isEqualTo(500);
    }

    @Test
    void theLastNameGivenHoldsForEveryoneAndABlankOneTakesItBack()
    {
        var mine = new Herbal();
        var mates = new Herbal();
        var strain = feeding(LIGHT, DARK);
        mine.name(strain, "Pale Runner", 10);
        mates.name(strain, "Dusk", 20);
        assertThat(standing(mine, mates)).containsEntry(strain, "Dusk");
        mine.name(strain, "  ", 30);
        assertThat(standing(mine, mates)).isEmpty();
        mates.name(strain, "Dusk again", 40);
        // Parted, each keeps what it was called
        mine.keep(mates.named());
        assertThat(standing(mine)).containsEntry(strain, "Dusk again");
    }

    @Test
    void aHedgeCrossProvesAsMuchAsAGraft()
    {
        var herbal = new Herbal();
        var parent = feeding(LIGHT, DARK);
        herbal.hedge(parent, parent, feeding(DARK, DARK), false);
        assertThat(herbal.hidden(parent, Locus.FEED, false).gene()).isEqualTo(DARK);
        herbal.grow(feeding(DARK, DARK), false);
        assertThat(herbal.grown().get(feeding(DARK, DARK))).isEqualTo(Origin.hedge(parent, parent));
        assertThat(herbal.met()).as("Its parents were never in hand").doesNotContainKey(LIGHT);
    }

    @Test
    void whoeverComesToSeeHiddenGenesMeetsThoseOfWhatTheyGrew()
    {
        var herbal = new Herbal();
        herbal.cut(feeding(LIGHT, DARK), Origin.wild(WildStock.Source.WEED), false);
        herbal.grow(feeding(LIGHT, DARK), false);
        assertThat(herbal.met()).doesNotContainKey(DARK);
        herbal.seeHidden();
        assertThat(herbal.met()).containsKey(DARK);
    }

    @Test
    void oneStrainsNameIsTheLatestGivenIt()
    {
        var strain = feeding(LIGHT, DARK);
        var early = Map.of(strain, new Given("Dusk", 10));
        var late = Map.of(strain, new Given("Dawn", 20));
        assertThat(StrainNames.latest(strain, List.of(late, early))).isEqualTo("Dawn");
        assertThat(StrainNames.latest(strain, List.of(late, Map.of(strain, new Given("", 30))))).isNull();
        assertThat(StrainNames.latest(feeding(DARK, DARK), List.of(late, early))).isNull();
    }

    private static Map<Genome, String> standing(Herbal... herbals)
    {
        return StrainNames.standing(StrainNames.together(java.util.Arrays.stream(herbals).map(Herbal::named).toList()));
    }

    @Test
    void namesAreKeptPlainAndShort()
    {
        assertThat(StrainNames.clean("  §cRed\nMoss ")).isEqualTo("cRedMoss");
        assertThat(StrainNames.clean("a".repeat(80))).hasSize(StrainNames.LONGEST);
        assertThat(StrainNames.standing(Map.of(feeding(LIGHT, DARK), new Given("", 3)))).isEmpty();
        assertThat(List.of(StrainNames.clean("Été d'hiver"))).containsExactly("Été d'hiver");
    }
}
