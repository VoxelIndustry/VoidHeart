package net.voxelindustry.voidheart.common.content.oculus;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridLedger.PylonDisplay;
import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class OculusGridPayloadsTest
{
    private static final int      Y      = 64;
    private static final BlockPos TABLE  = new BlockPos(1, Y, 1);
    private static final BlockPos ENGINE = new BlockPos(-2, Y, 0);
    private static final BlockPos FURNACE = new BlockPos(22, Y, 0);
    private static final BlockPos STORE  = new BlockPos(12, Y, 2);
    private static final BlockPos FAR_MACHINE = new BlockPos(102, Y, 0);

    private static GridLayout.Pylon small(int x)
    {
        return new GridLayout.Pylon(new BlockPos(x, Y, 0), new BlockPos(x, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP);
    }

    /**
     * An engine at the first of three pylons in a chain feeds a furnace at the last, through the middle one whose field holds a store at rest. A fourth
     * pylon stands apart, feeding a machine of its own.
     */
    private static OculusGridPayloads.Layer layer()
    {
        var layout = GridLayout.link(List.of(small(0), small(10), small(20), small(100)), (a, b) -> true);
        var flow = new VoidGrid.Flow(layout, List.of(
                new PylonDisplay(30, Map.of(small(10).pos(), 30L), Map.of()),
                new PylonDisplay(30, Map.of(small(0).pos(), -30L, small(20).pos(), 30L), Map.of()),
                new PylonDisplay(30, Map.of(small(10).pos(), -30L), Map.of(FURNACE, 30L)),
                new PylonDisplay(5, Map.of(), Map.of(FAR_MACHINE, 5L))),
                Map.of(ENGINE, 30L), Set.of(STORE));
        var network = layout.network(List.of(TABLE));
        return OculusGridPayloads.collect(TABLE, flow, network);
    }

    @Test
    void showsOnlyThePylonsArcedToTheTable()
    {
        var layer = layer();

        assertThat(layer.nodes()).extracting(OculusGridPayloads.Node::bundle)
                .containsExactly(small(0).bundle(), small(10).bundle(), small(20).bundle());
        assertThat(layer.ends()).extracting(OculusGridPayloads.End::pos).doesNotContain(FAR_MACHINE);
    }

    @Test
    void eachArcCarriesWhatRunsAlongIt()
    {
        var layer = layer();

        assertThat(layer.links()).containsExactlyInAnyOrder(new OculusGridPayloads.Link(0, 1, 30), new OculusGridPayloads.Link(1, 2, 30));
    }

    @Test
    void sourcesMachinesAndStoresAreToldApartAndTiedToTheirPylons()
    {
        var layer = layer();
        var ends = layer.ends();

        var engine = ends.stream().filter(end -> end.pos().equals(ENGINE)).findFirst().orElseThrow();
        var furnace = ends.stream().filter(end -> end.pos().equals(FURNACE)).findFirst().orElseThrow();
        var store = ends.stream().filter(end -> end.pos().equals(STORE)).findFirst().orElseThrow();
        assertThat(engine.kind()).isEqualTo(OculusGridPayloads.Kind.SOURCE);
        assertThat(engine.given()).isEqualTo(30);
        assertThat(furnace.kind()).isEqualTo(OculusGridPayloads.Kind.MACHINE);
        assertThat(furnace.taken()).isEqualTo(30);
        assertThat(store.kind()).isEqualTo(OculusGridPayloads.Kind.STORE);

        assertThat(layer.ties()).contains(
                new OculusGridPayloads.Tie(ends.indexOf(engine), 0, -30),
                new OculusGridPayloads.Tie(ends.indexOf(furnace), 2, 30),
                new OculusGridPayloads.Tie(ends.indexOf(store), 1, 0));
    }

    @Test
    void aTableInNoFieldShowsNothing()
    {
        var layout = GridLayout.link(List.of(small(0)), (a, b) -> true);
        var flow = new VoidGrid.Flow(layout, List.of(PylonDisplay.IDLE), Map.of(), Set.of());

        var layer = OculusGridPayloads.collect(TABLE, flow, new BitSet());

        assertThat(layer.nodes()).isEmpty();
        assertThat(layer.ends()).isEmpty();
    }
}
