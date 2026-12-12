package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A breach over water: which columns are wet, where its raft lies, where its ribs' tethers root, that its acid never touches water, and the cysts it
 * raises where it reaches only water.
 */
class BreachAtSeaTest
{
    private static final long  SEED  = 0x1234_5678_9ABCL;
    private static final float YAW   = 37;
    private static final int   SIZE  = 31;
    private static final int   WATER = 62;

    // ---- Wet columns

    @Test
    void aColumnIsWetWhereWaterLiesOverItsFloor()
    {
        assertThat(BreachWaters.wet(63, 40)).isTrue();
        assertThat(BreachWaters.wet(70, 70)).isFalse();
        assertThat(BreachWaters.waterTop(63)).isEqualTo(62);
    }

    @Test
    void theWetShareCountsTheColumnsUnderWater()
    {
        // The sea to the east of x = 0, land to the west
        float share = BreachWaters.wetShare((x, z) -> 63, (x, z) -> x >= 0 ? 40 : 63, 0, 0, 96, BreachWaters.SAMPLE_STEP);
        assertThat(share).isBetween(0.45F, 0.6F);
        assertThat(BreachWaters.wetShare((x, z) -> 63, (x, z) -> 40, 0, 0, 96, 8)).isEqualTo(1);
        assertThat(BreachWaters.wetShare((x, z) -> 70, (x, z) -> 70, 0, 0, 96, 8)).isZero();
    }

    // ---- The raft

    @Test
    void theRaftLiesWholeUnderTheCoreAndMostlyWithinTheRibcage()
    {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                assertThat(RaftFront.rafted(SEED, dx, dz)).as("The heart at %d %d", dx, dz).isTrue();
        assertThat(share(0, RaftFront.CAGE)).isGreaterThan(0.85F);
    }

    @Test
    void pastTheRibcageItBreaksIntoSkerriesThinningOutward()
    {
        float near = share(RaftFront.CAGE + 1, 22);
        float far = share(36, InvasionBalance.REACH_LAST);
        assertThat(near).isBetween(0.5F, 0.85F);
        assertThat(far).isBetween(0.25F, 0.6F);
        assertThat(far).isLessThan(near);
    }

    @Test
    void theSkerriesLieInClumpsNotScatteredBlocks()
    {
        // A rafted column's neighbours are far likelier rafted than the share alone would make them
        int rafted = 0, together = 0, sides = 0;
        for (int dx = 15; dx <= 45; dx++)
            for (int dz = -15; dz <= 15; dz++)
            {
                if (!RaftFront.rafted(SEED, dx, dz))
                    continue;
                rafted++;
                for (int[] side : new int[][] { { 1, 0 }, { 0, 1 } })
                {
                    sides++;
                    if (RaftFront.rafted(SEED, dx + side[0], dz + side[1]))
                        together++;
                }
            }
        float share = rafted / (31F * 31F);
        assertThat(together / (float) sides).isGreaterThan(share + 0.15F);
    }

    @Test
    void theRaftNeverChangesForABreach()
    {
        for (int dx = -48; dx <= 48; dx += 7)
            for (int dz = -48; dz <= 48; dz += 5)
                assertThat(RaftFront.rafted(SEED, dx, dz)).isEqualTo(RaftFront.rafted(SEED, dx, dz));
    }

    private static float share(float from, float to)
    {
        int rafted = 0, total = 0;
        for (int dx = -(int) to; dx <= to; dx++)
            for (int dz = -(int) to; dz <= to; dz++)
            {
                float distance = (float) Math.sqrt(dx * dx + dz * dz);
                if (distance < from || distance > to)
                    continue;
                total++;
                if (RaftFront.rafted(SEED, dx, dz))
                    rafted++;
            }
        return rafted / (float) total;
    }

    // ---- Tethers

