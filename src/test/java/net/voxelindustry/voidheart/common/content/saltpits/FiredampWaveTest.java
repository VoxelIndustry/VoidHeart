package net.voxelindustry.voidheart.common.content.saltpits;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FiredampWaveTest
{
    private static final int TICKS_PER_SECOND = 20;

    // A bent line of five cells, then one cell off on its own
    private static final List<int[]> POCKET = List.of(
            new int[] { 0, 0, 0 },
            new int[] { 1, 0, 0 },
            new int[] { 2, 0, 0 },
            new int[] { 2, 1, 0 },
            new int[] { 2, 1, 1 },
            new int[] { 9, 9, 9 });

    @Test
    void distances_countStepsThroughTheGas_notAcrossIt()
    {
        assertThat(FiredampWave.distances(POCKET, 0)).containsExactly(0, 1, 2, 3, 4, FiredampWave.UNREACHED);
        assertThat(FiredampWave.distances(POCKET, 4)).containsExactly(4, 3, 2, 1, 0, FiredampWave.UNREACHED);
    }

    @Test
    void front_rollsAboutTwoBlocksASecond()
    {
        assertThat(FiredampWave.front(TICKS_PER_SECOND)).isEqualTo(2.0, org.assertj.core.data.Offset.offset(0.01));
    }

    @Test
    void cell_burnsOnceAsTheFrontPasses()
    {
        int distance = 3;
        var burningTicks = new ArrayList<Integer>();
        for (int tick = 0; tick < 200; tick++)
        {
            if (FiredampWave.burning(distance, tick))
                burningTicks.add(tick);
        }
        assertThat(burningTicks).isNotEmpty();
        int first = burningTicks.getFirst();
        int last = burningTicks.getLast();
        assertThat(last - first + 1).as("one unbroken burn").isEqualTo(burningTicks.size());
        assertThat(FiredampWave.front(first)).isGreaterThanOrEqualTo(distance);
        assertThat(FiredampWave.burning(FiredampWave.UNREACHED, first)).isFalse();
    }

    @Test
    void pocket_burnsOut_onlyOnceItsFarthestCellIsDone()
    {
        var distances = FiredampWave.distances(POCKET, 0);
        int end = 0;
        while (!FiredampWave.burntOut(distances, end))
            end++;
        assertThat(FiredampWave.burning(4, end - 1)).isTrue();
        assertThat(FiredampWave.burning(4, end)).isFalse();
    }

    @Test
    void nearest_findsTheCellAPointIsIn()
    {
        assertThat(FiredampWave.nearest(POCKET, 2.5, 1.5, 1.5)).isEqualTo(4);
        assertThat(FiredampWave.nearest(POCKET, 0.2, 0.9, 0.5)).isEqualTo(0);
    }
}
