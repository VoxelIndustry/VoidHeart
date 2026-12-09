package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * In whole Foundries: every drop press hangs from a ceiling over open air onto its die, high enough that a player walks under its resting hammer, and
 * every belt lies in the floor with room to stand on it, away from the arrival and any planned mob, and runs into a die.
 */
class FoundryPlanTest
{
    /** A player is under two blocks tall, so the hammer at rest must leave this much open over the die. */
    private static final int HEADROOM = 2;

    static Stream<Arguments> foundries()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.FOUNDRY, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7919L * seed + 3)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("foundries")
    void everyPress_hangsFromACeilingOverItsDie(DungeonBlueprint blueprint)
    {
        var plan = DungeonPlan.generate(blueprint);
        var grid = plan.grid();
        assertThat(plan.presses()).as("presses in %s", blueprint).isNotEmpty();
        for (var press : plan.presses())
        {
            int x = press[0], housing = press[1], z = press[2];
            assertThat(grid.material(x, housing, z)).isEqualTo(DROP_PRESS);

            int open = 0;
            while (grid.material(x, housing - open - 1, z).isOpen())
                open++;
            assertThat(grid.material(x, housing - open - 1, z)).as("what the press at %d %d %d beats on in %s", x, housing, z, blueprint).isEqualTo(PRESS_DIE);
            // The hammer rests in the cell under the housing: the rest is what a player walks through
            assertThat(open - 1).as("headroom under the resting hammer at %d %d %d in %s", x, housing, z, blueprint).isGreaterThanOrEqualTo(HEADROOM);

            int up = housing + 1;
            while (grid.material(x, up, z) == METAL_CUT)
                up++;
            var ceiling = grid.material(x, up, z);
            assertThat(ceiling.isAnchor() && ceiling.isCube()).as("ceiling over the press at %d %d %d in %s, found %s", x, housing, z, blueprint, ceiling).isTrue();
        }
    }

    @ParameterizedTest
    @MethodSource("foundries")
    void everyBelt_liesInTheFloorAndRunsIntoADie(DungeonBlueprint blueprint)
    {
        var plan = DungeonPlan.generate(blueprint);
        var grid = plan.grid();
        int edge = blueprint.size().edge();
        for (int y = 1; y < edge - 1; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    if (grid.material(x, y, z) != CONVEYOR)
                        continue;
                    assertThat(grid.material(x, y + 1, z).isOpen()).as("room over the belt at %d %d %d in %s", x, y, z, blueprint).isTrue();

                    var runs = DungeonCell.facing(grid.cell(x, y, z));
                    assertThat(runs.getAxis() == Direction.Axis.Y).as("belt standing upright").isFalse();
                    int ahead = 1;
                    while (grid.material(x + runs.getStepX() * ahead, y, z + runs.getStepZ() * ahead) == CONVEYOR)
                        ahead++;
                    assertThat(grid.material(x + runs.getStepX() * ahead, y, z + runs.getStepZ() * ahead))
                            .as("where the belt at %d %d %d runs in %s", x, y, z, blueprint).isEqualTo(PRESS_DIE);
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("foundries")
    void noBelt_runsNearTheArrivalOrUnderAMob(DungeonBlueprint blueprint)
    {
        var plan = DungeonPlan.generate(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        int edge = blueprint.size().edge();
        for (int y = 1; y < edge - 1; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    if (grid.material(x, y, z) != CONVEYOR)
                        continue;
                    double dx = x - entry[0], dy = y + 1 - entry[1], dz = z - entry[2];
                    assertThat(dx * dx + dy * dy + dz * dz).as("the belt at %d %d %d in %s from the arrival", x, y, z, blueprint)
                            .isGreaterThan(FoundryHazards.ENTRY_CLEARANCE * FoundryHazards.ENTRY_CLEARANCE);
                    for (var mob : plan.mobs())
                    {
                        int reach = mob.mob().halfWidth;
                        boolean over = Math.abs(mob.x() - x) <= reach && Math.abs(mob.z() - z) <= reach && mob.y() <= y + 1 && mob.y() + mob.mob().height >= y + 1;
                        assertThat(over).as("%s on the belt at %d %d %d in %s", mob, x, y, z, blueprint).isFalse();
                    }
                }
            }
        }
    }
}
