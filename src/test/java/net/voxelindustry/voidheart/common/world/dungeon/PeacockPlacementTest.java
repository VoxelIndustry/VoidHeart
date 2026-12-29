package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class PeacockPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 8;

    static Stream<Arguments> reliquaries()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.GEODE.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.GEODE, difficulty, layout, 7177L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("reliquaries")
    void peacocks_standOnWholeFloor_withTheirHeightOverThem_awayFromTheEntry(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        int count = 0;
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.PEACOCK)
                continue;
            count++;
            assertThat(GeodeGrowth.standsPeacock(grid, mob.x(), mob.y(), mob.z())).as("whole floor and room over the peacock of %s", blueprint).isTrue();
            boolean nearEntry = Math.abs(mob.x() - entry[0]) < GeodeGrowth.PEACOCK_FROM_ENTRY && Math.abs(mob.y() - entry[1]) < GeodeGrowth.PEACOCK_FROM_ENTRY
                                && Math.abs(mob.z() - entry[2]) < GeodeGrowth.PEACOCK_FROM_ENTRY;
            assertThat(nearEntry).as("peacock by the entry of %s", blueprint).isFalse();
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + 1 + GeodeGrowth.PEACOCK_MOB_CLEARANCE;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, GeodeGrowth.PEACOCK_HEADROOM);
                assertThat(near).as("%s beside the peacock of %s", other.mob(), blueprint).isFalse();
            }
        }
        assertThat(count).isLessThanOrEqualTo(GeodeGrowth.PEACOCKS_PER_SIZE[blueprint.size().ordinal()]);
    }

    @Test
    void everyReliquary_hasAPeacock_mostNearClusters()
    {
        int reliquaries = 0, kept = 0, near = 0, total = 0;
        for (var arguments : reliquaries().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            var grid = plan.grid();
            reliquaries++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.PEACOCK)
                    continue;
                any = true;
                total++;
                if (clusterWithin(grid, mob.x(), mob.y(), mob.z(), GeodeGrowth.PEACOCK_CLUSTER_REACH))
                    near++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Peacocks in %d of %d reliquaries, %d of %d near clusters%n", kept, reliquaries, near, total);
        assertThat(kept).as("reliquaries with a peacock").isEqualTo(reliquaries);
        assertThat(near).as("peacocks near clusters").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoPeacock()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.GEODE)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.PEACOCK);
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.PEACOCK);
        }
    }

    @Test
    void sameSeed_samePeacocks()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.PEACOCK).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.PEACOCK).toList();
        assertThat(second).isEqualTo(first);
    }

    private static boolean clusterWithin(DungeonGrid grid, int x, int y, int z, int reach)
    {
        for (int dy = -2; dy <= 3; dy++)
            for (int dz = -reach; dz <= reach; dz++)
                for (int dx = -reach; dx <= reach; dx++)
                {
                    var material = grid.material(x + dx, y + dy, z + dz);
                    if (material == CLUSTER_AZURIUM || material == CLUSTER_RUBRUM || material == CLUSTER_AZURIUM_HABITED || material == CLUSTER_RUBRUM_HABITED)
                        return true;
                }
        return false;
    }
}
