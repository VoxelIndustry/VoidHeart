package net.voxelindustry.voidheart.common.world.dungeon;

import net.voxelindustry.voidheart.common.content.forest.TideClock;
import net.voxelindustry.voidheart.common.content.forest.TideFlood;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * In whole Corrupted Forests: every tide spring lies under a pool big enough to flood, its flood lies on solid ground clear of the entry with no plant in
 * the way, and every snare root hangs from leaves over just enough air to walk through, onto solid ground, clear of planned mobs. Across all of them, both
 * hazards turn up, and harder forests have more.
 */
class ForestHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    static Stream<Arguments> forests()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.FOREST, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7919L * seed + 13)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("forests")
    void everySpring_floodsItsPoolOverSolidGround(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        int[] entry = plan.entry();
        for (var spring : plan.tideSprings())
        {
            int x = spring[0], y = spring[1], z = spring[2];
            assertThat(grid.material(x, y, z)).isEqualTo(TIDE_SPRING);
            TideFlood.Cells fluid = (cx, cy, cz) -> grid.isInside(cx, cy, cz) && grid.material(cx, cy, cz) == FLUID;
            var surface = TideFlood.surface(fluid, x, y, z);
            assertThat(surface.size()).as("pool over the spring at %d %d %d in %s", x, y, z, blueprint).isGreaterThanOrEqualTo(ForestHazards.MIN_POOL);

            var rings = TideFlood.rings(surface, (cx, cy, cz) -> grid.isInside(cx, cy, cz) && grid.material(cx, cy, cz).isOpen(),
                    (cx, cy, cz) -> grid.isInside(cx, cy, cz) && grid.material(cx, cy, cz) != FLUID && !grid.material(cx, cy, cz).isPassable()
                                    && grid.material(cx, cy, cz).isCube(), TideClock.REACH);
            assertThat(rings).hasSize(TideClock.REACH + 1);
            assertThat(rings.getFirst()).as("sheet over the pool at %d %d %d", x, y, z).isNotEmpty();
            for (int ring = 1; ring < rings.size(); ring++)
            {
                for (var cell : rings.get(ring))
                {
                    assertThat(grid.material(cell[0], cell[1], cell[2]).isOpen()).isTrue();
                    double dx = cell[0] - entry[0], dy = cell[1] - entry[1], dz = cell[2] - entry[2];
                    assertThat(dx * dx + dy * dy + dz * dz).as("flood near the entry in %s", blueprint)
                            .isGreaterThan(ForestHazards.ENTRY_CLEARANCE * ForestHazards.ENTRY_CLEARANCE);
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("forests")
    void everySnare_hangsOverAWalkableGap(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var snare : plan.snareRoots())
        {
            int x = snare[0], y = snare[1], z = snare[2];
            assertThat(grid.material(x, y, z)).isEqualTo(SNARE_ROOT);
            assertThat(grid.material(x, y + 1, z)).as("crown over the snare at %d %d %d", x, y, z).isEqualTo(LEAVES);
            for (int dy = 1; dy < ForestHazards.SNARE_DROP; dy++)
                assertThat(grid.material(x, y - dy, z).isOpen()).as("air under the snare at %d %d %d", x, y, z).isTrue();
            var ground = grid.material(x, y - ForestHazards.SNARE_DROP, z);
            assertThat(ground.isPassable() || ground.isOpen()).as("ground under the snare at %d %d %d in %s", x, y, z, blueprint).isFalse();
            for (var mob : plan.mobs())
            {
                boolean under = Math.abs(mob.x() - x) <= mob.mob().halfWidth && Math.abs(mob.z() - z) <= mob.mob().halfWidth
                                && mob.y() <= y && mob.y() + mob.mob().height >= y - ForestHazards.SNARE_DROP + 1;
                assertThat(under).as("mob %s under the snare at %d %d %d", mob.mob(), x, y, z).isFalse();
            }
        }
    }

    @Test
    void bothHazardsTurnUp_moreInHarderForests()
    {
        int[] springs = new int[DungeonAddress.MAX_DIFFICULTY + 1];
        int[] snares = new int[DungeonAddress.MAX_DIFFICULTY + 1];
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int difficulty = 1; difficulty <= DungeonAddress.MAX_DIFFICULTY; difficulty++)
                {
                    for (int seed = 0; seed < 3; seed++)
                    {
                        var plan = DungeonPlan.generate(new DungeonBlueprint(size, DungeonTheme.FOREST, difficulty, layout, 104729L * seed + 7));
                        springs[difficulty] += plan.tideSprings().size();
                        snares[difficulty] += plan.snareRoots().size();
                    }
                }
            }
        }
        System.out.println("[Forest] springs by difficulty " + java.util.Arrays.toString(springs) + ", snares " + java.util.Arrays.toString(snares));
        assertThat(springs[1]).isPositive();
        assertThat(snares[1]).isPositive();
        assertThat(springs[DungeonAddress.MAX_DIFFICULTY]).isGreaterThan(springs[1]);
        assertThat(snares[DungeonAddress.MAX_DIFFICULTY]).isGreaterThan(snares[1]);
    }

    @Test
    void tideClock_risesHoldsAndDrainsRingByRing()
    {
        long seed = TideClock.seed(new net.minecraft.core.BlockPos(10, 64, -3));
        int period = TideClock.period(seed);
        int previous = Integer.MIN_VALUE;
        int risen = 0, drained = 0, high = 0, stirring = 0;
        for (long time = 0; time < period; time++)
        {
            int rings = TideClock.rings(seed, time);
            assertThat(rings).isBetween(-1, TideClock.REACH);
            if (previous != Integer.MIN_VALUE)
                assertThat(Math.abs(rings - previous)).as("one ring at a time at %d", time).isLessThanOrEqualTo(1);
            if (previous != Integer.MIN_VALUE && rings > previous)
                risen++;
            if (previous != Integer.MIN_VALUE && rings < previous)
                drained++;
            var stage = TideClock.stage(seed, time);
            if (stage == TideClock.Stage.HIGH)
            {
                high++;
                assertThat(rings).isEqualTo(TideClock.REACH);
            }
            if (stage == TideClock.Stage.STIRRING)
            {
                stirring++;
                assertThat(rings).isEqualTo(-1);
            }
            previous = rings;
        }
        assertThat(high).isEqualTo(TideClock.HIGH);
        assertThat(stirring).isEqualTo(TideClock.STIR);
        // Within one period the pool floods once and drains once; where the period starts may cut one of them in two
        assertThat(risen + drained).isBetween(2 * (TideClock.REACH + 1) - 1, 2 * (TideClock.REACH + 1) + 1);
        assertThat(TideClock.period(seed)).isBetween(TideClock.REST_MIN, TideClock.REST_MIN + TideClock.REST_SPREAD + 400);
    }

    @Test
    void tideFlood_staysLevelAndOnGround()
    {
        // A 3x3 pool at y 0 in a field of ground at y 0, with a hole in the ground two cells east of the pool
        TideFlood.Cells fluid = (x, y, z) -> y >= -2 && y <= 0 && x >= 0 && x <= 2 && z >= 0 && z <= 2;
        var surface = TideFlood.surface(fluid, 1, -3, 1);
        assertThat(surface).hasSize(9);
        TideFlood.Cells open = (x, y, z) -> y >= 1;
        TideFlood.Cells ground = (x, y, z) -> y <= 0 && !(x == 4 && z == 1) && !fluid.test(x, y, z);
        var rings = TideFlood.rings(surface, open, ground, 3);
        assertThat(rings.get(0)).hasSize(9);
        assertThat(rings.get(0)).allMatch(cell -> cell[1] == 1);
        assertThat(rings.get(1)).hasSize(12);
        assertThat(rings.stream().flatMap(java.util.List::stream)).noneMatch(cell -> cell[0] == 4 && cell[2] == 1);
        assertThat(rings.stream().flatMap(java.util.List::stream)).allMatch(cell -> cell[1] == 1);
    }
}