    @Test
    void aRibsTetherRootsInTheMiddleOfItsMound()
    {
        for (int rib = 0; rib < InvasionBalance.RIBS; rib++)
        {
            var root = RibPlan.root(rib, YAW, SEED);
            // The mound at the water's top, where the rib's own root may have taken some of it
            var mound = new HashSet<Long>();
            for (var block : RibPlan.rib(rib, YAW, SEED))
                if (block.dy() == -1)
                    mound.add(BlockPos.asLong(block.dx(), 0, block.dz()));
            // The tether's trunk, its middle and the four beside it, lies under the mound
            for (int[] spread : new int[][] { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
                assertThat(mound).as("Rib %d's tether at %d %d", rib, root[0] + spread[0], root[1] + spread[1])
                        .contains(BlockPos.asLong(root[0] + spread[0], 0, root[1] + spread[1]));
        }
    }

    // ---- Pools

    @Test
    void aPoolCellMustLieDryWithNothingWetBesideIt()
    {
        var wet = new boolean[SIZE * SIZE];
        wet[cell(10, 10)] = true;
        assertThat(PoolContainment.dry(wet, SIZE, cell(10, 10))).isFalse();
        assertThat(PoolContainment.dry(wet, SIZE, cell(11, 10))).isFalse();
        assertThat(PoolContainment.dry(wet, SIZE, cell(10, 9))).isFalse();
        // Only beside, not across a corner, can acid flow into water
        assertThat(PoolContainment.dry(wet, SIZE, cell(11, 11))).isTrue();
        assertThat(PoolContainment.dry(wet, SIZE, cell(14, 10))).isTrue();
    }

    @Test
    void acidTouchingWaterIsFoundWhereverItTouches()
    {
        var pool = List.of(new BlockPos(0, 60, 0), new BlockPos(1, 60, 0), new BlockPos(0, 61, 0));
        assertThat(PoolContainment.touchesWater(pool, (x, y, z) -> false)).isFalse();
        // Water under it, beside it or over it, but its own acid never counts
        assertThat(PoolContainment.touchesWater(pool, (x, y, z) -> y == 59)).isTrue();
        assertThat(PoolContainment.touchesWater(pool, (x, y, z) -> x == 2)).isTrue();
        assertThat(PoolContainment.touchesWater(pool, (x, y, z) -> y == 62)).isTrue();
        assertThat(PoolContainment.touchesWater(pool, (x, y, z) -> pool.contains(new BlockPos(x, y, z)))).isFalse();
    }

    @Test
    void aLandPoolIsNeverDugBesideWater()
    {
        // Flat ground beside a strip of sea along z = 15; nothing dry near the water may hold a pool
        var heights = new int[SIZE * SIZE];
        var wet = new boolean[SIZE * SIZE];
        Arrays.fill(heights, 64);
        for (int x = 0; x < SIZE; x++)
        {
            wet[cell(x, 15)] = true;
            heights[cell(x, 15)] = WATER;
        }
        var dig = BasinFinder.dig(heights, SIZE, 15, 13, InvasionBalance.DIG_RADIUS, InvasionBalance.DIG_DEPTH, SEED, c -> PoolContainment.dry(wet, SIZE, c));
        assertThat(dig).isNotNull();
        for (int i = 0; i < dig.cells().size(); i++)
        {
            int cell = dig.cells().getInt(i);
            assertThat(cell / SIZE).as("A dug cell's row").isNotIn(14, 15, 16);
        }
    }

    // ---- Cysts

    @Test
    void aCystOverOpenWaterHoldsItsAcidOverTheWaterWalledOnEverySide()
    {
        var cyst = openSea();
        assertThat(cyst).isNotNull();
        int volume = cyst.fill().size();
        assertThat(volume).isBetween(InvasionBalance.POOL_MIN_VOLUME, InvasionBalance.POOL_MAX_VOLUME);

        var solid = new HashSet<Long>();
        for (var block : cyst.build())
            solid.add(BlockPos.asLong(block.x(), block.y(), block.z()));
        var acid = new ArrayList<BlockPos>();
        for (var block : cyst.fill())
        {
            assertThat(block.y()).as("Acid stands over the water's top").isGreaterThan(WATER);
            acid.add(new BlockPos(block.x(), block.y(), block.z()));
        }
        // Water lies everywhere at and under its top except where the cyst's floor is laid
        assertThat(PoolContainment.touchesWater(acid, (x, y, z) -> y <= WATER && !solid.contains(BlockPos.asLong(x, y, z)))).isFalse();
        // And nothing of the acid leans on open air at its sides: each side is acid or wall
        var own = new HashSet<Long>();
        acid.forEach(pos -> own.add(pos.asLong()));
        for (var pos : acid)
            for (var side : new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, -1, 0 } })
            {
                long beside = BlockPos.asLong(pos.getX() + side[0], pos.getY() + side[1], pos.getZ() + side[2]);
                assertThat(own.contains(beside) || solid.contains(beside)).as("Beside acid at %s", pos.toShortString()).isTrue();
            }
    }

