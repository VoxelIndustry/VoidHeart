package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ArteryPathTest
{
    private static final int REACH = 48;

    @Test
    void everyColumnTouchesTheLast()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            double angle = seed * 0.7;
            int fx = (int) (Math.cos(angle) * (80 + seed % 120)), fz = (int) (Math.sin(angle) * (80 + seed % 120));
            var path = ArteryPath.plan(fx, fz, 0, 0, REACH, seed);
            assertThat(path).isNotEmpty();
            var first = path.getFirst();
            assertThat(Math.max(Math.abs(first.x() - fx), Math.abs(first.z() - fz))).as("starts beside the nexus").isEqualTo(1);
            for (int i = 1; i < path.size(); i++)
            {
                var a = path.get(i - 1);
                var b = path.get(i);
                assertThat(Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()))).as("step %d of seed %d", i, seed).isEqualTo(1);
            }
        }
    }

    @Test
    void itEndsAtTheFleshAndNeverEntersIt()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            var path = ArteryPath.plan(150, (int) (seed - 100), 0, 0, REACH, seed);
            for (var column : path)
                assertThat(distance(column)).isGreaterThan(REACH);
            assertThat(distance(path.getLast())).as("reaches the flesh with seed %d", seed).isLessThan(REACH + 2);
        }
    }

    @Test
    void itNeverDoublesBack()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            var path = ArteryPath.plan(-120, 90, 3, -4, REACH, seed);
            assertThat(new HashSet<>(path)).hasSameSizeAs(path);
        }
    }

    @Test
    void itMeandersButNotFar()
    {
        boolean strayed = false;
        for (long seed = 0; seed < 50; seed++)
        {
            List<ArteryPath.Column> path = ArteryPath.plan(200, 0, 0, 0, REACH, seed);
            for (var column : path)
            {
                assertThat(Math.abs(column.z())).isLessThanOrEqualTo(8);
                strayed |= Math.abs(column.z()) >= 3;
            }
        }
        assertThat(strayed).isTrue();
    }

    @Test
    void aSlantRunsCornerToCornerNotInSteps()
    {
        // Straight across the diagonal, every step is a corner
        var path = ArteryPath.plan(120, 120, 0, 0, REACH, 7);
        long corners = 0;
        for (int i = 1; i < path.size(); i++)
            if (ArteryPath.side(path.get(i - 1), path.get(i)).isCorner())
                corners++;
        assertThat(corners).isGreaterThan(path.size() / 2);
    }

    @Test
    void itNeverStairsAcrossATurn()
    {
        for (long seed = 0; seed < 200; seed++)
        {
            var path = ArteryPath.plan(-130, 70 + (int) seed, 0, 0, REACH, seed);
            for (int i = 2; i < path.size(); i++)
            {
                var a = path.get(i - 2);
                var c = path.get(i);
                boolean corner = Math.abs(c.x() - a.x()) == 1 && Math.abs(c.z() - a.z()) == 1;
                assertThat(corner).as("a stair at step %d of seed %d", i, seed).isFalse();
            }
        }
    }

    @Test
    void theSameSeedLaysTheSamePath()
    {
        assertThat(ArteryPath.plan(130, -70, 10, 5, REACH, 42)).isEqualTo(ArteryPath.plan(130, -70, 10, 5, REACH, 42));
    }

    @Test
    void aNexusInsideTheFleshNeedsNone()
    {
        assertThat(ArteryPath.plan(20, 0, 0, 0, REACH, 1)).isEmpty();
    }

    private static double distance(ArteryPath.Column column)
    {
        double x = column.x() + 0.5 - 0.5, z = column.z() + 0.5 - 0.5;
        return Math.sqrt(x * x + z * z);
    }
}
