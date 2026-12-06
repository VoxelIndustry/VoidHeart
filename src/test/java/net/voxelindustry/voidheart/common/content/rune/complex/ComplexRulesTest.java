package net.voxelindustry.voidheart.common.content.rune.complex;

import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesignTest.ANSWERING;
import static net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesignTest.CARRIER;
import static net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesignTest.TIDE_FIERY;
import static org.assertj.core.api.Assertions.assertThat;

class ComplexRulesTest
{
    private static final int BEARS = 200;

    private static ComplexGraph.Edge edge(int from, int to)
    {
        return new ComplexGraph.Edge(from, to);
    }

    private static Identifier research(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }

    @Test
    void researchRaisesHowManyRunesAComplexHolds()
    {
        assertThat(ComplexRules.largest(id -> false)).isEqualTo(1);
        assertThat(ComplexRules.largest(Set.of(research("woven_runes"))::contains)).isEqualTo(4);
        assertThat(ComplexRules.largest(Set.of(research("woven_runes"), research("knotted_runes"))::contains)).isEqualTo(8);
        assertThat(ComplexRules.largest(Set.of(research("supreme_glyphs"))::contains)).isEqualTo(1);
        assertThat(ComplexRules.largest(Set.of(research("knotted_runes"), research("supreme_glyphs"))::contains)).isEqualTo(ComplexRules.MOST_NODES);
    }

    @Test
    void aJoinedComplexWhoseRunesAllWakeMayBeLaid()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(0, 1)));

        assertThat(ComplexRules.flaw(design, 4, BEARS)).isNull();
    }

    @Test
    void eachFlawIsNamed()
    {
        assertThat(ComplexRules.flaw(ComplexDesign.EMPTY, 4, BEARS).kind()).isEqualTo(Kind.EMPTY);
        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(0, 1))), 1, BEARS).kind()).isEqualTo(Kind.TOO_MANY);

        var blank = Rune.blank(SlateSize.LESSER);
        var unread = ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, blank), List.of(edge(0, 1))), 4, BEARS);
        assertThat(unread.kind()).isEqualTo(Kind.UNREAD);
        assertThat(unread.node()).isEqualTo(1);

        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, TIDE_FIERY), List.of()), 4, BEARS).kind()).isEqualTo(Kind.LOOSE);

        var unwoken = ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(1, 0))), 4, BEARS);
        assertThat(unwoken.kind()).isEqualTo(Kind.UNWOKEN);
        assertThat(unwoken.node()).isEqualTo(1);
        // Two answering runes waking only each other never wake, though each has an edge in
        var ring = ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, ANSWERING), List.of(edge(1, 2), edge(2, 1), edge(1, 0))), 4, BEARS);
        assertThat(ring.kind()).isEqualTo(Kind.UNWOKEN);
        assertThat(ring.node()).isEqualTo(1);

        var heavy = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(0, 1)));
        assertThat(ComplexRules.flaw(heavy, 4, heavy.weight() - 1).kind()).isEqualTo(Kind.HEAVY);
        assertThat(ComplexRules.flaw(heavy, 4, heavy.weight())).isNull();
    }

    @Test
    void sufferingOnItemsNeedsAnEdgeToCarryAlong()
    {
        assertThat(ComplexRules.carries(CARRIER)).isTrue();
        assertThat(ComplexRules.carries(TIDE_FIERY)).isFalse();
        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(CARRIER), List.of()), 4, BEARS).kind()).isEqualTo(Kind.STRANDED);
        // An edge in tells a carrier with a trigger of its own nothing
        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, CARRIER), List.of(edge(0, 1))), 4, BEARS).kind()).isEqualTo(Kind.STRANDED);
        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(CARRIER, TIDE_FIERY), List.of(edge(0, 1))), 4, BEARS)).isNull();
    }

    @Test
    void aConcordRuneWakesOnlyOnceEveryRuneUpstreamCanActWithoutIt()
    {
        var concord = new Rune(SlateSize.LESSER, List.of(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(CONCORD, 0, 2, 0)));
        assertThat(ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, concord, ANSWERING), List.of(edge(0, 1), edge(1, 2))), 4, BEARS)).isNull();
        // The Answer rune hears only from the Concord rune, which waits to hear from it too
        var waiting = ComplexRules.flaw(new ComplexDesign(List.of(TIDE_FIERY, concord, ANSWERING), List.of(edge(0, 1), edge(1, 2), edge(2, 1))), 4, BEARS);
        assertThat(waiting.kind()).isEqualTo(Kind.UNWOKEN);
        assertThat(waiting.node()).isEqualTo(1);
    }

    @Test
    void aRuneWithNoTriggerAnswers()
    {
        assertThat(ComplexRules.trigger(ANSWERING)).isEqualTo(ANSWER);
        assertThat(ComplexRules.answering(ANSWERING)).isTrue();
        assertThat(ComplexRules.trigger(TIDE_FIERY)).isEqualTo(TIDE);
        assertThat(ComplexRules.answering(TIDE_FIERY)).isFalse();
        var concord = new Rune(SlateSize.LESSER, List.of(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0), new Placement(CONCORD, 0, 2, 0)));
        assertThat(ComplexRules.answering(concord)).isTrue();
        assertThat(RuneBalance.EDGE_WEIGHT).isPositive();
    }
}
