package net.voxelindustry.voidheart.common.world.belly;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;

import static net.voxelindustry.voidheart.common.world.belly.BellyPlan.*;
import static org.assertj.core.api.Assertions.assertThat;

class BellyPlanTest
{
    private final BellyPlan plan = BellyPlan.get();

    private boolean open(int x, int y, int z)
    {
        var material = plan.material(x, y, z);
        return material == BellyMaterial.AIR || material == BellyMaterial.BILE;
    }

    private boolean solid(int x, int y, int z)
    {
        return !open(x, y, z);
    }

    @Test
    void nothingInsideReachesTheVoid()
    {
        // Every open block reached from the ledge, through air and bile, stays inside the plan's walls: its lining is whole
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        queue.add(new int[] { ARRIVAL_X, ARRIVAL_Y, ARRIVAL_Z });
        seen.add(key(ARRIVAL_X, ARRIVAL_Y, ARRIVAL_Z));
        int[][] steps = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            assertThat(at[0] > 0 && at[0] < WIDTH - 1 && at[1] > 0 && at[1] < HEIGHT - 1 && at[2] > 0 && at[2] < LENGTH - 1)
                    .as("open at %d %d %d", at[0], at[1], at[2]).isTrue();
            for (var step : steps)
            {
                int x = at[0] + step[0], y = at[1] + step[1], z = at[2] + step[2];
                if (open(x, y, z) && seen.add(key(x, y, z)))
                    queue.add(new int[] { x, y, z });
            }
        }
        assertThat(seen.size()).isGreaterThan(20_000);
        // And the lining stands between the flesh and the void all round
        for (int y = 0; y < HEIGHT; y++)
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                {
                    var material = plan.material(x, y, z);
                    if (material == BellyMaterial.AIR && !seen.contains(key(x, y, z)))
                        for (var step : steps)
                        {
                            var next = plan.material(x + step[0], y + step[1], z + step[2]);
                            assertThat(next == BellyMaterial.AIR || next == BellyMaterial.LINING).as("%s next to the void at %d %d %d", next, x, y, z).isTrue();
                        }
                }
    }

    @Test
    void theLedgeLeadsToTheIslandByJumps()
    {
        // Ground tops with room to stand, one jump of up to two blocks' gap apart
        var seen = new HashSet<Long>();
        var queue = new ArrayDeque<int[]>();
        queue.add(new int[] { ARRIVAL_X, ARRIVAL_Z });
        seen.add(key(ARRIVAL_X, 0, ARRIVAL_Z));
        boolean reached = false;
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            if (at[0] == HEART_X && at[1] == HEART_Z)
                reached = true;
            for (int dz = -3; dz <= 3; dz++)
                for (int dx = -3; dx <= 3; dx++)
                {
                    int x = at[0] + dx, z = at[1] + dz;
                    if (Math.hypot(dx, dz) > 3.01 || !standable(x, z) || !seen.add(key(x, 0, z)))
                        continue;
                    queue.add(new int[] { x, z });
                }
        }
        assertThat(reached).isTrue();
    }

    private boolean standable(int x, int z)
    {
        return solid(x, GROUND_Y, z) && open(x, GROUND_Y + 1, z) && open(x, GROUND_Y + 2, z) && open(x, GROUND_Y + 3, z);
    }

    @Test
    void theHeartStandsOnTheIslandAndTheSwallowedLandOnTheLedge()
    {
        assertThat(standable(HEART_X, HEART_Z)).isTrue();
        assertThat(standable(ARRIVAL_X, ARRIVAL_Z)).isTrue();
        // The heart has room round it to beat and be struck
        for (int dz = -2; dz <= 2; dz++)
            for (int dx = -2; dx <= 2; dx++)
                assertThat(standable(HEART_X + dx, HEART_Z + dz)).isTrue();
    }

    @Test
    void aSwallowedBoatComesUpOnOpenBile()
    {
        assertThat(plan.material(BOAT_X, SEA_Y, BOAT_Z)).isEqualTo(BellyMaterial.BILE);
        for (int dz = -1; dz <= 1; dz++)
            for (int dx = -1; dx <= 1; dx++)
            {
                assertThat(plan.material(BOAT_X + dx, SEA_Y, BOAT_Z + dz)).isEqualTo(BellyMaterial.BILE);
                assertThat(plan.material(BOAT_X + dx, SEA_Y + 1, BOAT_Z + dz)).isEqualTo(BellyMaterial.AIR);
                assertThat(plan.material(BOAT_X + dx, SEA_Y + 2, BOAT_Z + dz)).isEqualTo(BellyMaterial.AIR);
            }
    }

    @Test
    void theBileIsThreeDeepAndRibsArchOverhead()
    {
        int x = CX + 9, z = CZ;
        assertThat(plan.material(x, SEA_Y, z)).isEqualTo(BellyMaterial.BILE);
        assertThat(plan.material(x, SEA_Y - 2, z)).isEqualTo(BellyMaterial.BILE);
        assertThat(solid(x, SEA_Y - 3, z)).isTrue();
        long bones = 0;
        for (int y = 0; y < HEIGHT; y++)
            for (int xx = 0; xx < WIDTH; xx++)
                if (plan.material(xx, y, CZ) == BellyMaterial.BONE)
                    bones++;
        assertThat(bones).isGreaterThan(40);
        assertThat(BellyPlan.risings()).hasSizeGreaterThan(20);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) y << 20) | z;
    }
}
