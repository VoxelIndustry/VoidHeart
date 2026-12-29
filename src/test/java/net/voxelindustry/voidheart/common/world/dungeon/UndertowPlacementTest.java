package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class UndertowPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> temples()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.TEMPLE.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.TEMPLE, difficulty, layout, 7919L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("temples")
    void undertows_hangInOpenRooms_awayFromTheEntryMobsAndEachOther(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        var undertows = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.UNDERTOW).toList();
        for (var mob : undertows)
        {
            assertThat(TempleHazards.fitsUndertow(grid, mob.x(), mob.y(), mob.z())).as("floor and open air over the undertow of %s", blueprint).isTrue();
            double dx = mob.x() - entry[0];
            double dy = mob.y() - entry[1];
            double dz = mob.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("undertow from the entry of %s", blueprint)
                    .isGreaterThanOrEqualTo(TempleHazards.UNDERTOW_FROM_ENTRY);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                if (other.mob() == DungeonMob.UNDERTOW)
                {
                    double ox = other.x() - mob.x(), oy = other.y() - mob.y(), oz = other.z() - mob.z();
                    assertThat(Math.sqrt(ox * ox + oy * oy + oz * oz)).as("undertows apart in %s", blueprint).isGreaterThanOrEqualTo(TempleHazards.UNDERTOW_SPACING);
                    continue;
                }
                int reach = other.mob().halfWidth + 1 + 1;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, TempleHazards.UNDERTOW_HEADROOM);
                assertThat(near).as("%s beside the undertow of %s", other.mob(), blueprint).isFalse();
            }
        }
    }

    @Test
    void everyTemple_hasAnUndertow_mostByBreathingOrPhasingFloor()
    {
        int temples = 0, kept = 0, total = 0, byHazard = 0, byTiles = 0, roomy = 0;
        for (var arguments : temples().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            temples++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.UNDERTOW)
                    continue;
                any = true;
                total++;
                var laid = plan.templeHazards();
                if (TempleHazards.hangsUndertow(plan.grid(), mob.x(), mob.y(), mob.z()))
                    roomy++;
                if (TempleHazards.hazardAround(laid, mob.x(), mob.y(), mob.z()) > 0)
                    byHazard++;
                if (laid.tiles().stream().anyMatch(tile -> Math.abs(tile[0] - mob.x()) + Math.abs(tile[2] - mob.z()) <= TempleHazards.UNDERTOW_HAZARD_REACH
                                                           && Math.abs(tile[1] + 1 - mob.y()) <= 2))
                    byTiles++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Undertows in %d of %d temples, %d in all, %d in open rooms, %d with veins or phasing floor in reach, %d near phasing floor%n", kept,
                temples, total, roomy, byHazard, byTiles);
        assertThat(roomy).as("undertows with room round them").isGreaterThanOrEqualTo(total * 9 / 10);
        assertThat(kept).as("temples with an undertow").isEqualTo(temples);
        assertThat(byHazard).as("undertows with breathing or phasing floor in reach").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoUndertow()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.TEMPLE)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.UNDERTOW);
        }
        assertThat(DungeonMob.UNDERTOW.weight).isZero();
    }

    @Test
    void sameSeed_sameUndertows()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.UNDERTOW).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.UNDERTOW).toList();
        assertThat(second).isEqualTo(first);
    }
}
