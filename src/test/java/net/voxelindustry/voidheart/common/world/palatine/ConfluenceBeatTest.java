package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ConfluenceBeatTest
{
    private static final long KEY = 1234L;
    private static final int REACH = 3000;

    /** Every tube the light runs down is conduit glass round a lit core from its foot to its top, as the halls are laid. */
    @Test
    void itsTubesAreTheOnesLaid()
    {
        var region = new PalatineRegion(KEY);
        var hearts = ConfluenceBeat.near(KEY, 0, 0, REACH);
        assertThat(hearts).isNotEmpty();
        long start = System.nanoTime();
        int again = ConfluenceBeat.near(KEY, 0, 0, 448).size();
        System.out.printf("%d confluences within %d, %d within 448 looked up in %.1f ms once settled%n", hearts.size(), REACH, again, (System.nanoTime() - start) / 1e6);
        for (var heart : hearts)
        {
            assertThat(heart.feeders()).hasSize(Confluence.FEEDERS);
            assertThat(heart.outflows()).hasSize(Confluence.OUTFLOWS);
            int laid = 0;
            int all = 0;
            for (var tubes : List.of(heart.feeders(), heart.outflows()))
            {
                for (var tube : tubes)
                {
                    assertThat(tube.top()).isGreaterThan(tube.foot());
                    for (int y = (int) tube.foot(); y < tube.top(); y++)
                    {
                        all++;
                        if (region.get((int) tube.x() - 2, y, (int) tube.z() - 2) == PalatineMaterial.CONDUIT
                                && region.get((int) tube.x() + 1, y, (int) tube.z() + 1) == PalatineMaterial.CONDUIT
                                && region.get((int) tube.x() - 1, y, (int) tube.z()) == PalatineMaterial.LIGHT)
                            laid++;
                    }
                }
            }
            assertThat((double) laid / all).as("how much of the tubes of the confluence at " + heart.x() + " " + heart.y() + " " + heart.z() + " stands").isGreaterThan(0.9);
        }
    }

    /** The drops reach the bulb's crown one after another, each sinks from there to the core, and the last comes in as the core beats. */
    @Test
    void theDropsGatherInTheBeat()
    {
        var heart = heart();
        double lastIn = 0;
        for (int n = 0; n < Confluence.FEEDERS; n++)
        {
            double enters = ConfluenceBeat.enters(n, Confluence.FEEDERS);
            assertThat(enters).isGreaterThan(lastIn);
            lastIn = enters;
            assertThat(holds(ConfluenceBeat.feederHeads(heart, n, enters), heart.feeders().getFirst().foot())).as("a head at the crown").isTrue();
            assertThat(ConfluenceBeat.gathering(heart, n, enters - 0.01)).isEqualTo(-1);
            assertThat(ConfluenceBeat.gathering(heart, n, enters)).isCloseTo(0, within(1e-6));
            assertThat(ConfluenceBeat.gathering(heart, n, enters + ConfluenceBeat.GATHER - 1e-6)).isCloseTo(1, within(1e-3));
        }
        assertThat(lastIn + ConfluenceBeat.GATHER).isCloseTo(ConfluenceBeat.PERIOD, within(1e-9));
        // The first outflow's drop parts after the core has beaten twice
        assertThat(ConfluenceBeat.PARTING).isGreaterThan(ConfluenceBeat.SECOND);
        assertThat(holds(ConfluenceBeat.outflowHeads(heart, 0, ConfluenceBeat.PARTING), heart.outflows().getFirst().top())).as("a head at the foot").isTrue();
    }

    /** Drops fall steadily through a beat's end, none jumping or going out. */
    @Test
    void theDropsFallOnFromBeatToBeat()
    {
        var heart = heart();
        double step = 0.05;
        for (double seconds = 0; seconds < ConfluenceBeat.PERIOD * 3; seconds += step)
        {
            double[] now = ConfluenceBeat.feederHeads(heart, 2, heart.since(seconds));
            double[] later = ConfluenceBeat.feederHeads(heart, 2, heart.since(seconds + step));
            for (double head : now)
            {
                double next = head - ConduitLight.FALL * step;
                if (next < heart.feeders().get(2).foot() - ConduitLight.TAIL + 1e-6)
                    continue;
                assertThat(holds(later, next)).as("the drop at %s after %s seconds a moment on", head, seconds).isTrue();
            }
        }
    }

    @Test
    void theCoreBeatsTwiceAndRests()
    {
        assertThat(ConfluenceBeat.light(0)).isCloseTo(ConfluenceBeat.REST, within(1e-9));
        assertThat(ConfluenceBeat.light(ConfluenceBeat.RISE)).isCloseTo(1, within(1e-9));
        assertThat(ConfluenceBeat.light(ConfluenceBeat.PERIOD)).isCloseTo(ConfluenceBeat.REST, within(1e-9));
        // Between the two it sinks, and the second lifts it again
        double between = ConfluenceBeat.light(ConfluenceBeat.SECOND + 0.05);
        assertThat(ConfluenceBeat.light(ConfluenceBeat.SECOND + ConfluenceBeat.RISE)).isGreaterThan(between - 0.2).isLessThan(1);
        double last = ConfluenceBeat.REST;
        for (double since = 0; since <= ConfluenceBeat.PERIOD; since += 0.01)
        {
            double light = ConfluenceBeat.light(since);
            assertThat(light).isBetween(ConfluenceBeat.REST - 1e-9, 1.0);
            assertThat(Math.abs(light - last)).as("the light runs on smoothly at " + since).isLessThan(0.06);
            last = light;
        }
    }

    private static boolean holds(double[] heads, double at)
    {
        return Arrays.stream(heads).anyMatch(head -> Math.abs(head - at) < 1e-6);
    }

    private static ConfluenceBeat.Heart heart()
    {
        var feeder = new ConfluenceBeat.Tube(0, 0, 20, 150);
        var outflow = new ConfluenceBeat.Tube(0, 0, -200, -20);
        return new ConfluenceBeat.Heart(0, 0, 0, 16, 7, Collections.nCopies(Confluence.FEEDERS, feeder), Collections.nCopies(Confluence.OUTFLOWS, outflow), 3.7);
    }
}
