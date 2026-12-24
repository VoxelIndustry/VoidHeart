package net.voxelindustry.voidheart.common.content.abysswell;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class WellMazeTest
{
    private static final int SEEDS = 60;

    @Test
    void theLightWalksOpenGroundFromTheBottomToTheTop()
    {
        for (long seed = 0; seed < SEEDS; seed++)
        {
            var maze = WellMaze.of(seed);
            var steps = maze.steps();
            assertThat(steps.getFirst().y()).isZero();
            assertThat(steps.getLast().y()).isEqualTo(WellMaze.GRID - 1);
            assertThat(steps.getFirst().when()).isEqualTo(WellMaze.GROWN);
            assertThat(steps.getLast().when()).isCloseTo(WellMaze.DONE, org.assertj.core.data.Offset.offset(1e-4F));
            WellMaze.Step before = null;
            WellMaze.Step onWay = null;
            var seen = new HashSet<Integer>();
            for (var step : steps)
            {
                assertThat(maze.open(step.x(), step.y())).isTrue();
                assertThat(seen.add(step.at())).as("walked twice").isTrue();
                if (before != null)
                    assertThat(step.when()).isGreaterThanOrEqualTo(before.when());
                // Each step is beside the last, or back at the fork once a wrong turn is given up
                if (before != null && !beside(before, step))
                {
                    assertThat(before.wrong()).isTrue();
                    assertThat(beside(onWay, step)).isTrue();
                }
                if (!step.wrong())
                    onWay = step;
                before = step;
            }
            assertThat(steps.stream().anyMatch(WellMaze.Step::wrong)).isTrue();
        }
    }

    private static boolean beside(WellMaze.Step a, WellMaze.Step b)
    {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) == 1;
    }

    @Test
    void itsAstrasMakeAConstellation()
    {
        for (long seed = 0; seed < SEEDS; seed++)
        {
            var astras = WellMaze.of(seed).astras();
            assertThat(astras.size()).isBetween(WellMaze.LEAST_ASTRAS, WellMaze.MOST_ASTRAS);
            for (int i = 0; i < astras.size(); i++)
            {
                for (int j = i + 1; j < astras.size(); j++)
                    assertThat(Math.hypot(astras.get(i).x() - astras.get(j).x(), astras.get(i).y() - astras.get(j).y())).isGreaterThanOrEqualTo(WellMaze.ASTRA_APART);
                if (i + 1 < astras.size())
                {
                    float apart = astras.get(i + 1).when() - astras.get(i).when();
                    assertThat(apart).isBetween(WellMaze.ASTRA_SOON - 1e-4F, WellMaze.ASTRA_LATE + 1e-4F);
                    for (int j = i + 2; j + 1 < astras.size(); j++)
                        assertThat(WellMaze.crosses(astras.get(i), astras.get(i + 1), astras.get(j), astras.get(j + 1))).isFalse();
                }
            }
        }
    }

    @Test
    void theWallsHaveGrownBeforeTheLightSetsOut()
    {
        var maze = WellMaze.of(4);
        for (int y = 0; y < WellMaze.GRID; y++)
        {
            for (int x = 0; x < WellMaze.GRID; x++)
            {
                if (maze.open(x, y))
                    assertThat(maze.grown(x, y)).isGreaterThan(1);
                else
                    assertThat(maze.grown(x, y)).isBetween(0F, WellMaze.GROWN + 1e-4F);
            }
        }
    }

    @Test
    void aSearchDrawsTheSameEverywhereAndAnotherDrawsAnother()
    {
        assertThat(WellMaze.of(77).steps()).isEqualTo(WellMaze.of(77).steps());
        assertThat(WellMaze.of(77).astras()).isEqualTo(WellMaze.of(77).astras()).isNotEqualTo(WellMaze.of(78).astras());
    }
}
