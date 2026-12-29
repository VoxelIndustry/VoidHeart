package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ColonyPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> trenches()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.DEPTHS.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.DEPTHS, difficulty, layout, 7919L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("trenches")
    void colonies_hangOverFloorWithRoom_awayFromTheEntryMobsAndEachOther(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.COLONY).toList())
        {
            assertThat(DepthsReef.fitsColony(grid, mob.x(), mob.y(), mob.z())).as("floor and room over the colony of %s", blueprint).isTrue();
            double dx = mob.x() - entry[0], dy = mob.y() - entry[1], dz = mob.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("colony from the entry of %s", blueprint)
                    .isGreaterThanOrEqualTo(DepthsReef.COLONY_FROM_ENTRY);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                if (other.mob() == DungeonMob.COLONY)
                {
                    double ox = other.x() - mob.x(), oy = other.y() - mob.y(), oz = other.z() - mob.z();
                    assertThat(Math.sqrt(ox * ox + oy * oy + oz * oz)).as("colonies apart in %s", blueprint)
                            .isGreaterThanOrEqualTo(DepthsReef.COLONY_SPACING);
                    continue;
                }
                int reach = other.mob().halfWidth + 1 + 1;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, DepthsReef.COLONY_HEADROOM);
                assertThat(near).as("%s beside the colony of %s", other.mob(), blueprint).isFalse();
            }
        }
    }

    @Test
    void everyTrench_hasAColony_mostHighEnoughToHangInFull()
    {
        int trenches = 0, kept = 0, total = 0, high = 0, byVents = 0;
        for (var arguments : trenches().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            trenches++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.COLONY)
                    continue;
                any = true;
                total++;
                if (DepthsReef.hangsColony(plan.grid(), mob.x(), mob.y(), mob.z(), DepthsReef.COLONY_HEADROOM, DepthsReef.COLONY_BREADTH))
                    high++;
                if (DepthsReef.ventsAround(plan.grid(), mob.x(), mob.y(), mob.z()) > 0)
                    byVents++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Colonies in %d of %d trenches, %d in all, %d high enough to hang in full, %d with smokers in reach%n", kept, trenches, total, high,
                byVents);
        assertThat(kept).as("trenches with a colony").isEqualTo(trenches);
        assertThat(high).as("colonies high enough to hang in full").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoCapMother()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.DEPTHS)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.COLONY);
        }
        assertThat(DungeonMob.COLONY.weight).isZero();
    }

    @Test
    void sameSeed_sameColonies()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.COLONY).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.COLONY).toList();
        assertThat(second).isEqualTo(first);
    }
}
