package net.voxelindustry.voidheart.common.content.rune.complex;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class ComplexDesignTest
{
    // Fiery touch on a Tide beat:
    //   F F . .
    //   . F F .
    //   T . T .
    //   . . T T
    static final Rune TIDE_FIERY = new Rune(SlateSize.LESSER, List.of(new Placement(FIERY, 0, 0, 0), new Placement(TOUCH, 0, 2, 0),
            new Placement(TIDE, 2, 2, 0)));
    // Stillness touch with no trigger, so it answers what points at it
    static final Rune ANSWERING = new Rune(SlateSize.LESSER, List.of(new Placement(STILLNESS, 0, 0, 0), new Placement(TOUCH, 2, 0, 0)));
    // Suffering on items, on a Tide beat
    static final Rune CARRIER = new Rune(SlateSize.LESSER, List.of(new Placement(SUFFERING, 0, 0, 0), new Placement(TOUCH, 3, 0, 0),
            new Placement(ITEM, 0, 2, 0), new Placement(TIDE, 2, 2, 0)));

    private static ComplexGraph.Edge edge(int from, int to)
    {
        return new ComplexGraph.Edge(from, to);
    }

    @Test
    void edgesThatMakeNoSenseAreDropped()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(0, 1), edge(0, 1), edge(1, 1), edge(0, 5)));

        assertThat(design.edges()).containsExactly(edge(0, 1));
    }

    @Test
    void weightIsEveryRuneAndOneForEachEdge()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, ANSWERING), List.of(edge(0, 1), edge(1, 2)));

        assertThat(design.weight()).isEqualTo(TIDE_FIERY.weight() + 2 * ANSWERING.weight() + 2 * RuneBalance.EDGE_WEIGHT);
    }

    @Test
    void liftingANodeTakesItsEdgesAndRenumbersTheRest()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, CARRIER, ANSWERING), List.of(edge(0, 1), edge(1, 2), edge(0, 3), edge(3, 2)));

        var lifted = design.withoutNode(1);

        assertThat(lifted.nodes()).containsExactly(TIDE_FIERY, CARRIER, ANSWERING);
        assertThat(lifted.edges()).containsExactly(edge(0, 2), edge(2, 1));
    }

    @Test
    void togglingAnEdgeDrawsItThenErasesIt()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of());

        var drawn = design.toggled(0, 1);
        assertThat(drawn.linked(0, 1)).isTrue();
        assertThat(drawn.linked(1, 0)).isFalse();
        assertThat(drawn.upstream(1)).containsExactly(0);
        assertThat(drawn.downstream(0)).containsExactly(1);
        assertThat(drawn.toggled(0, 1).edges()).isEmpty();
    }

    @Test
    void connectedTakesEdgesEitherWay()
    {
        assertThat(new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, ANSWERING), List.of(edge(1, 0), edge(2, 1))).connected()).isTrue();
        assertThat(new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, ANSWERING), List.of(edge(0, 1))).connected()).isFalse();
    }

    @Test
    void aSlateSetWhereAnotherWasLiftedIsNotTheSameNode()
    {
        var design = new ComplexDesign(List.of(), List.of()).withNode(Rune.blank(SlateSize.LESSER));
        var aimed = GravingMenu.placeOnNode(FIERY, 0, 0, 0, 0, design);

        var replaced = design.withoutNode(0).withNode(Rune.blank(SlateSize.LESSER));

        assertThat(replaced.nodes()).isEqualTo(design.nodes());
        assertThat(replaced.serial(0)).isNotEqualTo(design.serial(0));
        // What the server checks a glyph edit and a node lift against differs, so the edit queued for the lifted slate is refused
        assertThat(GravingMenu.placeOnNode(FIERY, 0, 0, 0, 0, replaced)).isNotEqualTo(aimed);
        assertThat(GravingMenu.takeNode(0, replaced)).isNotEqualTo(GravingMenu.takeNode(0, design));
    }

    @Test
    void quickGlyphEditsOnOneNodeStillFollowEachOther()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING), List.of(edge(0, 1)));
        var first = GravingMenu.placeOnNode(TOUCH, 2, 0, 0, 1, design);

        var placed = design.withRune(1, ANSWERING.with(new Placement(FIERY, 0, 2, 0)));

        assertThat(GravingMenu.placeOnNode(TOUCH, 2, 0, 0, 1, placed)).isEqualTo(first);
        // The other node's glyphs still count
        assertThat(GravingMenu.placeOnNode(TOUCH, 2, 0, 0, 0, placed)).isNotEqualTo(GravingMenu.placeOnNode(TOUCH, 2, 0, 0, 0, design));
    }

    @Test
    void aTabletSavedWithoutSerialsNumbersItsNodesInOrder()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, CARRIER), List.of(edge(0, 1)));
        var encoded = ComplexDesign.CODEC.encodeStart(JavaOps.INSTANCE, design).getOrThrow();
        @SuppressWarnings("unchecked")
        var old = new java.util.HashMap<>((java.util.Map<String, Object>) encoded);
        old.remove("serials");
        old.remove("next_serial");

        var read = ComplexDesign.CODEC.parse(JavaOps.INSTANCE, old).getOrThrow();

        assertThat(read.serials()).containsExactly(0, 1, 2);
        assertThat(read.withNode(ANSWERING).serial(3)).isEqualTo(3);
        assertThat(read.withoutNode(2).withNode(CARRIER).serial(2)).isEqualTo(3);
    }

    @Test
    void theCodecKeepsItWhole()
    {
        var design = new ComplexDesign(List.of(TIDE_FIERY, ANSWERING, CARRIER), List.of(edge(0, 1), edge(2, 0)));

        var encoded = ComplexDesign.CODEC.encodeStart(JavaOps.INSTANCE, design).getOrThrow();
        assertThat(ComplexDesign.CODEC.parse(JavaOps.INSTANCE, encoded).getOrThrow()).isEqualTo(design);
    }
}
