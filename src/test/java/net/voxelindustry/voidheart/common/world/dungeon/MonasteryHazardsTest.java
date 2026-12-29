package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class MonasteryHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 4;

    static Stream<Arguments> monasteries()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.MONASTERY.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed;
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.MONASTERY, difficulty, DungeonLayout.FLOATING, 5381L * (seed + 1) + size.ordinal() * 17L)));
            }
        }
        return all.stream();
    }

    @Test
    void monastery_alwaysFloats()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MONASTERY, 5, DungeonLayout.BURIED, 11L);
        assertThat(blueprint.layout()).isEqualTo(DungeonLayout.FLOATING);
        assertThat(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.RIME, 5, DungeonLayout.BURIED, 11L).layout()).isEqualTo(DungeonLayout.BURIED);
    }

    @ParameterizedTest
    @MethodSource("monasteries")
    void crumblingRock_liesOnEdgesOverADrop_withNothingOnIt(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        int[] entry = plan.entry();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != CRUMBLE)
                return;
            assertThat(grid.material(x, y + 1, z).isOpen()).as("over crumbling rock at %d %d %d of %s", x, y, z, blueprint).isTrue();
            assertThat(grid.material(x, y + 2, z).isPassable()).as("headroom over crumbling rock at %d %d %d of %s", x, y, z, blueprint).isTrue();
            boolean overDrop = false;
            for (var side : Direction.Plane.HORIZONTAL)
            {
                int open = 0;
                while (open < MonasteryHazards.DROP && grid.material(x + side.getStepX(), y - open, z + side.getStepZ()).isOpen())
                    open++;
                overDrop |= open >= MonasteryHazards.DROP;
            }
            assertThat(overDrop).as("drop beside crumbling rock at %d %d %d of %s", x, y, z, blueprint).isTrue();
            double dx = x - entry[0], dy = y - entry[1], dz = z - entry[2];
            assertThat(dx * dx + dy * dy + dz * dz).as("crumbling rock at %d %d %d by the entry of %s", x, y, z, blueprint)
                    .isGreaterThan(MonasteryHazards.ENTRY_CLEARANCE * MonasteryHazards.ENTRY_CLEARANCE);
        });
    }

    @ParameterizedTest
    @MethodSource("monasteries")
    void yokes_blowAcrossTheirBeam_overAFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        int found = 0;
        for (var yoke : plan.yokes())
        {
            short cell = grid.cell(yoke.x(), yoke.y(), yoke.z());
            assertThat(DungeonCell.material(cell)).isEqualTo(GUST);
            assertThat(DungeonCell.facing(cell)).isEqualTo(yoke.wind());
            assertThat(yoke.wind().getAxis().isHorizontal()).isTrue();

            var floor = grid.material(yoke.x(), yoke.y() - MonasteryHazards.BEAM_HEIGHT - 1, yoke.z());
            assertThat(floor.isOpen()).as("floor %s under yoke %s of %s", floor, yoke, blueprint).isFalse();
            var under = grid.material(yoke.x(), yoke.y() - 1, yoke.z());
            assertThat(under == BELL || under.isPassable()).as("%s under yoke %s of %s", under, yoke, blueprint).isTrue();

            var across = yoke.wind().getClockWise();
            for (int side = -1; side <= 1; side += 2)
            {
                var beam = grid.material(yoke.x() + across.getStepX() * side, yoke.y(), yoke.z() + across.getStepZ() * side);
                assertThat(beam).as("beam beside yoke %s of %s", yoke, blueprint).isEqualTo(FRAME);
            }
        }
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) == GUST)
                assertThat(plan.yokes()).as("yoke at %d %d %d of %s", x, y, z, blueprint).anyMatch(yoke -> yoke.x() == x && yoke.y() == y && yoke.z() == z);
        });
    }

    @ParameterizedTest
    @MethodSource("monasteries")
    void nets_hangOverLongFalls(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != NET)
                return;
            boolean held = false;
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var beside = grid.material(x + side.getStepX(), y, z + side.getStepZ());
                held |= beside == NET || beside == ROCK || beside == ROCK_NATIVE;
            }
            assertThat(held).as("net at %d %d %d of %s tied to nothing", x, y, z, blueprint).isTrue();
        });
    }

    @Test
    void mediumMonasteries_haveEveryHazard()
    {
        int crumbles = 0;
        int nets = 0;
        int yokes = 0;
        for (int seed = 0; seed < 4; seed++)
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MONASTERY, 3, DungeonLayout.FLOATING, 7919L * (seed + 1)));
            var counts = new int[DungeonMaterial.values().length];
            forEach(plan.grid(), (x, y, z) -> counts[plan.grid().material(x, y, z).ordinal()]++);
            crumbles += counts[CRUMBLE.ordinal()];
            nets += counts[NET.ordinal()];
            yokes += plan.yokes().size();
        }
        assertThat(crumbles).as("crumbling rock").isGreaterThan(10);
        assertThat(nets).as("nets").isGreaterThan(3);
        assertThat(yokes).as("yokes").isGreaterThan(4);
    }

    @Test
    void otherThemes_haveNone()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.MONASTERY || !theme.comesIn(DungeonSize.MEDIUM))
                continue;
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, theme, 3, DungeonLayout.FLOATING, 4243L));
            assertThat(plan.yokes()).as("yokes of %s", theme).isEmpty();
            forEach(plan.grid(), (x, y, z) ->
            {
                var material = plan.grid().material(x, y, z);
                assertThat(material == CRUMBLE || material == NET || material == GUST).as("%s at %d %d %d of %s", material, x, y, z, theme).isFalse();
            });
        }
    }

    @Test
    void sameSeed_sameHazards()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MONASTERY, 4, DungeonLayout.FLOATING, 1337L);
        var first = DungeonPlan.generate(blueprint);
        var second = DungeonPlan.generate(blueprint);
        assertThat(second.yokes()).isEqualTo(first.yokes());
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
