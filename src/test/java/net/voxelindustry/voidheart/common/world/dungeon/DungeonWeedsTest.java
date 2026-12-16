package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each theme with no flora of its own grows a few clumps of its wild growth, every patch on stone, out of doorways and treads' headroom and away from
 * the entry; the themes with flora grow none.
 */
class DungeonWeedsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @Test
    void eachFlorelessThemeGrowsItsPatchesOnStoneOutOfTheWay()
    {
        for (var theme : DungeonTheme.values())
        {
            int grown = 0;
            for (int run = 0; run < 6; run++)
            {
                int difficulty = 1 + run % 5;
                var size = run % 2 == 0 && theme.comesIn(DungeonSize.SMALL) ? DungeonSize.SMALL : theme.comesIn(DungeonSize.MEDIUM) ? DungeonSize.MEDIUM : DungeonSize.SMALL;
                var plan = PLANS.of(DungeonBlueprint.of(4242L + run * 7919L, new DungeonAddress(size, theme, difficulty, run)));
                int before = grown;
                var grid = plan.grid();
                var entry = plan.entry();
                for (int x = 0; x < grid.width; x++)
                {
                    for (int y = 0; y < grid.height; y++)
                    {
                        for (int z = 0; z < grid.depth; z++)
                        {
                            if (grid.material(x, y, z) != DungeonMaterial.WILD_GROWTH)
                                continue;
                            grown++;
                            var at = theme + " " + difficulty + " at " + x + " " + y + " " + z;
                            var facing = DungeonCell.facing(grid.cell(x, y, z));
                            assertThat(grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ()).isAnchor()).as("%s on stone", at).isTrue();
                            assertThat(Math.abs(x - entry[0]) + Math.abs(y - entry[1]) + Math.abs(z - entry[2])).as("%s from the entry", at)
                                    .isGreaterThanOrEqualTo(DungeonWeeds.ENTRY_CLEARANCE);
                            for (int below = 1; below <= 3; below++)
                                assertThat(grid.material(x, y - below, z)).as("%s over a tread", at).isNotIn(DungeonMaterial.STAIRS, DungeonMaterial.SLAB);
                        }
                    }
                }
                if (DungeonWeeds.growthOf(theme) != null)
                    assertThat(grown).as("%s %s bubble %d grows no wild growth", theme, size, run).isGreaterThan(before);
            }
            if (DungeonWeeds.growthOf(theme) == null)
                assertThat(grown).as("%s grows wild growth of no theme", theme).isZero();
            else
                assertThat(grown).as("%s grows its wild growth", theme).isGreaterThan(6);
        }
    }
}
