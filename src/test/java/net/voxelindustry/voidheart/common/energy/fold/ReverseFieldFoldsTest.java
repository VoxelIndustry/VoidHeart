package net.voxelindustry.voidheart.common.energy.fold;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import net.voxelindustry.voidheart.common.energy.grid.GridLayout;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReverseFieldFoldsTest
{
    private static final BlockPos CENTER = new BlockPos(100, 70, -40);
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> NETHER =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.Identifier.withDefaultNamespace("the_nether"));

    private static GridLayout.Pylon pylonAt(BlockPos bundle)
    {
        return new GridLayout.Pylon(bundle.below(), bundle, VoidGridBalance.SMALL_RADIUS, VoidGridBalance.SMALL_CAP);
    }

    @Test
    void reachesPylonsAndLanternsWithinTheRecordedRadiusOnly()
    {
        int radius = CradleBalance.RECORD_RADIUS;
        var layout = new GridLayout(List.of(
                pylonAt(CENTER.offset(radius, 0, 0)),
                pylonAt(CENTER.offset(radius + 1, 0, 0)),
                GridLayout.Pylon.lantern(CENTER.offset(0, -radius, 0), VoidGridBalance.LANTERN_CAP),
                pylonAt(CENTER.offset(radius, radius, 0))
        ), new int[0][]);

        assertThat(ReverseFieldFolds.reachedPylons(layout, CENTER, new BitSet())).containsExactly(0, 2);
    }

    @Test
    void leavesOutThePylonsItWasToldTo()
    {
        var layout = new GridLayout(List.of(pylonAt(CENTER), pylonAt(CENTER.east(4))), new int[0][]);
        var leftOut = new BitSet();
        leftOut.set(0);

        assertThat(ReverseFieldFolds.reachedPylons(layout, CENTER, leftOut)).containsExactly(1);
    }

    @Test
    void keepsWhatItReachedUntilTheLayoutOrTargetChanges()
    {
        var cache = new java.util.HashMap<ReverseFieldFolds.Key, ReverseFieldFolds.Reach>();
        var key = new ReverseFieldFolds.Key(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.Identifier.withDefaultNamespace("overworld")), BlockPos.ZERO);
        var target = new ReverseFieldFoldTile.Target(NETHER, CENTER);
        var layout = new GridLayout(List.of(pylonAt(CENTER)), new int[0][]);
        int[] computed = { 0 };
        java.util.function.Supplier<int[]> compute = () ->
        {
            computed[0]++;
            return new int[]{ 0 };
        };

        ReverseFieldFolds.cachedReach(cache, key, layout, target, compute);
        ReverseFieldFolds.cachedReach(cache, key, layout, target, compute);
        assertThat(computed[0]).as("same layout and target").isEqualTo(1);

        var rebuilt = new GridLayout(List.of(pylonAt(CENTER)), new int[0][]);
        ReverseFieldFolds.cachedReach(cache, key, rebuilt, target, compute);
        assertThat(computed[0]).as("a rebuilt layout, even an equal one").isEqualTo(2);

        ReverseFieldFolds.cachedReach(cache, key, rebuilt, new ReverseFieldFoldTile.Target(NETHER, CENTER.east(64)), compute);
        assertThat(computed[0]).as("aimed elsewhere").isEqualTo(3);
    }
}
