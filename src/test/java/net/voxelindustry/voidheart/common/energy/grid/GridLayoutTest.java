package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GridLayoutTest
{
    private static final int Y = 64;

    private static GridLayout.Pylon small(int x)
    {
        return new GridLayout.Pylon(new BlockPos(x, Y, 0), new BlockPos(x, Y + 1, 0), VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP);
    }

    private static GridLayout.Pylon large(int x)
    {
        return new GridLayout.Pylon(new BlockPos(x, Y, 0), new BlockPos(x, Y + 1, 0), VoidGridBalance.LARGE_RADIUS, VoidGridBalance.LARGE_CAP);
    }

    private static GridLayout.Pylon lantern(int x)
    {
        return GridLayout.Pylon.lantern(new BlockPos(x, Y + 1, 0), VoidGridBalance.LANTERN_CAP);
    }

    private static int arcs(GridLayout.Pylon... pylons)
    {
        return GridLayout.link(List.of(pylons), (a, b) -> true).arcs().length;
    }

    @Test
    void twoSmallPylonsArcOnlyWhileTheirFieldsTouch()
    {
        assertThat(arcs(small(0), small(12))).isEqualTo(1);
        assertThat(arcs(small(0), small(13))).isZero();
    }

    @Test
    void aLanternArcsHalfAsFarAgainAsASmallPylon()
    {
        assertThat(arcs(small(0), lantern(18))).isEqualTo(1);
        assertThat(arcs(small(0), lantern(19))).isZero();
        assertThat(arcs(lantern(0), lantern(18))).isEqualTo(1);
        assertThat(arcs(lantern(0), lantern(19))).isZero();
    }

    @Test
    void aLanternStretchesAnArcToALargePylonToo()
    {
        assertThat(arcs(large(0), lantern(33))).isEqualTo(1);
        assertThat(arcs(large(0), lantern(34))).isZero();
    }

    @Test
    void aLanternHoldsNoField()
    {
        var lantern = lantern(0);
        assertThat(lantern.covers(lantern.bundle())).isFalse();
        assertThat(lantern.covers(new BlockPos(1, Y + 1, 0))).isFalse();
        var layout = GridLayout.link(List.of(lantern, small(5)), (a, b) -> true);
        assertThat(layout.covering(new BlockPos(1, Y + 1, 0))).containsExactly(1);
    }

    @Test
    void aLanternChainCarriesEnergyFromPylonToPylon()
    {
        // 18 + 18 + 18 blocks of lanterns between two small pylons 54 apart, which alone could never arc
        var layout = GridLayout.link(List.of(small(0), lantern(18), lantern(36), small(54)), (a, b) -> true);
        assertThat(layout.arcs().length).isEqualTo(3);
    }

    @Test
    void aTableInAFieldSeesThePylonsAndLanternsArcedToIt()
    {
        // 0 and 12 arc, the lantern at 21 arcs to 12, and 60 stands alone
        var layout = GridLayout.link(List.of(small(0), small(12), lantern(21), small(60)), (a, b) -> true);
        var network = layout.network(List.of(new BlockPos(2, Y, 0)));

        assertThat(network.get(0)).isTrue();
        assertThat(network.get(1)).isTrue();
        assertThat(network.get(2)).isTrue();
        assertThat(network.get(3)).isFalse();
    }

    @Test
    void aTableOutsideEveryFieldIsInNoNetwork()
    {
        var layout = GridLayout.link(List.of(small(0), lantern(9)), (a, b) -> true);

        assertThat(layout.network(List.of(new BlockPos(9, Y + 1, 2))).isEmpty()).isTrue();
        assertThat(layout.network(List.of(new BlockPos(40, Y, 0))).isEmpty()).isTrue();
    }

    @Test
    void aLanternLetsATableSeeAsFarAsASmallBundle()
    {
        assertThat(GridLayout.sightRadius(lantern(0))).isEqualTo(VoidGridBalance.SMALL_RADIUS);
        assertThat(GridLayout.sightRadius(large(0))).isEqualTo(VoidGridBalance.LARGE_RADIUS);
    }
}
