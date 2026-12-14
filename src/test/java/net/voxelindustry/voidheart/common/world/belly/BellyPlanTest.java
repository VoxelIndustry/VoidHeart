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
        int x = CX + 12, z = CZ;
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

    @Test
    void whatRisesOutOfTheBileWalksUpOntoTheIsland()
    {
        // From every rising, a swimmer steps from the bile only onto ground level with the bile's top, the shore, and from there one block up onto the
        // island: never a full block's lip straight out of the bile
        for (var rising : BellyPlan.risings())
        {
            var seen = new HashSet<Long>();
            var queue = new ArrayDeque<int[]>();
            queue.add(rising);
            seen.add(key(rising[0], 0, rising[1]));
            boolean reached = false;
            while (!queue.isEmpty() && !reached)
            {
                var at = queue.poll();
                int from = top(at[0], at[1]);
                for (var step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                {
                    int x = at[0] + step[0], z = at[1] + step[1];
                    int to = top(x, z);
                    // The bile counts a block under the shore's top, so stepping out of it onto the island's own height is refused
                    if (to < 0 || to - from > 1 || !open(x, to + 1, z) || !open(x, to + 2, z) || !seen.add(key(x, 0, z)))
                        continue;
                    if (to == GROUND_Y && Math.hypot(x - CX, z - CZ) <= ISLAND_RADIUS)
                        reached = true;
                    queue.add(new int[] { x, z });
                }
            }
            assertThat(reached).as("from rising %d %d", rising[0], rising[1]).isTrue();
        }
    }

    /** @return the height a column is walked or swum at: its ground's top, or the bile's top one under it, or -1 for a wall */
    private int top(int x, int z)
    {
        if (plan.material(x, SEA_Y, z) == BellyMaterial.BILE)
            return SEA_Y - 1;
        if (solid(x, GROUND_Y, z))
            return open(x, GROUND_Y + 1, z) ? GROUND_Y : -1;
        return solid(x, SEA_Y, z) ? SEA_Y : -1;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) y << 20) | z;
    }
}
