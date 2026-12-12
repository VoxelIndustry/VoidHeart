package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class WeepingPoolsTest
{
    @Test
    void aPoolStartsAtItsFirstBlockAndEveryBlockJoinsAnEarlierOneBySide()
    {
        for (long seed = 0; seed < 2000; seed++)
        {
            var cells = WeepingPools.cells(seed);
            assertThat(cells.getFirst()).containsExactly(0, 0);
            var seen = new HashSet<Long>();
            for (int index = 0; index < cells.size(); index++)
            {
                var cell = cells.get(index);
                assertThat(Math.abs(cell[0])).isLessThanOrEqualTo(WeepingPools.RADIUS);
                assertThat(Math.abs(cell[1])).isLessThanOrEqualTo(WeepingPools.RADIUS);
                assertThat(seen.add(key(cell[0], cell[1]))).as("each block once").isTrue();
                if (index > 0)
                {
                    boolean joined = seen.contains(key(cell[0] + 1, cell[1])) || seen.contains(key(cell[0] - 1, cell[1]))
                            || seen.contains(key(cell[0], cell[1] + 1)) || seen.contains(key(cell[0], cell[1] - 1));
                    assertThat(joined).as("block " + index + " of seed " + seed + " joins an earlier one").isTrue();
                }
            }
        }
    }

    @Test
    void poolsComeInSeveralSizes()
    {
        int lone = 0;
        int wide = 0;
        for (long seed = 0; seed < 2000; seed++)
        {
            int size = WeepingPools.cells(seed).size();
            if (size == 1)
                lone++;
            if (size >= 9)
                wide++;
        }
        assertThat(lone).isBetween(400, 900);
        assertThat(wide).isGreaterThan(200);
    }

    private static long key(int x, int z)
    {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }
}
