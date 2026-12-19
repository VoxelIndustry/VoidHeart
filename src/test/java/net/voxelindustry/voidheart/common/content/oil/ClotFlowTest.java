package net.voxelindustry.voidheart.common.content.oil;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ClotFlowTest
{
    @Test
    void clot_flowsBackWholeOverItsTicks_thenEnds()
    {
        var flow = ClotFlow.EMPTY.with(10, Clotting.FLOW_TICKS);
        float healed = 0;
        for (int tick = 0; tick < Clotting.FLOW_TICKS; tick++)
        {
            var step = flow.step();
            assertThat(step.heal()).isCloseTo(10F / Clotting.FLOW_TICKS, within(1e-4F));
            healed += step.heal();
            flow = step.rest();
        }
        assertThat(healed).isCloseTo(10, within(1e-3F));
        assertThat(flow.isEmpty()).isTrue();
    }

    @Test
    void clots_flowSideBySide()
    {
        var flow = ClotFlow.EMPTY.with(4, 4).with(8, 2);
        assertThat(flow.step().heal()).isCloseTo(1 + 4, within(1e-4F));
        var rest = flow.step().rest().step().rest();
        assertThat(rest.clots()).hasSize(1);
        assertThat(rest.step().heal()).isCloseTo(1, within(1e-4F));
    }

    @Test
    void nothingClots_fromNothing()
    {
        assertThat(ClotFlow.EMPTY.with(0, Clotting.FLOW_TICKS).isEmpty()).isTrue();
        assertThat(ClotFlow.EMPTY.step().heal()).isZero();
    }

    @Test
    void share_growsWithTheBrewAndStopsAtItsStrongest()
    {
        assertThat(Clotting.share(0)).isEqualTo(0.4F);
        assertThat(Clotting.share(1)).isGreaterThan(Clotting.share(0));
        assertThat(Clotting.share(2)).isGreaterThan(Clotting.share(1));
        assertThat(Clotting.share(9)).isEqualTo(Clotting.share(2));
    }
}
