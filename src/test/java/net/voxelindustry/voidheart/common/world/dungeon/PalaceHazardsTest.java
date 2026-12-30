package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonSize.CELL;
import static org.assertj.core.api.Assertions.assertThat;

class PalaceHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 3;

    static Stream<Arguments> palaces()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.PALACE.comesIn(size))
                continue;
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < SEEDS; seed++)
                {
                    int difficulty = DungeonAddress.MIN_DIFFICULTY + seed * 2;
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.PALACE, difficulty, layout, 7919L * (seed + 1) + size.ordinal() * 31L + layout.ordinal())));
                }
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void housings_hangOverOpenDoorwaysDownToTheFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var trap : plan.traps())
        {
            for (var housing : trap.housings())
            {
                assertThat(grid.material(housing[0], housing[1], housing[2])).as("housing at %d %d %d of %s", housing[0], housing[1], housing[2], blueprint)
                        .isEqualTo(PORTCULLIS_HOUSING);
                for (int down = 1; down < CELL; down++)
                {
                    var material = grid.material(housing[0], housing[1] - down, housing[2]);
                    assertThat(material.isOpen() || down == CELL - 1 && material == RUNNER)
                            .as("%s %d under housing at %d %d %d of %s", material, down, housing[0], housing[1], housing[2], blueprint).isTrue();
                }
                var floor = grid.material(housing[0], housing[1] - CELL, housing[2]);
                assertThat(floor.isCube() && !floor.isOpen()).as("floor %s under gate at %d %d %d", floor, housing[0], housing[1], housing[2]).isTrue();
            }
        }
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void trappedRooms_closeEveryDoorway(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        for (var trap : plan.traps())
        {
            var covered = new HashSet<Long>();
            for (var housing : trap.housings())
                covered.add(key(housing[0], housing[1], housing[2]));
            // Each doorway is three housings wide, and the housings of a room come doorway by doorway
            assertThat(trap.housings().size() % 3).as("housings of a trap in %s", blueprint).isZero();
            assertThat(covered).hasSize(trap.housings().size());
            for (int i = 0; i < trap.housings().size(); i += 3)
            {
                var middle = trap.housings().get(i + 1);
                var facing = Direction.values()[middle[3]];
                assertThat(facing.getAxis().isHorizontal()).isTrue();
                var across = facing.getClockWise();
                for (int lateral = -1; lateral <= 1; lateral += 2)
                    assertThat(covered).contains(key(middle[0] + across.getStepX() * lateral, middle[1], middle[2] + across.getStepZ() * lateral));
            }
        }
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void trapTiles_lieFlushInFloorsWellInsideTheirRoom(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var trap : plan.traps())
        {
            assertThat(grid.material(trap.x(), trap.y(), trap.z())).as("tile at %d %d %d of %s", trap.x(), trap.y(), trap.z(), blueprint).isEqualTo(TRAP_TILE);
            var above = grid.material(trap.x(), trap.y() + 1, trap.z());
            if (above == TRAPPED_CHEST)
                continue;
            assertThat(above).as("over tile at %d %d %d of %s", trap.x(), trap.y(), trap.z(), blueprint).isEqualTo(AIR);
            assertThat(grid.material(trap.x(), trap.y() + 2, trap.z()).isOpen()).isTrue();
            for (var housing : trap.housings())
                assertThat(Math.max(Math.abs(housing[0] - trap.x()), Math.abs(housing[2] - trap.z()))).isGreaterThanOrEqualTo(PalaceHazards.TILE_DOOR_CLEARANCE);
            double dx = trap.x() - entry[0];
            double dy = trap.y() - entry[1];
            double dz = trap.z() - entry[2];
            assertThat(dx * dx + dy * dy + dz * dz).isGreaterThan(PalaceHazards.ENTRY_CLEARANCE * PalaceHazards.ENTRY_CLEARANCE);
        }
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void trappedCoffers_standOnATileAndStayChests(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var chest : plan.chests())
        {
            if (grid.material(chest[0], chest[1], chest[2]) != TRAPPED_CHEST)
                continue;
            assertThat(grid.material(chest[0], chest[1] - 1, chest[2])).isEqualTo(TRAP_TILE);
            assertThat(plan.trapAt(chest[0], chest[1] - 1, chest[2])).as("links of the tile under a coffer of %s", blueprint).isNotEmpty();
        }
    }

    @Test
    void palaces_holdTrapsCoffersAndSentinels()
    {
        int traps = 0;
        int coffers = 0;
        int sentinels = 0;
        for (var arguments : palaces().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            traps += plan.traps().size();
            for (var chest : plan.chests())
                coffers += plan.grid().material(chest[0], chest[1], chest[2]) == TRAPPED_CHEST ? 1 : 0;
            sentinels += (int) plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.SENTINEL_STATUE).count();
        }
        assertThat(traps).isPositive();
        assertThat(coffers).isPositive();
        assertThat(sentinels).isPositive();
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void sentinels_standAgainstAWallFacingIntoTheRoom(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.SENTINEL_STATUE)
                continue;
            int x = mob.x();
            int y = mob.y();
            int z = mob.z();
            assertThat(grid.material(x, y, z).isOpen() && grid.material(x, y + 1, z).isOpen()).as("room for sentinel at %d %d %d of %s", x, y, z, blueprint).isTrue();
            var floor = grid.material(x, y - 1, z);
            assertThat(floor.isCube() && !floor.isOpen()).as("floor %s under sentinel at %d %d %d", floor, x, y, z).isTrue();
            var facing = mob.surface();
            assertThat(facing.getAxis().isHorizontal()).isTrue();
            var back = grid.material(x - facing.getStepX(), y, z - facing.getStepZ());
            assertThat(back).as("behind sentinel at %d %d %d of %s", x, y, z, blueprint).isIn(COLUMN, WALL, WALL_TRIM, PANEL);
            assertThat(grid.material(x + facing.getStepX(), y, z + facing.getStepZ()).isOpen()).as("in front of sentinel at %d %d %d", x, y, z).isTrue();
        }
    }

    @ParameterizedTest
    @MethodSource("palaces")
    void seneschals_standInAGatedRoomClearOfItsDoors(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.SENESCHAL)
                continue;
            int x = mob.x();
            int y = mob.y();
            int z = mob.z();
            for (int up = 0; up < 3; up++)
                assertThat(grid.material(x, y + up, z).isOpen()).as("room %d over seneschal at %d %d %d of %s", up, x, y, z, blueprint).isTrue();
            var floor = grid.material(x, y - 1, z);
            assertThat(floor.isCube() && !floor.isOpen()).as("floor %s under seneschal at %d %d %d", floor, x, y, z).isTrue();
            var room = plan.gatedRooms().stream()
                    .filter(gated -> x > gated.minX() && x < gated.maxX() && z > gated.minZ() && z < gated.maxZ() && y >= gated.minY() - 2 && y <= gated.maxY())
                    .findFirst();
            assertThat(room).as("gated room of seneschal at %d %d %d of %s", x, y, z, blueprint).isPresent();
            for (var housing : room.get().housings())
                assertThat(Math.max(Math.abs(housing[0] - x), Math.abs(housing[2] - z))).as("seneschal at %d %d %d from a gate", x, y, z)
                        .isGreaterThanOrEqualTo(PalaceHazards.SENESCHAL_DOOR_CLEARANCE);
            assertThat(Math.abs(x - entry[0]) + Math.abs(z - entry[2])).as("seneschal from the entry of %s", blueprint).isGreaterThan(CELL);
        }
    }

    @Test
    void mostGatedPalaces_haveASeneschal()
    {
        int gated = 0;
        int kept = 0;
        for (var arguments : palaces().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            boolean seneschal = plan.mobs().stream().anyMatch(mob -> mob.mob() == DungeonMob.SENESCHAL);
            // It only keeps trapped rooms, so a palace without one has no seneschal
            if (plan.gatedRooms().isEmpty())
                assertThat(seneschal).as("seneschal without a trapped room in %s", arguments.get()[0]).isFalse();
            else
                gated++;
            if (seneschal)
                kept++;
            assertThat(plan.gatedRooms()).hasSize(plan.traps().stream().map(trap -> trap.housings()).distinct().toList().size());
        }
        assertThat(kept).as("palaces with a seneschal").isGreaterThanOrEqualTo(gated * 3 / 4);
    }

    @Test
    void otherThemes_haveNoneOfThem()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.PALACE)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).findFirst().orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.traps()).as("traps of %s", theme).isEmpty();
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.SENTINEL_STATUE || mob.mob() == DungeonMob.SENESCHAL);
            assertThat(plan.gatedRooms()).as("gated rooms of %s", theme).isEmpty();
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.SENTINEL_STATUE);
        }
    }

    @Test
    void sentinels_areNeverDrawnWithTheRest()
    {
        var roster = DungeonMobTable.roster(DungeonTheme.PALACE, DungeonAddress.MAX_DIFFICULTY);
        assertThat(roster).contains(DungeonMob.SENTINEL_STATUE);
        var random = net.minecraft.util.RandomSource.create(5);
        for (int i = 0; i < 2000; i++)
            assertThat(DungeonMobTable.pick(roster, random)).isNotEqualTo(DungeonMob.SENTINEL_STATUE);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) ^ ((long) y << 20) ^ z;
    }
}
