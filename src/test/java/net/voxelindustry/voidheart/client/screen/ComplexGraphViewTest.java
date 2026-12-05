package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplexGraphViewTest
{
    private static ComplexDesign design(int nodes, ComplexGraph.Edge... edges)
    {
        return new ComplexDesign(Collections.nCopies(nodes, Rune.blank(SlateSize.LESSER)), List.of(edges));
    }

    private static ComplexGraph.Edge edge(int from, int to)
    {
        return new ComplexGraph.Edge(from, to);
    }

    @Test
    void runesSitARowBelowWhatWakesThem()
    {
        var rows = ComplexGraphView.rows(design(4, edge(0, 1), edge(0, 2), edge(1, 3), edge(2, 3)));

        assertThat(rows).containsExactly(0, 1, 1, 2);
    }

    @Test
    void aLoopWithNoStartBeginsAtTheFirstRune()
    {
        var rows = ComplexGraphView.rows(design(3, edge(0, 1), edge(1, 2), edge(2, 0)));

        assertThat(rows).containsExactly(0, 1, 2);
    }

    @Test
    void aRowSpreadsItsRunesEvenlyAcross()
    {
        var points = ComplexGraphView.positions(design(3, edge(0, 1), edge(0, 2)), 100, 100);

        assertThat(points.get(0)).isEqualTo(new ComplexGraphView.Point(50, 25));
        assertThat(points.get(1)).isEqualTo(new ComplexGraphView.Point(25, 75));
        assertThat(points.get(2)).isEqualTo(new ComplexGraphView.Point(75, 75));
    }

    @Test
    void aRowWiderThanALineWrapsOntoTheNext()
    {
        var points = ComplexGraphView.positions(design(4, edge(0, 1), edge(0, 2), edge(0, 3)), 90, 90, 2, 10);

        assertThat(points.get(0)).isEqualTo(new ComplexGraphView.Point(45, 15));
        assertThat(points.get(1)).isEqualTo(new ComplexGraphView.Point(23, 45));
        assertThat(points.get(2)).isEqualTo(new ComplexGraphView.Point(68, 45));
        assertThat(points.get(3)).isEqualTo(new ComplexGraphView.Point(45, 75));
    }

    @Test
    void aChainLongerThanTheBoxIsTallFollowsOnAcrossLines()
    {
        var points = ComplexGraphView.positions(design(6, edge(0, 1), edge(1, 2), edge(2, 3), edge(3, 4), edge(4, 5)), 90, 60, 3, 2);

        assertThat(points).containsExactly(
                new ComplexGraphView.Point(15, 15), new ComplexGraphView.Point(45, 15), new ComplexGraphView.Point(75, 15),
                new ComplexGraphView.Point(15, 45), new ComplexGraphView.Point(45, 45), new ComplexGraphView.Point(75, 45));
    }
}
