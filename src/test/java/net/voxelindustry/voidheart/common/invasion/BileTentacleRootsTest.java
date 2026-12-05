package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BileTentacleRootsTest
{
    @Test
    void aPoolHoldsOneTentacleToSoManyBlocksWithinACap()
    {
        assertThat(BileTentacleRoots.capFor(0)).isZero();
        assertThat(BileTentacleRoots.capFor(InvasionBalance.POOL_MIN_VOLUME)).isEqualTo(1);
        assertThat(BileTentacleRoots.capFor(InvasionBalance.BILE_TENTACLE_PER_VOLUME * 2)).isEqualTo(2);
        assertThat(BileTentacleRoots.capFor(InvasionBalance.POOL_MAX_VOLUME * 4)).isEqualTo(InvasionBalance.BILE_TENTACLE_MAX);
    }

    @Test
    void noTwoTentaclesStandSideBySide()
    {
        List<int[]> others = List.of(new int[] { 0, 0, 0 });
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                assertThat(BileTentacleRoots.apart(dx, 0, dz, others)).as("%d %d", dx, dz).isFalse();
        assertThat(BileTentacleRoots.apart(2, 0, 0, others)).isTrue();
        assertThat(BileTentacleRoots.apart(2, 0, 2, others)).isTrue();
        assertThat(BileTentacleRoots.apart(0, 2, 0, others)).isTrue();
    }

    @Test
    void layingThemOneByOneOverAPoolLeavesThemAllApart()
    {
        // A pool five by five, filled greedily as the breach does
        var laid = new ArrayList<int[]>();
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 5; z++)
                if (BileTentacleRoots.apart(x, 0, z, laid))
                    laid.add(new int[] { x, 0, z });
        for (int i = 0; i < laid.size(); i++)
            for (int j = i + 1; j < laid.size(); j++)
                assertThat(Math.max(Math.abs(laid.get(i)[0] - laid.get(j)[0]), Math.abs(laid.get(i)[2] - laid.get(j)[2]))).isGreaterThanOrEqualTo(2);
        assertThat(laid).hasSize(9);
    }
}
