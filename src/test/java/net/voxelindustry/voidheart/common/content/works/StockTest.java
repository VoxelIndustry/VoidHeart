package net.voxelindustry.voidheart.common.content.works;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class StockTest
{
    /** A stock over a plain map, as a hoard would be. */
    private static Stock<String> of(Map<String, Long> counts)
    {
        var held = new HashMap<>(counts);
        return new Stock<>()
        {
            @Override
            public long count(String kind)
            {
                return held.getOrDefault(kind, 0L);
            }

            @Override
            public long extract(String kind, long amount)
            {
                var taken = Math.min(amount, count(kind));
                held.merge(kind, -taken, Long::sum);
                return taken;
            }

            @Override
            public Map<String, Long> view()
            {
                return Map.copyOf(held);
            }
        };
    }

    @Test
    void firstThen_givenTooFewInTheFirst_thenTakesItAllThenTheRestFromTheSecond()
    {
        var own = of(Map.of("shard", 3L));
        var covenant = of(Map.of("shard", 10L));
        var drawing = Stock.firstThen(own, covenant);

        assertThat(drawing.count("shard")).isEqualTo(13);
        assertThat(drawing.extract("shard", 5)).isEqualTo(5);
        assertThat(own.count("shard")).isZero();
        assertThat(covenant.count("shard")).isEqualTo(8);
    }

    @Test
    void firstThen_givenEnoughInTheFirst_thenLeavesTheSecondAlone()
    {
        var own = of(Map.of("shard", 6L));
        var covenant = of(Map.of("shard", 10L));

        Stock.firstThen(own, covenant).extract("shard", 4);

        assertThat(own.count("shard")).isEqualTo(2);
        assertThat(covenant.count("shard")).isEqualTo(10);
    }

    @Test
    void holding_givenWhatARebuildHolds_thenNeverCountsNorTakesIt()
    {
        var own = of(Map.of("stairs", 5L));
        var spare = Stock.holding(own, Map.of("stairs", 3L));

        assertThat(spare.count("stairs")).isEqualTo(2);
        assertThat(spare.view()).containsEntry("stairs", 2L);
        assertThat(spare.extract("stairs", 4)).isEqualTo(2);
        assertThat(own.count("stairs")).isEqualTo(3);
    }

    @Test
    void firstThen_givenHeldInTheFirst_thenDrawsTheHeldShareFromTheSecond()
    {
        var own = of(Map.of("planks", 4L));
        var covenant = of(Map.of("planks", 4L));
        var drawing = Stock.firstThen(Stock.holding(own, Map.of("planks", 4L)), covenant);

        assertThat(drawing.view()).containsEntry("planks", 4L);
        assertThat(drawing.extract("planks", 2)).isEqualTo(2);
        assertThat(own.count("planks")).isEqualTo(4);
        assertThat(covenant.count("planks")).isEqualTo(2);
    }

    @Test
    void recording_givenTheSecondOfTwoStocksRecorded_thenCountsOnlyWhatItGave()
    {
        var own = of(Map.of("planks", 3L));
        var covenant = of(Map.of("planks", 5L, "shard", 2L));
        var borrowed = new HashMap<String, Long>();
        var drawing = Stock.firstThen(own, Stock.recording(covenant, borrowed));

        assertThat(drawing.count("planks")).isEqualTo(8);
        assertThat(borrowed).as("counting takes nothing").isEmpty();
        drawing.extract("planks", 5);
        drawing.extract("shard", 1);

        assertThat(borrowed).containsExactlyInAnyOrderEntriesOf(Map.of("planks", 2L, "shard", 1L));
    }

    @Test
    void takeInTurn_givenAnotherKindFirstInOrderInTheSecond_thenStillEmptiesTheFirst()
    {
        var own = of(Map.of("large", 1L));
        var covenant = of(Map.of("a small", 5L, "large", 5L, "stairs", 5L));

        var taken = Stock.takeInTurn(List.of(own, covenant), kind -> !kind.equals("stairs"), Comparator.naturalOrder(), 3);

        assertThat(taken).containsExactlyInAnyOrderEntriesOf(Map.of("large", 1L, "a small", 2L));
        assertThat(own.count("large")).isZero();
        assertThat(covenant.count("large")).isEqualTo(5);
        assertThat(covenant.count("a small")).isEqualTo(3);
    }

    @Test
    void takeInTurn_givenEnoughInTheFirst_thenLeavesTheSecondAlone()
    {
        var own = of(Map.of("large", 1L));
        var covenant = of(Map.of("a small", 5L));

        assertThat(Stock.takeInTurn(List.of(own, covenant), kind -> true, Comparator.naturalOrder(), 1)).containsExactlyEntriesOf(Map.of("large", 1L));
        assertThat(covenant.count("a small")).isEqualTo(5);
    }

    @Test
    void takeInTurn_givenNothingAsked_thenTakesNothing()
    {
        var own = of(Map.of("large", 1L));

        assertThat(Stock.takeInTurn(List.of(own), kind -> true, null, 0)).isEmpty();
        assertThat(own.count("large")).isEqualTo(1);
    }
}
