package net.voxelindustry.voidheart.common.world.dungeon;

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
 * In whole Mycosis Hells: every spore puffball stands on floor of a village, hut or farm, out of the walkways and beyond the reach of its first cloud from any flame; every cell of
 * ember mycelium is floor open to the air, in patches large enough to creep through; and none of them lies by a stair, near the arrival or under a mob.
 */
class MycosisHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    static Stream<Arguments> hells()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.MYCOSIS, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7013L * seed + 29)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("hells")
    void everyPuffball_standsOnFloor_outOfTheWay_offFlame(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var puffball : plan.mycosisHazards().puffballs())
        {
            int x = puffball[0], y = puffball[1], z = puffball[2];
            assertThat(grid.material(x, y, z)).isEqualTo(SPORE_PUFFBALL);
            assertThat(grid.material(x, y - 1, z)).as("what the puffball at %d %d %d in %s stands on", x, y, z, blueprint)
                    .isIn(FLOOR, FLOOR_TRIM, SOIL, PLANKS, EMBER_CARPET);
            assertThat(grid.material(x, y + 1, z).isOpen()).as("room over the puffball at %d %d %d", x, y, z).isTrue();
            assertThat(inHazardRoom(plan, x, y, z)).as("the room of the puffball at %d %d %d in %s", x, y, z, blueprint).isTrue();
            assertThat(farFrom(plan.entry(), puffball, MycosisHazards.ENTRY_CLEARANCE)).isTrue();
            int reach = MycosisHazards.FLAME_CLEARANCE;
            for (int dy = -reach; dy <= reach; dy++)
                for (int dz = -reach; dz <= reach; dz++)
                    for (int dx = -reach; dx <= reach; dx++)
                        if (grid.isInside(x + dx, y + dy, z + dz) && MycosisHazards.touchesAtBurst(dx, dy, dz))
                            assertThat(MycosisHazards.isFlame(grid.material(x + dx, y + dy, z + dz)))
                                    .as("a flame the cloud of the puffball at %d %d %d in %s touches as it bursts", x, y, z, blueprint).isFalse();
            assertNoStairsBeside(grid, x, y - 1, z, blueprint);
        }
    }

    @ParameterizedTest
    @MethodSource("hells")
    void everyEmberCell_isFloorOpenToTheAir_inPatchesLargeEnoughToCreep(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var laid = plan.mycosisHazards();
        for (var ember : laid.embers())
        {
            int x = ember[0], y = ember[1], z = ember[2];
            assertThat(grid.material(x, y, z)).isEqualTo(EMBER_CARPET);
            // A puffball may stand on it, nothing solid
            var over = grid.material(x, y + 1, z);
            assertThat(over.isOpen() || over == SPORE_PUFFBALL).as("over the ember cell at %d %d %d in %s, found %s", x, y, z, blueprint, over).isTrue();
            assertThat(inHazardRoom(plan, x, y + 1, z)).as("the room of the ember cell at %d %d %d in %s", x, y, z, blueprint).isTrue();
            assertThat(farFrom(plan.entry(), ember, MycosisHazards.ENTRY_CLEARANCE)).isTrue();
            assertNoStairsBeside(grid, x, y, z, blueprint);
        }
        assertThat(laid.embers().size()).isGreaterThanOrEqualTo(laid.patches() * MycosisHazards.LEAST_PATCH);
        assertThat(laid.embers().size()).isLessThanOrEqualTo(laid.patches() * MycosisHazards.MOST_PATCH);
    }

    @ParameterizedTest
    @MethodSource("hells")
    void noHazard_liesUnderAMob(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var cells = new HashSet<Long>();
        for (var puffball : plan.mycosisHazards().puffballs())
            cells.add(key(puffball[0], puffball[1], puffball[2]));
        var embers = new HashSet<Long>();
        for (var ember : plan.mycosisHazards().embers())
            embers.add(key(ember[0], ember[1], ember[2]));
        for (var mob : plan.mobs())
        {
            for (int dz = -mob.mob().halfWidth; dz <= mob.mob().halfWidth; dz++)
            {
                for (int dx = -mob.mob().halfWidth; dx <= mob.mob().halfWidth; dx++)
                {
                    for (int dy = 0; dy < mob.mob().height; dy++)
                        assertThat(cells.contains(key(mob.x() + dx, mob.y() + dy, mob.z() + dz))).as("%s in a puffball in %s", mob, blueprint).isFalse();
                    assertThat(embers.contains(key(mob.x() + dx, mob.y() - 1, mob.z() + dz))).as("%s standing on ember mycelium in %s", mob, blueprint).isFalse();
                }
            }
        }
    }

    @Test
    void aFlameTwoCellsOff_isLeftForTheSpreadingCloud()
    {
        // Beside the puffball the first breath of spores already touches it
        assertThat(MycosisHazards.touchesAtBurst(1, 0, 0)).isTrue();
        assertThat(MycosisHazards.touchesAtBurst(1, 1, 1)).isTrue();
        // Two cells off it is only reached as the cloud spreads, so a puffball may stand there and flash late
        assertThat(MycosisHazards.touchesAtBurst(2, 0, 0)).isFalse();
        assertThat(net.voxelindustry.voidheart.common.content.mycosis.PuffballCycle.inCloud(1.5, 0, 0,
                net.voxelindustry.voidheart.common.content.mycosis.PuffballCycle.CLOUD_MOST_RADIUS)).isTrue();
    }

    @Test
    void harderHells_holdMoreHazards()
    {
        int easy = 0, hard = 0;
        for (int seed = 0; seed < 6; seed++)
        {
            easy += count(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, 1, DungeonLayout.BURIED, 101L * seed + 5));
            hard += count(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.BURIED, 101L * seed + 5));
        }
        assertThat(hard).isGreaterThan(easy);
    }

    @Test
    void mediumHells_holdEachHazard()
    {
        int puffballs = 0, carpets = 0, totalPuffballs = 0, totalPatches = 0;
        for (int seed = 0; seed < 6; seed++)
        {
            for (var layout : DungeonLayout.values())
            {
                var laid = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, 3, layout, 313L * seed + 7)).mycosisHazards();
                puffballs += laid.puffballs().isEmpty() ? 0 : 1;
                carpets += laid.patches() == 0 ? 0 : 1;
                totalPuffballs += laid.puffballs().size();
                totalPatches += laid.patches();
            }
        }
        int plans = 6 * DungeonLayout.values().length;
        System.out.printf("Of %d medium hells: %d with puffballs (%d in all), %d with ember mycelium (%d patches in all)%n", plans, puffballs, totalPuffballs,
                carpets, totalPatches);
        assertThat(puffballs).isGreaterThan(plans / 2);
        assertThat(carpets).isGreaterThan(plans / 2);
    }

    private static void assertNoStairsBeside(DungeonGrid grid, int x, int y, int z, DungeonBlueprint blueprint)
    {
        for (int dy = -1; dy <= 2; dy++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++)
                    if (grid.isInside(x + dx, y + dy, z + dz))
                        assertThat(grid.material(x + dx, y + dy, z + dz)).as("beside the hazard at %d %d %d in %s", x, y, z, blueprint)
                                .isNotIn(STAIRS, SLAB, METAL_STAIRS, METAL_SLAB, ROOF_STAIRS, ROOF_SLAB);
    }

    private static boolean inHazardRoom(DungeonPlan plan, int x, int y, int z)
    {
        for (var room : plan.layout().rooms)
        {
            if (MycosisHazards.ROOMS.contains(room.kind.name()) && x > room.minX() && x < room.maxX() && z > room.minZ() && z < room.maxZ()
                && y >= room.minY() - 2 && y <= room.maxY() + 1)
                return true;
        }
        return false;
    }

    private static int count(DungeonBlueprint blueprint)
    {
        var laid = DungeonPlan.generate(blueprint).mycosisHazards();
        return laid.puffballs().size() + laid.embers().size();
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
