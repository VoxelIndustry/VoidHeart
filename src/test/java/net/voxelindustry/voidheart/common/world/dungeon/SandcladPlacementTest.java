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

class SandcladPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 8;

    static Stream<Arguments> wastes()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.GLASSED.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.GLASSED, difficulty, layout, 6151L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("wastes")
    void sandclads_standOnFirmGround_withTheirHeightOverThem_awayFromTheEntry(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        int count = 0;
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.SANDCLAD)
                continue;
            count++;
            var under = grid.material(mob.x(), mob.y() - 1, mob.z());
            assertThat(under).as("ground under the sandclad of %s", blueprint).isNotIn(BRITTLE_GLASS, SINKING_SAND);
            assertThat(under.isCube() && !under.isOpen()).as("floor %s under the sandclad of %s", under, blueprint).isTrue();
            for (int up = 0; up < GlassedDunes.SANDCLAD_HEADROOM; up++)
                assertThat(grid.material(mob.x(), mob.y() + up, mob.z()).isOpen()).as("room over the sandclad of %s", blueprint).isTrue();
            boolean nearEntry = Math.abs(mob.x() - entry[0]) < GlassedDunes.SANDCLAD_FROM_ENTRY && Math.abs(mob.y() - entry[1]) < GlassedDunes.SANDCLAD_FROM_ENTRY
                                && Math.abs(mob.z() - entry[2]) < GlassedDunes.SANDCLAD_FROM_ENTRY;
            assertThat(nearEntry).as("sandclad by the entry of %s", blueprint).isFalse();
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + GlassedDunes.SANDCLAD_MOB_CLEARANCE;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, GlassedDunes.SANDCLAD_HEADROOM);
                assertThat(near).as("%s beside the sandclad of %s", other.mob(), blueprint).isFalse();
            }
        }
        assertThat(count).isLessThanOrEqualTo(GlassedDunes.SANDCLADS_PER_SIZE[blueprint.size().ordinal()]);
    }

    @Test
    void everyWaste_hasASandclad_mostNearSand()
    {
        int wastes = 0, kept = 0, sandy = 0, total = 0;
        for (var arguments : wastes().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            var grid = plan.grid();
            wastes++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.SANDCLAD)
                    continue;
                any = true;
                total++;
                if (sandWithin(grid, mob.x(), mob.y(), mob.z(), GlassedDunes.SANDCLAD_SAND_REACH))
                    sandy++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Sandclads in %d of %d wastes, %d of %d near sand%n", kept, wastes, sandy, total);
        assertThat(kept).as("wastes with a sandclad").isEqualTo(wastes);
        assertThat(sandy).as("sandclads near sand").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoSandclad()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.GLASSED)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.SANDCLAD);
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.SANDCLAD);
        }
    }

    @Test
    void sameSeed_sameSandclads()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GLASSED, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.SANDCLAD).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.SANDCLAD).toList();
        assertThat(second).isEqualTo(first);
    }

    private static boolean sandWithin(DungeonGrid grid, int x, int y, int z, int reach)
    {
        for (int dy = -3; dy <= 1; dy++)
            for (int dz = -reach; dz <= reach; dz++)
                for (int dx = -reach; dx <= reach; dx++)
                {
                    var material = grid.material(x + dx, y + dy, z + dz);
                    if (material == SAND || material == SINKING_SAND)
                        return true;
                }
        return false;
    }
}
