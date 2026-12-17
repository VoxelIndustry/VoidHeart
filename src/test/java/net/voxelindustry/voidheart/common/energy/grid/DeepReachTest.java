package net.voxelindustry.voidheart.common.energy.grid;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DeepReachTest
{
    private static DeepReach.CoreSupply core(Set<Object> names, long exclusive, long total)
    {
        return new DeepReach.CoreSupply(names, exclusive, total);
    }

    @Test
    void combine_givenTwoCoresOnOneGrid_thenCountsWhatIsRoutedToThemOnce()
    {
        var grid = Set.<Object>of("grid");

        assertThat(DeepReach.combine(List.of(core(grid, 0, 2), core(grid, 0, 2)))).isEqualTo(2);
    }

    @Test
    void combine_givenEnergyWaitingAtEachCoreOfOneGrid_thenAddsThatUp()
    {
        var grid = Set.<Object>of("grid");

        // 3 and 1 waiting at each core, and at most 3 routed to either
        assertThat(DeepReach.combine(List.of(core(grid, 3, 5), core(grid, 1, 4)))).isEqualTo(7);
    }

    @Test
    void combine_givenCoresOnSeparateGrids_thenAddsThem()
    {
        assertThat(DeepReach.combine(List.of(core(Set.of("a"), 0, 2), core(Set.of("b"), 0, 2)))).isEqualTo(4);
    }

    @Test
    void combine_givenACoreOnBothOfTwoGrids_thenStillAddsTheGridsApart()
    {
        // The core on both shares with each, so the two that draw on nothing in common count
        assertThat(DeepReach.combine(List.of(core(Set.of("a"), 0, 2), core(Set.of("b"), 0, 3), core(Set.of("a", "b"), 0, 1)))).isEqualTo(5);
    }

    @Test
    void combine_givenACoreOnBothOfTwoGridsGettingMore_thenCountsIt()
    {
        assertThat(DeepReach.combine(List.of(core(Set.of("a"), 0, 2), core(Set.of("b"), 0, 3), core(Set.of("a", "b"), 0, 7)))).isEqualTo(7);
    }

    @Test
    void combine_givenManyCoresAndAFewSharing_thenWeighsTheSharingOnesApartFromTheRest()
    {
        // Thirteen cores, past what is weighed every way at once, but only three of them share anything
        var cores = new java.util.ArrayList<DeepReach.CoreSupply>();
        cores.add(core(Set.of("a"), 0, 2));
        cores.add(core(Set.of("b"), 0, 3));
        for (int i = 0; i < 10; i++)
            cores.add(core(Set.of("alone " + i), 0, 1));
        cores.add(core(Set.of("a", "b"), 0, 4));

        assertThat(DeepReach.combine(cores)).isEqualTo(15);
    }

    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> HOME   = key("home");
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> POCKET = key("pocket");

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key(String path)
    {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart_test", path));
    }

    private static DeepReach.Reach reach(BlockPos nearCore, BlockPos farCore, double radius)
    {
        return new DeepReach.Reach(HOME, nearCore.above(3), nearCore, net.minecraft.world.phys.Vec3.ZERO, POCKET, farCore, radius, 0);
    }

    private static GridLayout.Pylon pylon(int x, int z)
    {
        return new GridLayout.Pylon(new BlockPos(x, 64, z), new BlockPos(x, 65, z), VoidGridBalance.LARGE_RADIUS, VoidGridBalance.LARGE_CAP);
    }

    @Test
    void fedPylons_givenAReach_thenFeedsThePylonsWhoseBundlesItHolds()
    {
        var layout = GridLayout.link(List.of(pylon(1000, 1004), pylon(1000, 1020), pylon(1008, 1000)), (a, b) -> true);

        // 10 blocks left past the far portal at 1000 64 1000 holds the first and third bundles, not the second
        assertThat(DeepReach.fedPylons(layout, List.of(reach(BlockPos.ZERO, new BlockPos(1000, 64, 1000), 10)), new java.util.BitSet())).containsExactly(0, 2);
    }

    @Test
    void fedPylons_givenSeveralReachesOutOfOneCore_thenFeedsWhatAnyOfThemHolds()
    {
        var layout = GridLayout.link(List.of(pylon(1000, 1004), pylon(1000, 1020)), (a, b) -> true);
        var far = new BlockPos(1000, 64, 1000);

        assertThat(DeepReach.fedPylons(layout, List.of(reach(BlockPos.ZERO, far, 5), reach(BlockPos.ZERO, far, 22)), new java.util.BitSet())).containsExactly(0, 1);
    }

    @Test
    void fedPylons_givenPylonsLeftOut_thenSkipsThem()
    {
        var layout = GridLayout.link(List.of(pylon(1000, 1004), pylon(1008, 1000)), (a, b) -> true);
        var leftOut = new java.util.BitSet();
        leftOut.set(0);

        assertThat(DeepReach.fedPylons(layout, List.of(reach(BlockPos.ZERO, new BlockPos(1000, 64, 1000), 10)), leftOut)).containsExactly(1);
    }

    @Test
    void combine_givenAnEndlessCore_thenStaysBounded()
    {
        assertThat(DeepReach.combine(List.of(core(Set.of(), 0, Long.MAX_VALUE), core(Set.of("a"), 0, 5)))).isEqualTo(Long.MAX_VALUE / 2);
    }
}
