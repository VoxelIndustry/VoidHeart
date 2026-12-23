package net.voxelindustry.voidheart.common.content.glebe;

import net.voxelindustry.voidheart.common.content.glebe.GlebeBriar.Cane;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GlebeBriarTest
{
    private static boolean holds(List<double[]> spots, double[] spot, int first, int second)
    {
        return spots.stream().anyMatch(other -> Math.abs(other[first] - spot[first]) < 1E-9 && Math.abs(other[second] - spot[second]) < 1E-9);
    }

    @Test
    void canesRunOnIntoTheBlockAbove()
    {
        for (int along = -20; along < 20; along++)
        {
            var tips = GlebeBriar.canes(along, 70, 5, true, true, true).stream().limit(3).map(cane -> cane.points()[2]).toList();
            var feet = GlebeBriar.canes(along, 71, 5, false, true, true).stream().limit(3).map(cane -> cane.points()[0]).toList();
            for (var foot : feet)
                assertThat(holds(tips, foot, 0, 2)).isTrue();
            assertThat(tips).allSatisfy(tip -> assertThat(tip[1]).isEqualTo(16));
            assertThat(feet).allSatisfy(foot -> assertThat(foot[1]).isZero());
        }
    }

    @Test
    void canesCrossIntoTheBlockBeside()
    {
        for (int along = -20; along < 20; along++)
        {
            var leaving = GlebeBriar.canes(along, 70, 5, true, true, true).stream().skip(3).map(cane -> cane.points()[2]).toList();
            var coming = GlebeBriar.canes(along + 1, 70, 5, true, true, true).stream().skip(3).map(cane -> cane.points()[0]).toList();
            for (var spot : coming)
                assertThat(holds(leaving, spot, 1, 2)).isTrue();
        }
    }

    @Test
    void canesKeepWithinTheirBlockAndEndInTheAirAtTheThicketsEdge()
    {
        for (int along = -20; along < 20; along++)
        {
            for (var cane : GlebeBriar.canes(along, 70, 5, false, false, false))
            {
                assertThat(cane.from()).isLessThan(cane.to());
                assertThat(cane.to()).isLessThanOrEqualTo(1);
                for (var point : cane.points())
                    for (double at : point)
                        assertThat(at).isBetween(0D, 16D);
                assertThat(cane.points()[2][0]).isBetween(1D, 15D);
            }
        }
    }

    /** Seen square on, about half of it is open, so whoever stands behind can be seen and aimed at. */
    @Test
    void itLeavesAboutHalfTheWallOpen()
    {
        double covered = 0;
        int blocks = 60;
        for (int along = 0; along < blocks; along++)
            covered += covered(GlebeBriar.canes(along, 70, 5, true, true, true));
        assertThat(covered / blocks).isBetween(0.38, 0.58);
    }

    private static double covered(List<Cane> canes)
    {
        int hit = 0;
        for (int x = 0; x < 16; x++)
            for (int y = 0; y < 16; y++)
            {
                boolean on = false;
                for (var cane : canes)
                    for (int i = 1; i < cane.points().length; i++)
                        on |= distance(x + 0.5, y + 0.5, cane.points()[i - 1], cane.points()[i]) <= cane.thick() / 2D;
                hit += on ? 1 : 0;
            }
        return hit / 256D;
    }

    private static double distance(double x, double y, double[] from, double[] to)
    {
        double dx = to[0] - from[0], dy = to[1] - from[1];
        double along = Math.clamp(((x - from[0]) * dx + (y - from[1]) * dy) / Math.max(dx * dx + dy * dy, 1E-9), 0, 1);
        return Math.hypot(x - from[0] - dx * along, y - from[1] - dy * along);
    }
}
