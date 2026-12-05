package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class BasinFinderTest
{
    private static final int SIZE   = 21;
    private static final int GROUND = 64;

    private static int[] flat()
    {
        var heights = new int[SIZE * SIZE];
        Arrays.fill(heights, GROUND);
        return heights;
    }

    private static int cell(int x, int z)
    {
        return x + z * SIZE;
    }

    @Test
    void flatGroundHoldsNoHollow()
    {
        assertThat(BasinFinder.find(flat(), SIZE, 10, 10, 20, 1, 100, cell -> true)).isNull();
    }

    @Test
    void aHollowFillsToItsLowestRim()
    {
        var heights = flat();
        // A 3 x 3 hollow two deep, its rim lowered by one on one side
        for (int x = 14; x <= 16; x++)
            for (int z = 9; z <= 11; z++)
                heights[cell(x, z)] = GROUND - 2;
        heights[cell(17, 10)] = GROUND - 1;
        heights[cell(18, 10)] = GROUND - 1;
        heights[cell(19, 10)] = GROUND - 1;
        heights[cell(20, 10)] = GROUND - 1;

        var pool = BasinFinder.find(heights, SIZE, 10, 10, 20, 1, 100, cell -> true);
        assertThat(pool).isNotNull();
        // It runs out along the low channel to the edge, so the pool stands at the channel's height
        assertThat(pool.level()).isEqualTo(GROUND - 1);
        assertThat(pool.cells().size()).isEqualTo(9);
        assertThat(pool.volume()).isEqualTo(9);
        expectContained(heights, pool);
    }

    @Test
    void aBigHollowIsLoweredToFitTheMostAPoolHolds()
    {
        var heights = flat();
        for (int x = 3; x <= 17; x++)
            for (int z = 3; z <= 17; z++)
                heights[cell(x, z)] = GROUND - 3 - (x == 10 && z == 10 ? 1 : 0);
        var pool = BasinFinder.find(heights, SIZE, 10, 10, 20, 1, 40, cell -> true);
        assertThat(pool).isNotNull();
        assertThat(pool.volume()).isLessThanOrEqualTo(40);
        assertThat(pool.level()).isLessThan(GROUND);
        expectContained(heights, pool);
    }

    @Test
    void refusedCellsSpoilAHollow()
    {
        var heights = flat();
        heights[cell(15, 10)] = GROUND - 3;
        heights[cell(15, 11)] = GROUND - 3;
        assertThat(BasinFinder.find(heights, SIZE, 10, 10, 20, 1, 100, cell -> true)).isNotNull();
        assertThat(BasinFinder.find(heights, SIZE, 10, 10, 20, 1, 100, cell -> cell != cell(15, 11))).isNull();
    }

    @Test
    void aHollowOutOfReachIsPassedOver()
    {
        var heights = flat();
        heights[cell(19, 19)] = GROUND - 4;
        assertThat(BasinFinder.find(heights, SIZE, 1, 1, 5, 1, 100, cell -> true)).isNull();
        assertThat(BasinFinder.find(heights, SIZE, 18, 18, 5, 1, 100, cell -> true)).isNotNull();
    }

    @Test
    void aBowlDugInFlatGroundHoldsItsPool()
    {
        var heights = flat();
        var dig = BasinFinder.dig(heights, SIZE, 10, 10, 2.6F, 2, 42, cell -> true);
        assertThat(dig).isNotNull();
        assertThat(dig.cells().size()).isGreaterThanOrEqualTo(9);
        assertThat(dig.pool().level()).isEqualTo(GROUND);
        assertThat(Arrays.stream(dig.depths()).max().orElseThrow()).isEqualTo(2);
        assertThat(Arrays.stream(dig.depths()).min().orElseThrow()).isEqualTo(1);
        var dug = heights.clone();
        for (int i = 0; i < dig.cells().size(); i++)
            dug[dig.cells().getInt(i)] -= dig.depths()[i];
        expectContained(dug, dig.pool());
    }

    @Test
    void aBowlOnASlopeIsRefused()
    {
        var heights = flat();
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++)
                heights[cell(x, z)] = GROUND - (x > 11 ? 1 : 0);
        assertThat(BasinFinder.dig(heights, SIZE, 10, 10, 2.6F, 2, 42, cell -> true)).isNull();
    }

    @Test
    void aTentacleCrawlsFaceToFaceOverTheGround()
    {
        var heights = flat();
        // A step up and a step down on its way
        for (int z = 0; z < SIZE; z++)
        {
            heights[cell(8, z)] = GROUND + 2;
            heights[cell(13, z)] = GROUND - 2;
            heights[cell(14, z)] = GROUND - 2;
        }
        var path = TentaclePath.path(heights, SIZE, 2, 10, 18, 12, 7);
        assertThat(path.getFirst().x()).isEqualTo(2);
        assertThat(path.getLast().x()).isEqualTo(18);
        assertThat(path.getLast().z()).isEqualTo(12);

        var laid = new HashSet<TentaclePath.Step>();
        for (var step : path)
        {
            // Every block lies on the ground or on the tentacle, never floating or buried
            assertThat(step.y()).isGreaterThan(heights[cell(step.x(), step.z())]);
            if (!laid.isEmpty())
                assertThat(touches(laid, step)).as("%s rests against the tentacle", step).isTrue();
            laid.add(step);
        }
    }

    private static boolean touches(HashSet<TentaclePath.Step> laid, TentaclePath.Step step)
    {
        return laid.contains(new TentaclePath.Step(step.x() + 1, step.y(), step.z())) || laid.contains(new TentaclePath.Step(step.x() - 1, step.y(), step.z()))
                || laid.contains(new TentaclePath.Step(step.x(), step.y() + 1, step.z())) || laid.contains(new TentaclePath.Step(step.x(), step.y() - 1, step.z()))
                || laid.contains(new TentaclePath.Step(step.x(), step.y(), step.z() + 1)) || laid.contains(new TentaclePath.Step(step.x(), step.y(), step.z() - 1));
    }

    /**
     * No pool cell has a neighbour outside the pool lower than its level, or the acid would run out there.
     */
    private static void expectContained(int[] heights, BasinFinder.Pool pool)
    {
        var inPool = new HashSet<Integer>();
        pool.cells().forEach(inPool::add);
        for (int cell : pool.cells())
        {
            assertThat(heights[cell]).isLessThan(pool.level());
            int x = cell % SIZE, z = cell / SIZE;
            int[][] sides = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
            for (var side : sides)
            {
                int neighbour = cell(x + side[0], z + side[1]);
                if (!inPool.contains(neighbour))
                    assertThat(heights[neighbour]).as("rim beside cell %d", cell).isGreaterThanOrEqualTo(pool.level());
            }
        }
    }
}
