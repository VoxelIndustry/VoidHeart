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

class RimeHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 3;

    static Stream<Arguments> bastions()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.RIME.comesIn(size))
                continue;
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < SEEDS; seed++)
                {
                    int difficulty = DungeonAddress.MIN_DIFFICULTY + seed * 2;
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.RIME, difficulty, layout, 6151L * (seed + 1) + size.ordinal() * 31L + layout.ordinal())));
                }
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("bastions")
    void icicles_hangFromCeilingsOverRoomToStandUnder(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != ICICLE_TIP)
                return;

            int length = 1;
            while (grid.material(x, y + length, z) == ICICLE_MIDDLE || grid.material(x, y + length, z) == ICICLE_BASE)
                length++;
            assertThat(length).as("icicle at %d %d %d of %s", x, y, z, blueprint).isLessThanOrEqualTo(RimeHazards.MAX_ICICLE);
            if (length > 1)
                assertThat(grid.material(x, y + length - 1, z)).as("top of icicle at %d %d %d", x, y, z).isEqualTo(ICICLE_BASE);
            var ceiling = grid.material(x, y + length, z);
            assertThat(ceiling.isAnchor() && ceiling.isCube()).as("ceiling %s over icicle at %d %d %d", ceiling, x, y, z).isTrue();

            int open = 0;
            while (grid.material(x, y - open - 1, z).isOpen())
                open++;
            assertThat(open).as("room under icicle at %d %d %d of %s", x, y, z, blueprint)
                    .isBetween(RimeHazards.ICICLE_CLEARANCE, RimeHazards.ICICLE_MAX_DROP);
            var floor = grid.material(x, y - open - 1, z);
            assertThat(floor.isCube() && !floor.isOpen()).as("floor %s under icicle at %d %d %d", floor, x, y, z).isTrue();
        });
    }

    @ParameterizedTest
    @MethodSource("bastions")
    void segments_onlyFormWholeIcicles(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        forEach(grid, (x, y, z) ->
        {
            var material = grid.material(x, y, z);
            if (material == ICICLE_BASE || material == ICICLE_MIDDLE)
            {
                var below = grid.material(x, y - 1, z);
                assertThat(below == ICICLE_MIDDLE || below == ICICLE_TIP).as("under %s at %d %d %d", material, x, y, z).isTrue();
            }
        });
    }

    @ParameterizedTest
    @MethodSource("bastions")
    void breaches_blowIntoAClearStream(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != BREACH)
                return;
            var facing = DungeonCell.facing(grid.cell(x, y, z));
            assertThat(facing.getAxis().isHorizontal()).isTrue();
            for (int step = 1; step <= RimeHazards.BREACH_MIN_REACH; step++)
                assertThat(RimeHazards.blowsThrough(grid.material(x + facing.getStepX() * step, y, z + facing.getStepZ() * step)))
                        .as("stream of breach at %d %d %d facing %s, step %d, of %s", x, y, z, facing, step, blueprint).isTrue();
        });
    }

    @ParameterizedTest
    @MethodSource("bastions")
    void effigies_standInTheWallFacingWhereTheirMobStood(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var effigy : plan.effigies())
        {
            int x = effigy.x(), y = effigy.y(), z = effigy.z();
            short lower = grid.cell(x, y, z);
            short upper = grid.cell(x, y + 1, z);
            assertThat(DungeonCell.material(lower)).isEqualTo(EFFIGY);
            assertThat(DungeonCell.flipped(lower)).isFalse();
            assertThat(DungeonCell.material(upper)).isEqualTo(EFFIGY);
            assertThat(DungeonCell.flipped(upper)).isTrue();
            var facing = DungeonCell.facing(lower);
            assertThat(DungeonCell.facing(upper)).isEqualTo(facing);
            assertThat(RimeHazards.canBeFrozen(effigy.mob())).isTrue();

            int fx = x + facing.getStepX(), fz = z + facing.getStepZ();
            assertThat(grid.material(fx, y, fz).isPassable()).as("front %s of effigy at %d %d %d of %s", grid.material(fx, y, fz), x, y, z, blueprint).isTrue();
            assertThat(grid.material(fx, y + 1, fz).isPassable()).as("front %s of effigy at %d %d %d of %s", grid.material(fx, y + 1, fz), x, y, z, blueprint).isTrue();
            assertThat(plan.mobs()).as("mobs still standing in front of effigy at %d %d %d", x, y, z)
                    .noneMatch(mob -> mob.x() == fx && mob.y() == y && mob.z() == fz);
            assertThat(plan.effigyAt(x, y, z)).isEqualTo(effigy.mob());
        }
    }

    @Test
    void mediumBastions_haveEveryHazard()
    {
        int icicles = 0;
        int breaches = 0;
        int effigies = 0;
        for (int seed = 0; seed < 4; seed++)
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.RIME, 3, DungeonLayout.BURIED, 9973L * (seed + 1)));
            var counts = new int[DungeonMaterial.values().length];
            forEach(plan.grid(), (x, y, z) -> counts[plan.grid().material(x, y, z).ordinal()]++);
            icicles += counts[ICICLE_TIP.ordinal()];
            breaches += counts[BREACH.ordinal()];
            effigies += plan.effigies().size();
        }
        assertThat(icicles).as("icicles").isGreaterThan(4);
        assertThat(breaches).as("breaches").isGreaterThan(2);
        assertThat(effigies).as("effigies").isGreaterThan(1);
    }

    @ParameterizedTest
    @MethodSource("bastions")
    void aurochs_standOnAWideFloorWithRoomOverIt(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.AUROCHS)
                continue;
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dz = -1; dz <= 1; dz++)
                {
                    var floor = grid.material(mob.x() + dx, mob.y() - 1, mob.z() + dz);
                    assertThat(floor.isCube() && !floor.isOpen()).as("floor %s under aurochs at %d %d %d of %s", floor, mob.x(), mob.y(), mob.z(), blueprint).isTrue();
                    for (int up = 0; up <= 2; up++)
                        assertThat(grid.material(mob.x() + dx, mob.y() + up, mob.z() + dz).isPassable()).as("room over aurochs at %d %d %d", mob.x(), mob.y(), mob.z()).isTrue();
                }
            }
            double dx = mob.x() - entry[0];
            double dy = mob.y() - entry[1];
            double dz = mob.z() - entry[2];
            assertThat(dx * dx + dy * dy + dz * dz).as("aurochs from the entry of %s", blueprint).isGreaterThan(RimeHazards.ENTRY_CLEARANCE * RimeHazards.ENTRY_CLEARANCE);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + RimeHazards.AUROCHS_MOB_CLEARANCE;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach && Math.abs(other.y() - mob.y()) <= other.mob().height + 1;
                assertThat(near).as("%s beside aurochs at %d %d %d of %s", other.mob(), mob.x(), mob.y(), mob.z(), blueprint).isFalse();
            }
        }
    }

    @Test
    void mostBastions_haveAnAurochs()
    {
        int total = 0;
        int kept = 0;
        for (var arguments : bastions().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            total++;
            if (plan.mobs().stream().anyMatch(mob -> mob.mob() == DungeonMob.AUROCHS))
                kept++;
        }
        assertThat(kept).as("bastions with an aurochs").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoAurochs()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.RIME)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.AUROCHS);
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.AUROCHS);
        }
    }

    @Test
    void otherThemes_haveNone()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.RIME || !theme.comesIn(DungeonSize.MEDIUM))
                continue;
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, theme, 3, DungeonLayout.BURIED, 4243L));
            assertThat(plan.effigies()).as("effigies of %s", theme).isEmpty();
            forEach(plan.grid(), (x, y, z) ->
            {
                var material = plan.grid().material(x, y, z);
                assertThat(material == ICICLE_TIP || material == BREACH || material == EFFIGY).as("%s at %d %d %d of %s", material, x, y, z, theme).isFalse();
            });
        }
    }

    @Test
    void sameSeed_sameHazards()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.RIME, 4, DungeonLayout.FLOATING, 1337L);
        var first = DungeonPlan.generate(blueprint);
        var second = DungeonPlan.generate(blueprint);
        assertThat(second.effigies()).isEqualTo(first.effigies());
        forEach(first.grid(), (x, y, z) -> assertThat(second.grid().cell(x, y, z)).isEqualTo(first.grid().cell(x, y, z)));
    }

    private interface CellVisitor
    {
        void visit(int x, int y, int z);
    }

    private static void forEach(DungeonGrid grid, CellVisitor visitor)
    {
        for (int y = 1; y < grid.height - 1; y++)
            for (int z = 1; z < grid.depth - 1; z++)
                for (int x = 1; x < grid.width - 1; x++)
                    visitor.visit(x, y, z);
    }
}
