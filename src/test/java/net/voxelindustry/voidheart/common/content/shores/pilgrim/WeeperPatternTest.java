package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class WeeperPatternTest
{
    @Test
    void theFloodGrowsWithEachRuneUntilTheFloorIsBlood()
    {
        assertThat(WeeperPattern.flooded(1000, 0)).isZero();
        int last = 0;
        for (int broken = 1; broken <= PilgrimRunes.RUNES; broken++)
        {
            int flooded = WeeperPattern.flooded(1000, broken);
            assertThat(flooded).as("%d runes", broken).isGreaterThanOrEqualTo(last);
            if (broken <= WeeperPattern.FULL_AT)
                assertThat(flooded).as("%d runes floods more", broken).isGreaterThan(last);
            last = flooded;
        }
        assertThat(WeeperPattern.flooded(1000, WeeperPattern.FULL_AT)).isEqualTo(1000);
        assertThat(WeeperPattern.FULL_AT).as("its last runes are fought on the slabs and dais").isLessThan(PilgrimRunes.RUNES - 1);
    }

    @Test
    void theFloodCreepsInFromTheWalls()
    {
        var citadel = ShoresPlan.of(42).citadel(3);
        var floor = citadel.hallFloor();
        var order = WeeperPattern.floodOrder(floor, citadel.axis(), 7);
        assertThat(order).hasSameSizeAs(floor);
        assertThat(new HashSet<>(order.stream().map(cell -> cell[0] + "," + cell[1]).toList())).hasSize(floor.size());

        int quarter = order.size() / 4;
        double early = order.subList(0, quarter).stream().mapToInt(cell -> Math.abs(cell[0] - citadel.axis())).average().orElseThrow();
        double late = order.subList(order.size() - quarter, order.size()).stream().mapToInt(cell -> Math.abs(cell[0] - citadel.axis())).average().orElseThrow();
        assertThat(early).as("the first quarter lies near the walls").isGreaterThan(late + 4);
        // Its front is ragged, not a straight line down the hall
        var firstRow = order.subList(0, quarter).stream().mapToInt(cell -> Math.abs(cell[0] - citadel.axis())).distinct().count();
        assertThat(firstRow).isGreaterThan(2);
    }

    @Test
    void theFloodNeverCoversTheSlabs()
    {
        var citadel = ShoresPlan.of(42).citadel(1);
        for (int[] cell : citadel.hallFloor())
            for (int[] slab : citadel.slabs())
                assertThat(cell[0] >= slab[0] && cell[0] <= slab[2] && cell[1] >= slab[1] && cell[1] <= slab[3]).isFalse();
    }

    @Test
    void aVeilsGapsAreApartAndClearOfTheWalls()
    {
        var random = new Random(3);
        for (int i = 0; i < 500; i++)
        {
            int count = 1 + i % 2;
            int width = 2 + i % 2;
            int mask = WeeperPattern.gaps(random, 23, count, width);
            assertThat(Integer.bitCount(mask)).as("try %d", i).isEqualTo(count * width);
            for (int column = 0; column < WeeperPattern.GAP_MARGIN; column++)
            {
                assertThat(WeeperPattern.open(mask, column)).isFalse();
                assertThat(WeeperPattern.open(mask, 22 - column)).isFalse();
            }
            // Runs of open columns are each a whole gap, with at least the distance apart between them
            int run = 0, closed = Integer.MAX_VALUE / 2;
            for (int column = 0; column < 23; column++)
            {
                if (WeeperPattern.open(mask, column))
                {
                    if (run == 0)
                        assertThat(closed).as("try %d gaps apart", i).isGreaterThanOrEqualTo(WeeperPattern.GAP_APART);
                    run++;
                    closed = 0;
                }
                else
                {
                    if (run > 0)
                        assertThat(run).isEqualTo(width);
                    run = 0;
                    closed++;
                }
            }
        }
    }
}
