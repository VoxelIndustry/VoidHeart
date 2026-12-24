package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Mutagen;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.herbal.GeneCluesTest.feeding;
import static org.assertj.core.api.Assertions.assertThat;

/** What the bench says a graft may give: nothing it can't, and nothing it can left out, but where it says something is unknown. */
class ProspectsTest
{
    @Test
    void everyChildIsForeseenOrFallsWhereSomethingIsUnknown()
    {
        for (int seed = 0; seed < 16; seed++)
        {
            var random = new SplittableRandom(seed);
            var herbal = new Herbal();
            boolean seesHidden = seed % 2 == 0;
            var mother = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
            var father = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
            for (int graft = 0; graft < 60; graft++)
            {
                var prospects = Prospects.of(herbal, mother, father, seesHidden, null, false);
                var child = Genome.cross(mother, father, random);
                for (var locus : Locus.values())
                {
                    if (!prospects.unknown().contains(locus))
                        assertThat(prospects.shows().get(locus)).as("%s, seed %s, graft %s", locus, seed, graft).contains(child.expressed(locus));
                }
                if (seesHidden)
                    assertThat(prospects.unknown()).isEmpty();
                herbal.graft(mother, father, child, null, seesHidden);
            }
        }
    }

    @Test
    void whatIsForeseenCanCome()
    {
        var random = new SplittableRandom(5);
        var mother = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
        var father = WildStock.cut(WildStock.Source.WRITHING_GROWTH, random);
        var prospects = Prospects.of(new Herbal(), mother, father, true, null, false);
        for (var locus : Locus.values())
        {
            var came = new java.util.HashSet<>();
            for (int graft = 0; graft < 300; graft++)
                came.add(Genome.cross(mother, father, random).expressed(locus));
            assertThat(prospects.shows().get(locus)).as(locus.name()).containsExactlyInAnyOrderElementsOf(came.stream().map(gene -> (net.voxelindustry.voidheart.common.content.glebe.Allele) gene).toList());
        }
    }

    @Test
    void eachPlantIsDrawnOnceForItsLooks()
    {
        var mother = WildStock.PLAIN.with(Locus.HABIT, STALK, false).with(Locus.RIVALRY, HOLDS, false);
        var prospects = Prospects.of(new Herbal(), mother, mother, true, null, false);
        assertThat(prospects.shows().get(Locus.RIVALRY)).containsExactly(YIELDS, HOLDS);
        assertThat(prospects.looks()).as("A rivalry can't be told by looks").hasSize(2).doesNotHaveDuplicates();
        assertThat(prospects.looks().getFirst().expressed(Locus.HABIT)).isEqualTo(CARPET);
        assertThat(prospects.looks().getLast().expressed(Locus.HABIT)).isEqualTo(STALK);
    }

    @Test
    void anUnprovenParentLeavesALocusUnknown()
    {
        var herbal = new Herbal();
        var parent = feeding(LIGHT, DARK);
        var before = Prospects.of(herbal, parent, parent, false, null, false);
        assertThat(before.unknown()).contains(Locus.FEED);
        assertThat(before.shows().get(Locus.FEED)).containsExactly(LIGHT);
        herbal.graft(parent, parent, feeding(DARK, DARK), null, false);
        var after = Prospects.of(herbal, parent, parent, false, null, false);
        assertThat(after.unknown()).doesNotContain(Locus.FEED);
        assertThat(after.shows().get(Locus.FEED)).containsExactly(LIGHT, DARK);
    }

    @Test
    void aMutagenAddsItsGeneAndAStrandLeavesOnlyItsOwn()
    {
        var parent = feeding(LIGHT, LIGHT);
        assertThat(Mutagen.missOdds(parent)).isZero();
        assertThat(Prospects.of(new Herbal(), parent, parent, true, SEEP, false).shows().get(Locus.FEED)).as("a light child is never missed").containsExactly(SEEP);

        var heavy = Genome.pure(CANOPY, SPORE, LIGHT, ESSENCE, HUNGRY, OVERGROWS, WILD);
        assertThat(Mutagen.missOdds(heavy)).isPositive();
        assertThat(Prospects.of(new Herbal(), heavy, heavy, true, SEEP, false).shows().get(Locus.FEED)).containsExactly(LIGHT, SEEP);
        assertThat(Prospects.of(new Herbal(), heavy, heavy, true, SEEP, true).shows().get(Locus.FEED)).containsExactly(SEEP);
    }

    /** Nothing it foresees is missing of what a mutagen may leave, whatever the parents weigh. */
    @Test
    void aMutagensMissIsForeseenWheneverItCanCome()
    {
        var random = new SplittableRandom(21);
        for (int i = 0; i < 300; i++)
        {
            var mother = WildStock.cut(WildStock.Source.values()[random.nextInt(WildStock.Source.values().length)], random);
            var father = WildStock.cut(WildStock.Source.values()[random.nextInt(WildStock.Source.values().length)], random);
            boolean seesHidden = i % 2 == 0;
            var prospects = Prospects.of(new Herbal(), mother, father, seesHidden, SEEP, false);
            for (int graft = 0; graft < 40; graft++)
            {
                var child = Mutagen.force(Genome.cross(mother, father, random), SEEP, random.nextDouble(), false);
                if (!prospects.unknown().contains(Locus.FEED))
                    assertThat(prospects.shows().get(Locus.FEED)).contains(child.expressed(Locus.FEED));
            }
        }
    }

    @Test
    void morePlantsThanAreListedIsTold()
    {
        var mother = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT).with(Locus.HABIT, STALK, false).with(Locus.SPREAD, BUD, false).with(Locus.FEED, DARK, false)
                .with(Locus.YIELD, FRUIT, false).with(Locus.TEMPER, SOPORIFIC, false);
        var father = Genome.pure(CREEPER, SESSILE, WATER, GLOW, SNARING).with(Locus.HABIT, ROOT, false).with(Locus.SPREAD, RHIZOME, false).with(Locus.FEED, LEY, false)
                .with(Locus.YIELD, SAP, false).with(Locus.TEMPER, THORNED, false);
        var many = Prospects.of(new Herbal(), mother, father, true, null, false);
        assertThat(many.looks()).hasSize(Prospects.MOST_LOOKS);
        assertThat(many.cut()).isTrue();
        assertThat(Prospects.of(new Herbal(), mother, mother, true, null, false)).satisfies(few ->
        {
            assertThat(few.looks()).hasSize(32);
            assertThat(few.cut()).isFalse();
        });
    }

    @Test
    void theLooksStayFewEnoughToList()
    {
        var random = new SplittableRandom(9);
        for (int i = 0; i < 200; i++)
        {
            var prospects = Prospects.of(new Herbal(), WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), WildStock.cut(WildStock.Source.WRITHING_GROWTH, random),
                    true, null, false);
            assertThat(prospects.looks()).hasSizeBetween(1, Prospects.MOST_LOOKS).doesNotHaveDuplicates();
        }
        assertThat(List.of(Locus.values())).hasSize(7);
    }
}
