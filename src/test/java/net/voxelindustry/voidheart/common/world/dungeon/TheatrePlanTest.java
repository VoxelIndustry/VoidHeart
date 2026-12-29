package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.theatre.StageLift;
import net.voxelindustry.voidheart.common.content.theatre.StageTraps;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * In whole Grand Theatres: every stage lift has its winch within reach and rises flush with a deck, every winch finds a lift, and every chandelier
 * hangs over open air onto a floor.
 */
class TheatrePlanTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int DECK = 6;
    private static final int MIN_CHANDELIER_DROP = 4;

    static Stream<Arguments> theatres()
    {
        var all = new ArrayList<Arguments>();
        for (var size : new DungeonSize[] { DungeonSize.MEDIUM, DungeonSize.LARGE })
        {
            for (var layout : DungeonLayout.values())
            {
                for (int seed = 0; seed < 4; seed++)
                    all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.THEATRE, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 6007L * seed + 11)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("theatres")
    void everyLift_hasAWinchAndRisesFlushWithTheDeck(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        int edge = blueprint.size().edge();
        Set<BlockPos> lifts = new HashSet<>();
        List<BlockPos> winches = new ArrayList<>();
        for (int y = 0; y < edge; y++)
        {
            for (int z = 0; z < edge; z++)
            {
                for (int x = 0; x < edge; x++)
                {
                    var material = grid.material(x, y, z);
                    if (material == STAGE_LIFT)
                        lifts.add(new BlockPos(x, y, z));
                    else if (material == LIFT_WINCH)
                        winches.add(new BlockPos(x, y, z));
                }
            }
        }
        assertThat(lifts).as("lifts in %s", blueprint).isNotEmpty();

        var platforms = new ArrayList<List<BlockPos>>();
        var left = new HashSet<>(lifts);
        while (!left.isEmpty())
        {
            var platform = StageTraps.joined(left.iterator().next(), left::contains, StageLift.MOST_PLATFORM);
            platform.forEach(left::remove);
            platforms.add(platform);
        }
        assertThat(winches).as("winches for %d lifts in %s", platforms.size(), blueprint).hasSize(platforms.size());
        for (var platform : platforms)
        {
            assertThat(platform).as("lift at %s in %s", platform.getFirst(), blueprint).hasSize(4);
            assertThat(winches).as("winch for the lift at %s in %s", platform.getFirst(), blueprint)
                    .anyMatch(winch -> platform.stream().allMatch(lift -> chebyshev(lift, winch) <= StageLift.WINCH_REACH));
            int rise = StageLift.travel(platform, pos -> solid(grid, edge, pos));
            assertThat(rise).as("rise of the lift at %s in %s", platform.getFirst(), blueprint).isEqualTo(DECK);
        }
    }

    @ParameterizedTest
    @MethodSource("theatres")
    void everyChandelier_hangsOverOpenAirOntoAFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        assertThat(plan.chandeliers()).as("chandeliers in %s", blueprint).isNotEmpty();
        for (var hub : plan.chandeliers())
        {
            assertThat(grid.material(hub[0], hub[1], hub[2])).isEqualTo(CHANDELIER);
            int drop = 0;
            while (hub[1] - drop - 1 > 0 && grid.material(hub[0], hub[1] - drop - 1, hub[2]).isPassable())
                drop++;
            assertThat(drop).as("open air under the chandelier at %d %d %d in %s", hub[0], hub[1], hub[2], blueprint).isGreaterThanOrEqualTo(MIN_CHANDELIER_DROP);
        }
    }

    private static int chebyshev(BlockPos a, BlockPos b)
    {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.max(Math.abs(a.getY() - b.getY()), Math.abs(a.getZ() - b.getZ())));
    }

    private static boolean solid(DungeonGrid grid, int edge, BlockPos pos)
    {
        if (pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0 || pos.getX() >= edge || pos.getY() >= edge || pos.getZ() >= edge)
            return false;
        var material = grid.material(pos.getX(), pos.getY(), pos.getZ());
        return material.isCube() && !material.isPassable() || material == STAGE_LIFT;
    }
}
