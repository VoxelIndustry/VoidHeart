package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class GeodeGrowthTest
{
    private static final int ENTRY_REACH = 5;

    @Test
    void mediumReliquaries_haveEveryCrystal()
    {
        var counts = new int[DungeonMaterial.values().length];
        for (int seed = 0; seed < 6; seed++)
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 3, DungeonLayout.BURIED, 7919L * (seed + 1)));
            forEach(plan.grid(), (x, y, z) -> counts[plan.grid().material(x, y, z).ordinal()]++);
        }
        assertThat(counts[GEODE_RIND.ordinal()]).as("rind").isGreaterThan(200);
        assertThat(counts[CLUSTER_AZURIUM.ordinal()] + counts[CLUSTER_RUBRUM.ordinal()]).as("clusters").isGreaterThan(40);
        assertThat(counts[RESONANT_AZURIUM.ordinal()] + counts[RESONANT_RUBRUM.ordinal()]).as("resonant points").isGreaterThan(5);
        assertThat(counts[SPIKES_AZURIUM.ordinal()] + counts[SPIKES_RUBRUM.ordinal()]).as("spikes").isGreaterThan(5);
        assertThat(counts[SINGING_AZURIUM.ordinal()] + counts[SINGING_RUBRUM.ordinal()]).as("singing crystals").isGreaterThan(1);
    }

    @Test
    void mediumReliquaries_almostAlwaysSing()
    {
        int silent = 0;
        int tries = 24;
        for (int seed = 0; seed < tries; seed++)
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 1 + seed % 5, DungeonLayout.BURIED, 15485863L * (seed + 1)));
            var counts = new int[DungeonMaterial.values().length];
            forEach(plan.grid(), (x, y, z) -> counts[plan.grid().material(x, y, z).ordinal()]++);
            if (counts[SINGING_AZURIUM.ordinal()] + counts[SINGING_RUBRUM.ordinal()] == 0)
                silent++;
        }
        assertThat(silent).as("medium reliquaries without a singing crystal, of %d", tries).isLessThanOrEqualTo(tries / 8);
    }

    @Test
    void reliquaries_areAlwaysBuried()
    {
        for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty < DungeonAddress.MIN_DIFFICULTY + 5; difficulty++)
        {
            for (int index = 0; index < 16; index++)
            {
                var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.GEODE, difficulty, index);
                assertThat(DungeonBlueprint.of(97L, address).layout()).as("%s", address).isEqualTo(DungeonLayout.BURIED);
            }
        }
    }

    /**
     * Much less of a reliquary is open outside its rooms than of another buried dungeon of its size, and it holds more rooms: its space is
     * enclosed, not left to caverns.
     */
    @Test
    void reliquaries_leaveLessOpen_thanOtherBuriedDungeons()
    {
        double geode = 0;
        double rime = 0;
        int geodeRooms = 0;
        int rimeRooms = 0;
        for (int seed = 0; seed < 4; seed++)
        {
            var reliquary = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 3, DungeonLayout.BURIED, 6151L * (seed + 1)));
            var bastion = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.RIME, 3, DungeonLayout.BURIED, 6151L * (seed + 1)));
            geode += strayOpenShare(reliquary, DungeonSize.MEDIUM.edge());
            rime += strayOpenShare(bastion, DungeonSize.MEDIUM.edge());
            geodeRooms += reliquary.rooms().size();
            rimeRooms += bastion.rooms().size();
        }
        System.out.printf("open outside rooms: reliquary %.3f, bastion %.3f; rooms %d against %d%n", geode / 4, rime / 4, geodeRooms, rimeRooms);
        assertThat(geode).as("open share outside rooms, reliquaries against bastions").isLessThan(rime * 0.85);
        assertThat(geodeRooms).as("rooms in reliquaries against bastions").isGreaterThan(rimeRooms);
    }

    @Test
    void someTunnels_runThroughGeodeRind()
    {
        var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 4, DungeonLayout.BURIED, 2971L));
        var grid = plan.grid();
        int[] walled = new int[1];
        forEach(grid, (x, y, z) ->
        {
            var material = grid.material(x, y, z);
            if ((material == RESONANT_AZURIUM || material == RESONANT_RUBRUM) && DungeonCell.facing(grid.cell(x, y, z)).getAxis().isHorizontal())
                walled[0]++;
        });
        assertThat(walled[0]).as("resonant points set into tunnel walls").isPositive();
    }

    // How much of the space inside the shell is open but lies in no room
    private static double strayOpenShare(DungeonPlan plan, int edge)
    {
        var grid = plan.grid();
        int open = 0;
        int inner = 0;
        for (int y = DungeonPlan.SHELL; y < edge - DungeonPlan.SHELL; y++)
        {
            for (int z = DungeonPlan.SHELL; z < edge - DungeonPlan.SHELL; z++)
            {
                for (int x = DungeonPlan.SHELL; x < edge - DungeonPlan.SHELL; x++)
                {
                    inner++;
                    int px = x, py = y, pz = z;
                    if (grid.material(x, y, z).isOpen() && plan.rooms().stream().noneMatch(room -> px >= room.minX() && px <= room.maxX()
                            && py >= room.minY() && py <= room.maxY() && pz >= room.minZ() && pz <= room.maxZ()))
                        open++;
                }
            }
        }
        return open / (double) inner;
    }

    @Test
    void largeReliquaries_holdHabitedClusters_inAboutOneInSix()
    {
        var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.LARGE, DungeonTheme.GEODE, 4, DungeonLayout.BURIED, 31337L));
        var counts = new int[DungeonMaterial.values().length];
        forEach(plan.grid(), (x, y, z) -> counts[plan.grid().material(x, y, z).ordinal()]++);
        int habited = counts[CLUSTER_AZURIUM_HABITED.ordinal()] + counts[CLUSTER_RUBRUM_HABITED.ordinal()];
        int plain = counts[CLUSTER_AZURIUM.ordinal()] + counts[CLUSTER_RUBRUM.ordinal()];
        assertThat(habited).as("habited clusters").isPositive();
        assertThat(habited).as("habited against %d plain", plain).isLessThan(plain / 3);
    }

    @Test
    void crystals_growOnSomething_andLeaveTheWayInClear()
    {
        for (long seed : new long[] { 104729L, 130363L })
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 5, DungeonLayout.BURIED, seed));
            var grid = plan.grid();
            var entry = plan.entry();
            forEach(grid, (x, y, z) ->
            {
                var material = grid.material(x, y, z);
                boolean cluster = material == CLUSTER_AZURIUM || material == CLUSTER_RUBRUM || material == CLUSTER_AZURIUM_HABITED
                                  || material == CLUSTER_RUBRUM_HABITED || material == RESONANT_AZURIUM || material == RESONANT_RUBRUM;
                if (cluster)
                {
                    var facing = DungeonCell.facing(grid.cell(x, y, z));
                    var behind = grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ());
                    assertThat(behind.isOpen()).as("%s at %d %d %d facing %s hangs on %s", material, x, y, z, facing, behind).isFalse();
                }
                if (material == SPIKES_AZURIUM || material == SPIKES_RUBRUM)
                    assertThat(grid.material(x, y - 1, z).isCube()).as("spikes at %d %d %d stand on %s", x, y, z, grid.material(x, y - 1, z)).isTrue();
                if (material == SINGING_AZURIUM || material == SINGING_RUBRUM)
                {
                    boolean top = DungeonCell.flipped(grid.cell(x, y, z));
                    assertThat(grid.material(x, top ? y - 1 : y + 1, z)).as("other half of the singing crystal at %d %d %d", x, y, z).isEqualTo(material);
                }
                if (isGeodeCrystal(material) && Math.abs(x - entry[0]) <= ENTRY_REACH && Math.abs(z - entry[2]) <= ENTRY_REACH && Math.abs(y - entry[1]) <= 2)
                    throw new AssertionError(material + " at " + x + " " + y + " " + z + " beside the way in at " + entry[0] + " " + entry[1] + " " + entry[2]);
            });
        }
    }

    @Test
    void otherThemes_growNoGeodes()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.GEODE || !theme.comesIn(DungeonSize.MEDIUM))
                continue;
            var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.MEDIUM, theme, 3, DungeonLayout.FLOATING, 4243L));
            forEach(plan.grid(), (x, y, z) ->
            {
                var material = plan.grid().material(x, y, z);
                assertThat(material == GEODE_RIND || isGeodeCrystal(material)).as("%s at %d %d %d of %s", material, x, y, z, theme).isFalse();
            });
        }
    }

    @Test
    void sameSeed_sameGeodes()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.GEODE, 4, DungeonLayout.BURIED, 1337L);
        var first = DungeonPlan.generate(blueprint);
        var second = DungeonPlan.generate(blueprint);
        forEach(first.grid(), (x, y, z) -> assertThat(second.grid().cell(x, y, z)).isEqualTo(first.grid().cell(x, y, z)));
    }

    private static boolean isGeodeCrystal(DungeonMaterial material)
    {
        return switch (material)
        {
            case CLUSTER_AZURIUM, CLUSTER_RUBRUM, CLUSTER_AZURIUM_HABITED, CLUSTER_RUBRUM_HABITED, RESONANT_AZURIUM, RESONANT_RUBRUM, SINGING_AZURIUM,
                 SINGING_RUBRUM, SPIKES_AZURIUM, SPIKES_RUBRUM -> true;
            default -> false;
        };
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
