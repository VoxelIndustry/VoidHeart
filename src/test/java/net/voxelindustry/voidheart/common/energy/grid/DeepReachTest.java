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
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> BASE   = key("base");

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key(String path)
    {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart_test", path));
    }

    private static DeepReach.Reach intoPocket(double radius)
    {
        return new DeepReach.Reach(HOME, new BlockPos(0, 64, 0), new BlockPos(4, 64, 0), net.minecraft.world.phys.Vec3.ZERO, POCKET,
                new BlockPos(1000, 64, 1000), radius, 7);
    }

    @Test
    void onward_givenAnotherPortalWithinWhatIsLeft_thenCarriesOnOutCenteredOnItsPartner()
    {
        var onward = DeepReach.onward(intoPocket(10), new BlockPos(1004, 64, 1000), BASE, new BlockPos(-50, 70, 20));

        assertThat(onward).isNotNull();
        assertThat(onward.farLevel()).isEqualTo(BASE);
        assertThat(onward.farCore()).isEqualTo(new BlockPos(-50, 70, 20));
        assertThat(onward.radius()).isEqualTo(6);
        assertThat(onward.covers(new BlockPos(-45, 70, 20))).isTrue();
        assertThat(onward.covers(new BlockPos(-43, 70, 20))).isFalse();
    }

    @Test
    void onward_givenAnotherPortal_thenStillDrawsAtTheFirstNearCore()
    {
        var onward = DeepReach.onward(intoPocket(10), new BlockPos(1004, 64, 1000), BASE, new BlockPos(-50, 70, 20));

        assertThat(onward).isNotNull();
        assertThat(onward.nearLevel()).isEqualTo(HOME);
        assertThat(onward.nearCore()).isEqualTo(new BlockPos(4, 64, 0));
        assertThat(onward.builtAt()).isEqualTo(7);
    }

    @Test
    void onward_givenAPortalPastWhatIsLeft_thenReachesNothing()
    {
        assertThat(DeepReach.onward(intoPocket(10), new BlockPos(1010, 64, 1000), BASE, BlockPos.ZERO)).isNull();
        assertThat(DeepReach.onward(intoPocket(10), new BlockPos(1020, 64, 1000), BASE, BlockPos.ZERO)).isNull();
    }

    @Test
    void onward_givenThePortalItCameInBy_thenReachesNothing()
    {
        assertThat(DeepReach.onward(intoPocket(10), new BlockPos(1000, 64, 1000), HOME, new BlockPos(4, 64, 0))).isNull();
    }

    @Test
    void combine_givenAnEndlessCore_thenStaysBounded()
    {
        assertThat(DeepReach.combine(List.of(core(Set.of(), 0, Long.MAX_VALUE), core(Set.of("a"), 0, 5)))).isEqualTo(Long.MAX_VALUE / 2);
    }
}
