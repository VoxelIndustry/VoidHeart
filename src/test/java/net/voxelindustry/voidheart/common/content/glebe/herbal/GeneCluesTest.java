package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Mutagen;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.GeneClues.Graft;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

/** What grafts prove of hidden genes: never anything untrue, and what a careful gardener could work out. */
class GeneCluesTest
{
    /** A strain feeding on one thing and hiding another, plain at every other locus. */
    static Genome feeding(Allele shown, Allele hidden)
    {
        return WildStock.PLAIN.with(Locus.FEED, shown, true).with(Locus.FEED, hidden, false);
    }

    @Test
    void whatIsRuledOutIsNeverTrue()
    {
        for (int seed = 0; seed < 12; seed++)
        {
            var random = new SplittableRandom(seed);
            var clues = new GeneClues();
            var scions = new ArrayList<Genome>();
            for (int i = 0; i < 4; i++)
                scions.add(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random));
            // One hiding what breeding never gives, which every gardener is told of
            scions.add(scions.getFirst().bent(Allele.FIXED).hiding(Allele.TEEMING));
            for (int graft = 0; graft < 100; graft++)
            {
                var mother = scions.get(random.nextInt(scions.size()));
                var father = scions.get(random.nextInt(scions.size()));
                var child = Genome.cross(mother, father, random);
                Locus forced = null;
                if (random.nextInt(5) == 0)
                {
                    var bred = Allele.all().stream().filter(allele -> allele.bred).toList();
                    var gene = bred.get(random.nextInt(bred.size()));
                    child = Mutagen.force(child, gene, 0, true);
                    forced = gene.locus;
                }
                clues.read(new Graft(mother, father, child, forced));
                if (random.nextInt(4) == 0)
                    scions.add(child);
            }
            for (var strain : clues.strains())
                for (var locus : Locus.values())
                    assertThat(clues.may(strain, locus)).as("%s at %s, seed %s", strain, locus, seed).contains(strain.hidden(locus));
        }
    }

    @Test
    void aGeneNeitherParentShowedIsHiddenByBothWhenTheyAreOneStrain()
    {
        var clues = new GeneClues();
        var parent = feeding(LIGHT, DARK);
        var learned = clues.read(new Graft(parent, parent, feeding(DARK, DARK), null));
        assertThat(clues.may(parent, Locus.FEED)).containsExactly(DARK);
        assertThat(clues.may(feeding(DARK, DARK), Locus.FEED)).containsExactly(DARK);
        assertThat(learned).contains(parent, feeding(DARK, DARK));
    }

    /** One of two such parents hides the gene that came up, but the other may hide a rarer one it covered, so neither is settled yet. */
    @Test
    void twoStrainsGivingAGeneNeitherShowedLeaveARarerOneOpen()
    {
        var clues = new GeneClues();
        var mother = feeding(LIGHT, WATER);
        var father = feeding(LIGHT, SEEP);
        var child = feeding(WATER, SEEP);
        clues.read(new Graft(mother, father, child, null));
        assertThat(clues.may(mother, Locus.FEED)).as("Hides something, a feed Water covers or Water").doesNotContain(LIGHT).contains(WATER, SEEP);
        assertThat(clues.may(father, Locus.FEED)).doesNotContain(LIGHT).contains(WATER, SEEP);
        // Crossed with itself, the father shows what it hid, and the first graft read again settles the mother
        clues.read(new Graft(father, father, feeding(SEEP, SEEP), null));
        assertThat(clues.may(father, Locus.FEED)).containsExactly(SEEP);
        assertThat(clues.may(mother, Locus.FEED)).containsExactly(WATER);
        assertThat(clues.may(child, Locus.FEED)).containsExactly(SEEP);
    }

    @Test
    void aGeneGivenAwaySettlesTheGraftsItShedsLightOn()
    {
        var clues = new GeneClues();
        var mother = feeding(LIGHT, WATER);
        var father = feeding(LIGHT, SEEP);
        clues.read(new Graft(mother, father, feeding(WATER, SEEP), null));
        assertThat(clues.prove(father, SEEP)).contains(father, mother);
        assertThat(clues.may(mother, Locus.FEED)).containsExactly(WATER);
        assertThat(clues.prove(father, SEEP)).as("known already").isEmpty();
    }

    @Test
    void theChildOfAPlainAndARicherParentHidesOneOfTheRicherOnes()
    {
        var clues = new GeneClues();
        var plain = feeding(LIGHT, LIGHT);
        var rich = feeding(LEY, LEY);
        var child = feeding(LIGHT, LEY);
        clues.read(new Graft(plain, rich, child, null));
        assertThat(clues.may(child, Locus.FEED)).as("Its Light came from the one, so the other gave the gene under it").doesNotContain(LIGHT, WATER, DARK).contains(LEY, BLOOD);
        assertThat(clues.may(plain, Locus.FEED)).as("Nothing is proven of the plain parent").contains(LIGHT, BLOOD);
    }

    @Test
    void theMostHiddenGeneShowingBreedsTrue()
    {
        var clues = new GeneClues();
        assertThat(clues.may(WildStock.PLAIN.with(Locus.HABIT, CANOPY, true).with(Locus.HABIT, CANOPY, false), Locus.HABIT)).containsExactly(CANOPY);
        assertThat(clues.may(WildStock.PLAIN, Locus.RIVALRY)).as("No breeding gives a breach's rivalry").doesNotContain(DEVOURS);
    }

    @Test
    void aForcedGeneProvesNothingOfTheParentsThere()
    {
        var clues = new GeneClues();
        var parent = feeding(LIGHT, WATER);
        clues.read(new Graft(parent, parent, feeding(SEEP, SEEP), Locus.FEED));
        assertThat(clues.may(parent, Locus.FEED)).contains(LIGHT, WATER, SEEP);
        assertThat(clues.may(feeding(SEEP, SEEP), Locus.FEED)).as("The child is known to hold it twice").containsExactly(SEEP);
    }

    @Test
    void aGraftThatFitsNothingProvesNothing()
    {
        var clues = new GeneClues();
        clues.read(new Graft(feeding(DARK, DARK), feeding(DARK, DARK), feeding(LIGHT, LIGHT), null));
        assertThat(clues.may(feeding(DARK, DARK), Locus.FEED)).contains(DARK, BLOOD);
    }

    @Test
    void whatIsKnownIsForgottenOldestFirstButForStrainsKept()
    {
        var clues = new GeneClues();
        var strains = new ArrayList<Genome>();
        for (var hidden : List.of(WATER, DARK, LEY, SEEP))
        {
            var strain = feeding(LIGHT, hidden);
            strains.add(strain);
            clues.take(strain, Collections.singletonMap(Locus.FEED, List.of(hidden)));
        }
        assertThat(clues.trim(2, strain -> strain.equals(strains.getFirst()))).containsExactly(strains.get(1));
        assertThat(clues.strains()).as("those kept don't take the others' room").containsExactlyInAnyOrder(strains.getFirst(), strains.get(2), strains.getLast());
    }
}
