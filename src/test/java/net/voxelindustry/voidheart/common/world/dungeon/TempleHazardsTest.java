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
import static org.assertj.core.api.Assertions.assertThat;

/**
 * In whole Void Temples: every eye opens on a monolith column facing open floor, every breathing vein lies in the floor under open air with its patch in
 * one cell of the lattice, and every phasing tile lies over a one-block pit onto solid floor, away from stairs, the arrival and every mob.
 */
class TempleHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    static Stream<Arguments> temples()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.TEMPLE, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 6007L * seed + 11)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("temples")
    void everyEye_opensOnAColumn_facingOpenFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var eye : plan.templeHazards().monoliths())
        {
            int x = eye[0], y = eye[1], z = eye[2];
            var facing = Direction.values()[eye[3]];
            assertThat(grid.material(x, y, z)).isEqualTo(WATCHING_MONOLITH);
            assertThat(DungeonCell.facing(grid.cell(x, y, z))).isEqualTo(facing);
            assertThat(grid.material(x, y - 1, z)).as("the column under the eye at %d %d %d in %s", x, y, z, blueprint).isEqualTo(MONOLITH);
            for (int out = 1; out <= TempleHazards.LEAST_VIEW; out++)
                assertThat(grid.material(x + facing.getStepX() * out, y, z + facing.getStepZ() * out).isOpen())
                        .as("floor before the eye at %d %d %d in %s", x, y, z, blueprint).isTrue();
            assertThat(farFrom(plan.entry(), eye, TempleHazards.ENTRY_CLEARANCE)).isTrue();
        }
    }

    @ParameterizedTest
    @MethodSource("temples")
    void everyVein_liesInTheFloorUnderOpenAir(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var vein : plan.templeHazards().veins())
        {
            int x = vein[0], y = vein[1], z = vein[2];
            assertThat(grid.material(x, y, z)).isEqualTo(BREATHING_VEIN);
            for (int up = 1; up <= TempleHazards.LEAST_OPEN_OVER_VEIN; up++)
                assertThat(grid.material(x, y + up, z).isOpen()).as("air %d over the vein at %d %d %d in %s", up, x, y, z, blueprint).isTrue();
            assertThat(farFrom(plan.entry(), vein, TempleHazards.ENTRY_CLEARANCE)).isTrue();
        }
    }

    @ParameterizedTest
    @MethodSource("temples")
    void everyPhasingTile_liesOverAShallowPit_awayFromStairsTheArrivalAndMobs(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var tiles = new HashSet<Long>();
        for (var tile : plan.templeHazards().tiles())
        {
            int x = tile[0], y = tile[1], z = tile[2];
            tiles.add(key(x, y, z));
            assertThat(grid.material(x, y, z)).isEqualTo(PHASING_TILE);
            assertThat(grid.material(x, y - 1, z)).as("the pit under %d %d %d in %s", x, y, z, blueprint).isEqualTo(AIR);
            var bed = grid.material(x, y - 2, z);
            assertThat(bed.isCube() && !bed.isOpen()).as("what a fall through %d %d %d lands on in %s, found %s", x, y, z, blueprint, bed).isTrue();
            assertThat(grid.material(x, y + 1, z).isOpen() && grid.material(x, y + 2, z).isOpen()).as("room over %d %d %d", x, y, z).isTrue();
            assertThat(farFrom(plan.entry(), tile, TempleHazards.ENTRY_CLEARANCE)).isTrue();
            for (int dy = -1; dy <= 2; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++)
                        assertThat(grid.material(x + dx, y + dy, z + dz)).as("beside the tile at %d %d %d in %s", x, y, z, blueprint)
                                .isNotIn(STAIRS, SLAB, METAL_STAIRS, METAL_SLAB, ROOF_STAIRS, ROOF_SLAB);
        }
        for (var mob : plan.mobs())
        {
            for (int dz = -mob.mob().halfWidth; dz <= mob.mob().halfWidth; dz++)
                for (int dx = -mob.mob().halfWidth; dx <= mob.mob().halfWidth; dx++)
                    assertThat(tiles.contains(key(mob.x() + dx, mob.y() - 1, mob.z() + dz))).as("%s standing on phasing masonry in %s", mob, blueprint).isFalse();
        }
        for (int wave = 1; wave <= 3; wave++)
        {
            for (var mob : plan.reinforcements(wave))
            {
                var below = grid.material(mob.x(), mob.y() - 1, mob.z());
                assertThat(below).as("what %s of wave %d stands on in %s", mob, wave, blueprint).isNotIn(PHASING_TILE, BREATHING_VEIN);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("temples")
    void veinAndMasonryPatches_eachLieInOneCellOfTheLattice(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        // Patches of one kind in neighbouring cells must not touch, or two clocks would split what looks like one patch
        for (var cells : java.util.List.of(plan.templeHazards().veins(), plan.templeHazards().tiles()))
        {
            var byKey = new HashSet<Long>();
            for (var cell : cells)
                byKey.add(key(cell[0], cell[1], cell[2]));
            for (var cell : cells)
            {
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    int nx = cell[0] + side.getStepX(), nz = cell[2] + side.getStepZ();
                    if (!byKey.contains(key(nx, cell[1], nz)))
                        continue;
                    assertThat(Math.floorDiv(nx, TempleHazards.PATCH_CELL) == Math.floorDiv(cell[0], TempleHazards.PATCH_CELL)
                            && Math.floorDiv(nz, TempleHazards.PATCH_CELL) == Math.floorDiv(cell[2], TempleHazards.PATCH_CELL))
                            .as("patch at %s split across cells in %s", java.util.Arrays.toString(cell), blueprint).isTrue();
                }
            }
        }
    }

    @Test
    void harderTemples_holdMoreHazards()
    {
        int easy = 0, hard = 0;
        for (int seed = 0; seed < 6; seed++)
        {
            easy += count(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, 1, DungeonLayout.BURIED, 101L * seed + 5));
            hard += count(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.BURIED, 101L * seed + 5));
        }
        assertThat(hard).isGreaterThan(easy);
    }

    @Test
    void mediumTemples_holdEachHazard()
    {
        int eyes = 0, veins = 0, tiles = 0;
        for (int seed = 0; seed < 6; seed++)
        {
            for (var layout : DungeonLayout.values())
            {
                var laid = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.TEMPLE, 3, layout, 313L * seed + 7)).templeHazards();
                eyes += laid.monoliths().isEmpty() ? 0 : 1;
                veins += laid.veins().isEmpty() ? 0 : 1;
                tiles += laid.tiles().isEmpty() ? 0 : 1;
            }
        }
        int plans = 6 * DungeonLayout.values().length;
        System.out.printf("Of %d medium temples: %d with eyes, %d with breathing veins, %d with phasing masonry%n", plans, eyes, veins, tiles);
        assertThat(eyes).isGreaterThan(plans / 2);
        assertThat(veins).isGreaterThan(plans / 2);
        assertThat(tiles).isGreaterThan(plans / 2);
    }

    private static int count(DungeonBlueprint blueprint)
    {
        var laid = DungeonPlan.generate(blueprint).templeHazards();
        return laid.monoliths().size() + laid.veins().size() + laid.tiles().size();
    }

    private static boolean farFrom(int[] entry, int[] cell, double clearance)
    {
        double dx = cell[0] - entry[0], dy = cell[1] - entry[1], dz = cell[2] - entry[2];
        return dx * dx + dy * dy + dz * dz > clearance * clearance;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) ^ ((long) y << 20) ^ z;
    }
}
