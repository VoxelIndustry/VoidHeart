package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.MarginNote.Line;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.herbal.GeneCluesTest.feeding;
import static org.assertj.core.api.Assertions.assertThat;

/** What turns up in a Herbal that its gardener never wrote: who writes first, that it is so, and that it ends. */
class MarginNoteTest
{
    private static final Genome OURS    = teeming(LEY), TOO = teeming(WATER), MORE = teeming(BLOOD), STILL_MORE = teeming(DARK);
    private static final Genome CARRIER = feeding(LIGHT, LIGHT).hiding(TEEMING);
    private static final Genome HIDING  = feeding(LIGHT, SEEP);
    private static final Genome PLAIN   = Genome.pure(FRUIT);

    private static Genome teeming(net.voxelindustry.voidheart.common.content.glebe.Allele feed)
    {
        return feeding(feed, feed).bent(TEEMING);
    }

    private static Herbal grown(Genome... strains)
    {
        var herbal = new Herbal();
        for (var strain : strains)
            herbal.grow(strain, false);
        herbal.news();
        return herbal;
    }

    private static int annotate(Herbal herbal, List<Genome> garden, boolean seesHidden, long seed)
    {
        var random = new SplittableRandom(seed);
        int written = 0;
        while (herbal.annotate(garden, seesHidden, random))
            assertThat(++written).as("It never ends").isLessThan(50);
        return written;
    }

    @Test
    void theFirstIsWrittenByWhoeverShowsTeeming()
    {
        for (long seed = 0; seed < 40; seed++)
        {
            var herbal = grown(HIDING, PLAIN, OURS, CARRIER);
            assertThat(herbal.annotate(List.of(HIDING, PLAIN, OURS, CARRIER), false, new SplittableRandom(seed))).isTrue();
            assertThat(herbal.margins()).containsOnlyKeys(OURS);
            assertThat(herbal.margins().get(OURS).line()).isEqualTo(Line.ALL_OF_US);
        }
        assertThat(grown(HIDING, PLAIN).annotate(List.of(HIDING, PLAIN), false, new SplittableRandom(1))).isFalse();
    }

    @Test
    void whatItGivesAwayIsSoAndIsKnownFromThen()
    {
        var herbal = grown(OURS, HIDING);
        assertThat(herbal.hidden(HIDING, Locus.FEED, false).gene()).isNull();
        var following = new Herbal();
        following.read(herbal.whole());
        annotate(herbal, List.of(OURS, HIDING), false, 4);
        following.read(herbal.news());
        assertThat(following.hidden(HIDING, Locus.FEED, false).gene()).as("told by the news alone").isEqualTo(SEEP);
        assertThat(following.margins()).isEqualTo(herbal.margins());
        var note = herbal.margins().get(HIDING);
        assertThat(note).isEqualTo(new MarginNote(Line.HIDES, SEEP));
        assertThat(herbal.hidden(HIDING, Locus.FEED, false).gene()).isEqualTo(SEEP);

        var copy = new Herbal();
        copy.read(herbal.whole());
        assertThat(copy.hidden(HIDING, Locus.FEED, false).gene()).isEqualTo(SEEP);
        assertThat(copy.margins()).isEqualTo(herbal.margins());
    }

    @Test
    void whoeverSeesHiddenGenesIsGivenNoneAway()
    {
        var herbal = grown(OURS, HIDING);
        annotate(herbal, List.of(OURS, HIDING), true, 4);
        assertThat(herbal.margins().get(HIDING).line()).isEqualTo(Line.ROOTS);
    }

    @Test
    void eachStrainHasOneAndNoLineOfItsOwnComesTwice()
    {
        var garden = List.of(OURS, TOO, MORE, STILL_MORE, CARRIER, HIDING, PLAIN);
        var herbal = grown(garden.toArray(Genome[]::new));
        assertThat(annotate(herbal, garden, false, 9)).as("all but the fourth showing it").isEqualTo(garden.size() - 1);
        assertThat(herbal.margins().get(CARRIER).line()).as("never named").isEqualTo(Line.FOLDED);
        assertThat(herbal.margins().values().stream().map(MarginNote::line)).containsExactlyInAnyOrder(Line.ALL_OF_US, Line.A_THIRD, Line.PLENTY,
                Line.FOLDED, Line.HIDES, Line.ROOTS);
    }

    @Test
    void onlyStrainsInTheHerbalHaveOneAndItGoesWithThem()
    {
        var herbal = grown(HIDING);
        assertThat(herbal.annotate(List.of(OURS), false, new SplittableRandom(1))).isFalse();
        herbal.grow(OURS, false);
        assertThat(herbal.annotate(List.of(OURS), false, new SplittableRandom(1))).isTrue();
        var copy = new Herbal();
        copy.read(herbal.whole());
        herbal.news();
        var random = new SplittableRandom(6);
        while (herbal.grown().containsKey(OURS))
            herbal.grow(net.voxelindustry.voidheart.common.content.glebe.WildStock.cut(net.voxelindustry.voidheart.common.content.glebe.WildStock.Source.WRITHING_GROWTH, random), false);
        copy.read(herbal.news());
        assertThat(herbal.margins()).isEmpty();
        assertThat(copy.margins()).isEmpty();
    }

    @Test
    void matesReadEachOthers()
    {
        var own = grown(OURS);
        var mate = grown(TOO);
        own.annotate(List.of(OURS), false, new SplittableRandom(1));
        mate.annotate(List.of(TOO), false, new SplittableRandom(1));
        assertThat(Herbal.together(own, List.of(mate)).margins()).containsOnlyKeys(OURS, TOO);
    }
}
