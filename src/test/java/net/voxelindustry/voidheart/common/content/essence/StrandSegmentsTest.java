package net.voxelindustry.voidheart.common.content.essence;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A strand only ever empties forward: once essence stops, its stretch runs on into the target from wherever it had reached, never back into the source
 * nor jumping ahead.
 */
class StrandSegmentsTest
{
    private static final int LENGTH = 20;

    @Test
    void growsFromTheSourceWhileFlowing()
    {
        var strand = new StrandSegments(LENGTH);
        for (var i = 0; i < 5; i++)
            strand.tick(true);

        assertThat(strand.segments(1)).containsExactly(new StrandSegments.Segment(0, 5F / LENGTH, true));
    }

    @Test
    void aFullStrandEmptiesIntoTheTarget()
    {
        var strand = new StrandSegments(LENGTH);
        for (var i = 0; i < LENGTH + 5; i++)
            strand.tick(true);
        strand.tick(false);

        var segment = strand.segments(1).getFirst();
        assertThat(segment.live()).isFalse();
        assertThat(segment.tail()).isEqualTo(1F / LENGTH);
        assertThat(segment.head()).isEqualTo(1);
    }

    @Test
    void aStrandCutShortRunsOnFromWhereItWas()
    {
        var strand = new StrandSegments(LENGTH);
        for (var i = 0; i < 10; i++)
            strand.tick(true);
        var before = strand.segments(1).getFirst();

        var tail = before.tail();
        var head = before.head();
        while (strand.tick(false))
        {
            for (var segment : strand.segments(1))
            {
                assertThat(segment.tail()).isGreaterThanOrEqualTo(tail);
                assertThat(segment.head()).isGreaterThanOrEqualTo(head);
                // Each end moves on by a tick at most: no jump to the far end
                assertThat(segment.tail() - tail).isLessThanOrEqualTo(1F / LENGTH + 1.0E-6F);
                assertThat(segment.head() - head).isLessThanOrEqualTo(1F / LENGTH + 1.0E-6F);
                tail = segment.tail();
                head = segment.head();
            }
        }
        assertThat(head).isEqualTo(1);
        assertThat(tail).isEqualTo(1);
    }

    @Test
    void flowComingBackGrowsANewStretchBehindTheCutOne()
    {
        var strand = new StrandSegments(LENGTH);
        for (var i = 0; i < 10; i++)
            strand.tick(true);
        for (var i = 0; i < 3; i++)
            strand.tick(false);
        strand.tick(true);

        List<StrandSegments.Segment> segments = strand.segments(1);
        assertThat(segments).hasSize(2);
        assertThat(segments.get(0).live()).isFalse();
        assertThat(segments.get(0).tail()).isEqualTo(4F / LENGTH);
        assertThat(segments.get(1)).isEqualTo(new StrandSegments.Segment(0, 1F / LENGTH, true));
    }

    @Test
    void nothingIsLeftOnceEmptied()
    {
        var strand = new StrandSegments(LENGTH);
        strand.tick(true);
        var ticks = 0;
        while (strand.tick(false))
            ticks++;

        assertThat(ticks).isLessThanOrEqualTo(LENGTH + 1);
        assertThat(strand.segments(1)).isEmpty();
    }
}
