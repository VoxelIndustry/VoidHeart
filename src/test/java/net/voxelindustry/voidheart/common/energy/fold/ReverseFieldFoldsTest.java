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
}
