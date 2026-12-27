package net.voxelindustry.voidheart.common.content.star.nursery;

import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SluiceFlowTest
{
    private static final int ROUTE = RelayNetwork.ROUTE_INTERVAL_TICKS;

    @Test
    void aSourceSharedAmongFewerSluicesRunsWiderInEach()
    {
        int[] sluices = { 8, 4, 2, 1 };
        for (int width = 1; width <= SluiceFlow.WIDEST; width++)
        {
            var flow = new SluiceFlow();
            for (int time = 0; time < 200; time++)
            {
                if (time % ROUTE == 0)
                    flow.pass(RelayNetwork.TRANSFER_AMOUNT / sluices[width - 1], time);
                assertThat(flow.width(time)).as("among " + sluices[width - 1] + " at " + time).isEqualTo(width);
            }
        }
    }

    @Test
    void moreShowsAtOnceAndLessOnlyOnceItLasts()
    {
        var flow = new SluiceFlow();
        assertThat(flow.width(0)).isZero();
        long time = 0;
        for (; time < 100; time += ROUTE)
            flow.pass(30, time);
        assertThat(flow.width(time)).isEqualTo(1);
        flow.pass(250, time);
        flow.pass(250, time += ROUTE);
        assertThat(flow.width(time)).isEqualTo(SluiceFlow.WIDEST);
        // A route missed is not less
        assertThat(flow.width(time + 2 * ROUTE - 1)).isEqualTo(SluiceFlow.WIDEST);
        for (int route = 0; route < 6; route++)
            flow.pass(30, time += ROUTE);
        assertThat(flow.width(time)).isEqualTo(1);
        flow.stop();
        assertThat(flow.width(time)).isZero();
    }
}
