package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

class GenomeTest
{
    static final Genome PLAIN = Genome.pure(CARPET, RUNNER, LIGHT, NOTHING, INERT, YIELDS, DRIFTING);

    @Test
    void onlyExpressedAllelesWeigh()
    {
        assertThat(PLAIN.weight()).isEqualTo(1);
        var hiding = Genome.carrying(new Allele[] { RUNNER, YIELDS }, SPORE, PARASITIC);
        assertThat(hiding.expressed(Locus.SPREAD)).isEqualTo(RUNNER);
        assertThat(hiding.hidden(Locus.SPREAD)).isEqualTo(SPORE);
        assertThat(hiding.weight()).isEqualTo(PLAIN.weight());
    }

    @Test
    void reachHalvesForEveryFourPointsPastALightWeight()
    {
        assertThat(PLAIN.reach()).isEqualTo(256);
        assertThat(Genome.pure(ESSENCE).weight()).isEqualTo(4);
        assertThat(Genome.pure(ESSENCE).reach()).isEqualTo(256);
        var eight = Genome.pure(ESSENCE, THORNED, OVERGROWS);
        assertThat(eight.weight()).isEqualTo(8);
        assertThat(eight.reach()).isEqualTo(128);
        var twelve = Genome.pure(ESSENCE, NOURISHING, OVERGROWS, ROOT, DARK);
        assertThat(twelve.weight()).isEqualTo(12);
        assertThat(twelve.reach()).isEqualTo(64);
        var heaviest = Genome.pure(CANOPY, SPORE, SEEP, SPORES, NOURISHING, PARASITIC, WILD);
        assertThat(heaviest.weight()).isEqualTo(17);
        assertThat(Genome.pure(CANOPY, SPORE, SEEP, SPORES, SNARING, PARASITIC, FIXED).weight()).isEqualTo(16);
        assertThat(Genome.pure(CANOPY, SPORE, SEEP, SPORES, SNARING, PARASITIC, FIXED).reach()).isEqualTo(32);
        assertThat(heaviest.vigour()).isLessThan(eight.vigour());
    }

    @Test
    void theEarlierAlleleOfALocusShows()
    {
        var genome = Genome.carrying(new Allele[] { SPORE }, RUNNER);
        assertThat(genome.expressed(Locus.SPREAD)).isEqualTo(RUNNER);
        assertThat(genome.hidden(Locus.SPREAD)).isEqualTo(SPORE);
    }

    @Test
    void aChildTakesOneAlleleFromEachParentAtEveryLocus()
    {
        var mother = Genome.carrying(new Allele[] { RUNNER, LIGHT }, BUD, DARK);
        var father = Genome.carrying(new Allele[] { SESSILE, LEY }, SPORE, VOID);
        var random = new SplittableRandom(3);
        for (int child = 0; child < 50; child++)
        {
            var genome = Genome.cross(mother, father, random);
            for (var locus : Locus.values())
            {
                int index = locus.ordinal();
                assertThat(genome.first()[index]).isIn(mother.first()[index], mother.second()[index]);
                assertThat(genome.second()[index]).isIn(father.first()[index], father.second()[index]);
            }
        }
    }

    @Test
    void twoPlainParentsCarryingATraitCanShowIt()
    {
        var parent = Genome.carrying(new Allele[] { RUNNER }, SPORE);
        var random = new SplittableRandom(11);
        int showing = 0;
        for (int child = 0; child < 400; child++)
        {
            if (Genome.cross(parent, parent, random).expressed(Locus.SPREAD) == SPORE)
                showing++;
        }
        assertThat(showing).isBetween(70, 130);
    }

    @Test
    void aSportTurnsOneAlleleAndNeverToOneOnlyFleshCarries()
    {
        var random = new SplittableRandom(5);
        for (int sport = 0; sport < 500; sport++)
        {
            var turned = PLAIN.sport(random);
            int differing = 0;
            for (var locus : Locus.values())
            {
                int index = locus.ordinal();
                if (turned.first()[index] != PLAIN.first()[index])
                    differing++;
                if (turned.second()[index] != PLAIN.second()[index])
                    differing++;
                assertThat(turned.first()[index].bred).isTrue();
                assertThat(turned.second()[index].bred).isTrue();
            }
            assertThat(differing).isEqualTo(1);
        }
    }

    @Test
    void theSameSeedCrossesAlike()
    {
        var mother = Genome.carrying(new Allele[] { RUNNER, LIGHT }, BUD, DARK);
        var father = Genome.carrying(new Allele[] { SESSILE, LEY }, SPORE, VOID);
        assertThat(Genome.cross(mother, father, new SplittableRandom(9))).isEqualTo(Genome.cross(mother, father, new SplittableRandom(9)));
    }

    @Test
    void aStrainIsTheSameWhicheverParentEachGeneCameFrom()
    {
        var one = WildStock.PLAIN.with(Locus.FEED, Allele.DARK, true);
        var other = WildStock.PLAIN.with(Locus.FEED, Allele.DARK, false);
        assertThat(one).isEqualTo(other).hasSameHashCodeAs(other);
        assertThat(one).isNotEqualTo(WildStock.PLAIN).isNotEqualTo(one.with(Locus.FEED, Allele.DARK, false));
        assertThat(one.shown()).isEqualTo(WildStock.PLAIN);
    }
}