    @Test
    void aCystIsLaidFloorFirstThenItsWallFromTheBottomUp()
    {
        var cyst = openSea();
        int lastY = Integer.MIN_VALUE;
        for (var block : cyst.build())
        {
            assertThat(block.y()).isGreaterThanOrEqualTo(lastY);
            lastY = block.y();
        }
        assertThat(cyst.build().getFirst().y()).isEqualTo(WATER);
        assertThat(cyst.build().getLast().y()).isEqualTo(WATER + CystPlan.HEIGHT);
    }

    @Test
    void noCystOverLandNorOverWaterThatIsntOpen()
    {
        var heights = new int[SIZE * SIZE];
        var wet = new boolean[SIZE * SIZE];
        Arrays.fill(heights, 64);
        assertThat(CystPlan.plan(heights, wet, SIZE, 15, 15, InvasionBalance.CYST_RADIUS, SEED, c -> true)).isNull();

        Arrays.fill(heights, WATER);
        Arrays.fill(wet, true);
        // A shore running through where its wall would stand
        for (int z = 0; z < SIZE; z++)
        {
            wet[cell(17, z)] = false;
            heights[cell(17, z)] = 64;
        }
        assertThat(CystPlan.plan(heights, wet, SIZE, 15, 15, InvasionBalance.CYST_RADIUS, SEED, c -> true)).isNull();
        // Nor over cells it isn't allowed, as another pool's
        Arrays.fill(wet, true);
        Arrays.fill(heights, WATER);
        assertThat(CystPlan.plan(heights, wet, SIZE, 15, 15, InvasionBalance.CYST_RADIUS, SEED, c -> c != cell(15, 15))).isNull();
    }

    // ---- What the sea floor rots back to

    @Test
    void theSeaFloorRotsToItsBiomesFloorNeverToDirt()
    {
        int sand = 0, gravel = 0, clay = 0;
        for (int x = 0; x < 60; x++)
            for (int z = 0; z < 60; z++)
            {
                var warm = SeaFloor.floor("warm_ocean", x, z);
                var cold = SeaFloor.floor("deep_cold_ocean", x, z);
                assertThat(warm).isIn("sand", "clay");
                assertThat(cold).isIn("gravel", "clay");
                if (warm.equals("sand"))
                    sand++;
                if (cold.equals("gravel"))
                    gravel++;
                if (warm.equals("clay"))
                    clay++;
            }
        // Clay now and then, the biome's own floor mostly
        assertThat(clay).isBetween(150, 700);
        assertThat(sand).isGreaterThan(2500);
        assertThat(gravel).isGreaterThan(2500);
        assertThat(SeaFloor.floor("river", 1, 1)).isIn("sand", "clay");
        assertThat(SeaFloor.floor("frozen_ocean", 1, 1)).isIn("gravel", "clay");
        // The same column always rots the same
        assertThat(SeaFloor.floor("ocean", 7, 13)).isEqualTo(SeaFloor.floor("ocean", 7, 13));
    }

    private static CystPlan.Cyst openSea()
    {
        var heights = new int[SIZE * SIZE];
        var wet = new boolean[SIZE * SIZE];
        Arrays.fill(heights, WATER);
        Arrays.fill(wet, true);
        return CystPlan.plan(heights, wet, SIZE, 15, 15, InvasionBalance.CYST_RADIUS, SEED, c -> true);
    }

    private static int cell(int x, int z)
    {
        return x + z * SIZE;
    }
}
