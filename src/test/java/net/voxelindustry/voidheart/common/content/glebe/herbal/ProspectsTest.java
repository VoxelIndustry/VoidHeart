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
        assertThat(Prospects.of(new Herbal(), parent, parent, true, SEEP, false).shows().get(Locus.FEED)).containsExactly(LIGHT, SEEP);
        assertThat(Prospects.of(new Herbal(), parent, parent, true, SEEP, true).shows().get(Locus.FEED)).containsExactly(SEEP);
        assertThat(Mutagen.missOdds(parent)).as("A light child is never missed, but the bench doesn't say so").isZero();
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
