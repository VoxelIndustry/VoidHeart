package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PalatineFlaresTest
{
    private static final PalatineFlares.Source SHARD = new PalatineFlares.Source(0, 0, 0, null, 991L);
    private static final PalatineFlares.Source HEART = new PalatineFlares.Source(0, 0, 0, new ConfluenceBeat.Heart(0, 0, 0, 20, 6, List.of(), List.of(), 3), 0);

    /** When the light at a distance from a source peaks over a stretch of time, in seconds. */
    private static List<Double> peaks(PalatineFlares.Source source, double distance, double until)
    {
        var peaks = new ArrayList<Double>();
        double before = 0;
        double last = 0;
        for (double t = 1000; t < 1000 + until; t += 0.02)
        {
            double glow = source.fronts(t).glow(distance);
            if (last > before && last > glow && last > 0.15)
                peaks.add(t - 0.02);
            before = last;
            last = glow;
        }
        return peaks;
    }

    /** A shard's flares come at no steady time and at strengths of their own, some past the breath's crest. */
    @Test
    void aShardFlaresUnevenly()
    {
        var peaks = peaks(SHARD, 40, 200);
        assertThat(peaks.size()).isBetween(20, 60);
        double shortest = Double.MAX_VALUE;
        double longest = 0;
        double strongest = 0;
        for (int n = 1; n < peaks.size(); n++)
        {
            shortest = Math.min(shortest, peaks.get(n) - peaks.get(n - 1));
            longest = Math.max(longest, peaks.get(n) - peaks.get(n - 1));
            strongest = Math.max(strongest, SHARD.fronts(peaks.get(n)).glow(40));
        }
        assertThat(longest).isGreaterThan(shortest * 3);
        assertThat(strongest).isBetween(1.0, PalatineFlares.STRONGEST);
    }

    /** A confluence's come twice at every beat and no more. */
    @Test
    void aConfluenceFlaresAtItsBeats()
    {
        var peaks = peaks(HEART, 60, ConfluenceBeat.PERIOD * 5);
        assertThat(peaks).hasSize(10);
        for (int n = 2; n < peaks.size(); n++)
            assertThat(peaks.get(n) - peaks.get(n - 2)).isCloseTo(ConfluenceBeat.PERIOD, org.assertj.core.data.Offset.offset(0.05));
    }

    /** A flare reaches further places later and weaker, nothing past its reach, and never blinks: the light only jumps where a front comes. */
    @Test
    void runsOutAndDiesAway()
    {
        var fronts = new PalatineFlares.Fronts(100, 1, 0, 0);
        assertThat(fronts.glow(100)).isGreaterThan(fronts.glow(60));
        assertThat(fronts.glow(130)).isZero();
        assertThat(new PalatineFlares.Fronts(200, 1, 0, 0).glow(200)).isLessThan(new PalatineFlares.Fronts(50, 1, 0, 0).glow(50) / 4);
        assertThat(new PalatineFlares.Fronts(300, 1.5, 0, 0).glow(PalatineFlares.REACH)).isZero();
        for (var source : List.of(SHARD, HEART))
        {
            for (int distance = 0; distance <= PalatineFlares.REACH; distance += 28)
            {
                double last = source.fronts(500).glow(distance);
                for (double t = 500; t < 600; t += 0.01)
                {
                    double glow = source.fronts(t).glow(distance);
                    // Ebbing, it never drops faster than the ebb itself: no flare is let go of while it still shows
                    assertThat(last - glow).as("the light %d off at %.2f s", distance, t).isLessThan(0.05);
                    last = glow;
                }
            }
        }
    }
}
