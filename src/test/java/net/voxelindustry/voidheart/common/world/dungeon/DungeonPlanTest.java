package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DungeonPlanTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int MAX_STEP_UP = 1;
    private static final int MAX_DROP = 4;

    static Stream<Arguments> dungeons()
    {
        var all = Stream.<Arguments>builder();
        for (var size : DungeonSize.values())
        {
            int seeds = size == DungeonSize.LARGE ? 2 : size == DungeonSize.MEDIUM ? 4 : 8;
            for (var theme : DungeonTheme.values())
            {
                if (!theme.comesIn(size))
                    continue;

                for (var layout : DungeonLayout.values())
                {
                    for (int seed = 0; seed < seeds; seed++)
                        all.add(Arguments.of(new DungeonBlueprint(size, theme, 1 + seed % DungeonAddress.MAX_DIFFICULTY, layout, 7919L * seed + theme.ordinal())));
                }
            }
        }
        return all.build();
    }

    @Test
    void harderDungeons_tendToBeBuried()
    {
        double[][] expected = { { 0, 0.15 }, { 0.1, 0.4 }, { 0.35, 0.65 }, { 0.6, 0.9 }, { 0.85, 1 } };
        int samples = 1000;
        for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty <= DungeonAddress.MAX_DIFFICULTY; difficulty++)
        {
            int buried = 0;
            for (int index = 0; index < samples; index++)
            {
                var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.PALACE, difficulty, index);
                if (DungeonBlueprint.of(12345L, address).isBuried())
                    buried++;
            }
            assertThat(buried / (double) samples).as("buried share at difficulty %s", difficulty)
                    .isBetween(expected[difficulty - 1][0], expected[difficulty - 1][1]);
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void chests_holdTheDungeonsFixedShareOfCarvingFragments(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        assertThat(plan.chests()).as("chests").isNotEmpty();
        int dealt = 0;
        for (var chest : plan.chests())
        {
            assertThat(plan.grid().material(chest[0], chest[1], chest[2])).isIn(CHEST, TRAPPED_CHEST);
            dealt += plan.fragmentsAt(chest[0], chest[1], chest[2]);
        }
        assertThat(dealt).isEqualTo(DungeonBalance.carvingFragments(blueprint.size(), blueprint.difficulty()));
        assertThat(plan.fragmentsAt(-1, -1, -1)).isZero();
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void everyFixture_isHeld(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    var material = grid.material(x, y, z);
                    if (FixtureSupport.isFixture(material))
                        assertThat(FixtureSupport.isHeld(grid, x, y, z)).as("%s at %s %s %s held", material, x, y, z).isTrue();
                }
            }
        }
    }

    @Test
    void settle_turnsHangsOrTakesDownLooseLamps()
    {
        var grid = new DungeonGrid(3, 8, 3);
        grid.set(1, 0, 1, FLOOR);
        grid.set(1, 7, 1, CEILING);
        grid.fill(0, 1, 0, 2, 6, 2, AIR);
        // Standing in the air under a ceiling it can reach: hung on a chain
        grid.set(1, 3, 1, LANTERN);
        FixtureSupport.settle(grid, FixtureSupport.CHAIN_REACH);
        assertThat(DungeonCell.flipped(grid.cell(1, 3, 1))).isTrue();
        for (int y = 4; y < 7; y++)
            assertThat(grid.material(1, y, 1)).isEqualTo(CHAIN);

        // Hanging with nothing over it but standing on the floor: turned to stand
        var floor = new DungeonGrid(3, 30, 3);
        floor.set(1, 0, 1, FLOOR);
        floor.set(1, 1, 1, LANTERN, Direction.DOWN, true);
        FixtureSupport.settle(floor, FixtureSupport.CHAIN_REACH);
        assertThat(floor.material(1, 1, 1)).isEqualTo(LANTERN);
        assertThat(DungeonCell.flipped(floor.cell(1, 1, 1))).isFalse();

        // Out of reach of anything: taken down
        floor.set(1, 5, 1, LANTERN);
        FixtureSupport.settle(floor, FixtureSupport.CHAIN_REACH);
        assertThat(floor.material(1, 5, 1)).isEqualTo(AIR);
    }

    @Test
    void settle_takesDownWhateverLostWhatHeldIt()
    {
        var grid = new DungeonGrid(6, 6, 3);
        grid.fill(0, 0, 0, 5, 0, 2, FLOOR);
        grid.fill(0, 1, 0, 5, 4, 2, AIR);
        grid.fill(0, 5, 0, 5, 5, 2, CEILING);
        grid.set(0, 1, 0, CANDLE);
        grid.set(1, 2, 0, CANDLE);
        // Upside down under a ceiling, as in a torn fragment
        grid.set(2, 4, 0, CANDLE, Direction.DOWN, true);
        // On a bottom slab, half a block too low
        grid.set(3, 1, 0, SLAB);
        grid.set(3, 2, 0, CANDLE);
        grid.set(4, 2, 0, TALL_PLANT);
        grid.set(4, 3, 0, TALL_PLANT, Direction.DOWN, true);
        grid.set(5, 1, 0, TALL_PLANT);
        grid.set(5, 2, 0, TALL_PLANT, Direction.DOWN, true);
        grid.set(0, 4, 2, ROPES);
        grid.set(0, 3, 2, SANDBAG);
        grid.set(1, 3, 2, SANDBAG);
        grid.set(3, 2, 1, WALL);
        grid.set(3, 2, 2, SCONCE, Direction.SOUTH);
        grid.set(5, 2, 2, SCONCE, Direction.SOUTH);

        FixtureSupport.settle(grid, FixtureSupport.CHAIN_REACH);

        assertThat(grid.material(0, 1, 0)).isEqualTo(CANDLE);
        assertThat(grid.material(1, 2, 0)).isEqualTo(AIR);
        assertThat(grid.material(2, 4, 0)).isEqualTo(AIR);
        assertThat(grid.material(3, 2, 0)).isEqualTo(AIR);
        assertThat(grid.material(4, 2, 0)).isEqualTo(AIR);
        assertThat(grid.material(4, 3, 0)).isEqualTo(AIR);
        assertThat(grid.material(5, 1, 0)).isEqualTo(TALL_PLANT);
        assertThat(grid.material(5, 2, 0)).isEqualTo(TALL_PLANT);
        assertThat(grid.material(0, 4, 2)).isEqualTo(ROPES);
        assertThat(grid.material(0, 3, 2)).isEqualTo(SANDBAG);
        assertThat(grid.material(1, 3, 2)).isEqualTo(AIR);
        assertThat(grid.material(3, 2, 2)).isEqualTo(SCONCE);
        assertThat(grid.material(5, 2, 2)).isEqualTo(AIR);
    }

    @Test
    void settle_takesDownHalvesAndWhateverHungFromNothing()
    {
        var grid = new DungeonGrid(6, 6, 1);
        grid.fill(0, 0, 0, 5, 0, 0, FLOOR);
        grid.fill(0, 1, 0, 5, 4, 0, AIR);
        grid.fill(0, 5, 0, 5, 5, 0, CEILING);
        grid.set(0, 1, 0, DOOR, Direction.SOUTH);
        grid.set(0, 2, 0, DOOR, Direction.SOUTH, true);
        // Halves left alone
        grid.set(1, 1, 0, DOOR, Direction.SOUTH);
        grid.set(2, 1, 0, TALL_PLANT);
        grid.set(3, 4, 0, CHAIN);
        grid.set(3, 3, 0, BELL);
        grid.set(4, 3, 0, BELL);
        grid.set(4, 1, 0, WINCH);
        // Under a frame's beam that keeps the wind
        grid.set(5, 3, 0, GUST);
        grid.set(5, 2, 0, BELL);
        grid.set(3, 2, 0, WINCH);

        FixtureSupport.settle(grid, FixtureSupport.CHAIN_REACH);

        assertThat(grid.material(0, 1, 0)).isEqualTo(DOOR);
        assertThat(grid.material(0, 2, 0)).isEqualTo(DOOR);
        assertThat(grid.material(1, 1, 0)).isEqualTo(AIR);
        assertThat(grid.material(2, 1, 0)).isEqualTo(AIR);
        assertThat(grid.material(3, 3, 0)).isEqualTo(BELL);
        assertThat(grid.material(4, 3, 0)).isEqualTo(AIR);
        assertThat(grid.material(4, 1, 0)).isEqualTo(WINCH);
        assertThat(grid.material(5, 2, 0)).isEqualTo(BELL);
        assertThat(grid.material(3, 2, 0)).isEqualTo(AIR);
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void shell_isSealedByUnbreakableWall(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        int last = grid.width - 1;
        for (int a = 0; a <= last; a++)
        {
            for (int b = 0; b <= last; b++)
            {
                assertThat(grid.material(0, a, b)).isEqualTo(POCKET_WALL);
                assertThat(grid.material(last, a, b)).isEqualTo(POCKET_WALL);
                assertThat(grid.material(a, 0, b)).isEqualTo(POCKET_WALL);
                assertThat(grid.material(a, last, b)).isEqualTo(POCKET_WALL);
                assertThat(grid.material(a, b, 0)).isEqualTo(POCKET_WALL);
                assertThat(grid.material(a, b, last)).isEqualTo(POCKET_WALL);
            }
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void everyRoom_isReachableOnFootFromTheEntry(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var reached = walk(plan);

        assertThat(plan.rooms()).isNotEmpty();
        for (var room : plan.rooms())
        {
            if (room != plan.entryRoom())
                assertThat(room.doors).as("doors of %s in %s", room.kind.name(), blueprint).isNotEmpty();
            for (var door : room.doors)
            {
                boolean found = false;
                for (int y = door.y() - 3; y <= door.y() + 3 && !found; y++)
                    found = reached.get(index(plan.grid(), door.x(), y, door.z()));
                assertThat(found).as("door %s of %s in %s%n%s", door, room.kind.name(), blueprint, map(plan, reached, door.y() + 1) + map(plan, reached, plan.entry()[1])).isTrue();
            }
        }
    }

    /**
     * A top view for failure messages: + reached on foot, # solid, . open, ~ water.
     */
    private static String map(DungeonPlan plan, BitSet reached, int y)
    {
        var grid = plan.grid();
        var text = new StringBuilder("entry ").append(java.util.Arrays.toString(plan.entry())).append(" at height ").append(y).append('\n');
        for (int z = 0; z < grid.depth; z++)
        {
            for (int x = 0; x < grid.width; x++)
            {
                var material = grid.material(x, y, z);
                char symbol = material == FLUID ? '~' : material.isPassable() ? '.' : '#';
                if (reached.get(index(grid, x, y, z)))
                    symbol = '+';
                text.append(symbol);
            }
            text.append('\n');
        }
        return text.toString();
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void resources_includeEveryCrystalAndChests(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var counts = new EnumMap<DungeonCrystal, Integer>(DungeonCrystal.class);
        int metal = 0;
        var grid = plan.grid();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    var material = grid.material(x, y, z);
                    if (material.isCrystal())
                        counts.merge(material.crystalKind(), 1, Integer::sum);
                    else if (material.name().startsWith("METAL"))
                        metal++;
                }
            }
        }

        assertThat(counts).as("crystals of %s", blueprint).containsKey(DungeonCrystal.MEMORIAM);
        assertThat(counts.size() >= 2).as("crystal kinds of %s", blueprint).isTrue();
        assertThat(plan.chests()).as("chests of %s", blueprint).isNotEmpty();
        if (blueprint.size() != DungeonSize.SMALL)
            assertThat(metal).as("metal of %s", blueprint).isPositive();
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void forestRooms_eachHoldToxicWater(DungeonBlueprint blueprint)
    {
        if (blueprint.theme() != DungeonTheme.FOREST)
            return;

        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var room : plan.rooms())
        {
            if (room.kind.template() != null)
                continue;

            boolean found = false;
            for (int y = room.minY() - 3; y <= room.maxY() && !found; y++)
            {
                for (int z = room.minZ(); z <= room.maxZ() && !found; z++)
                {
                    for (int x = room.minX(); x <= room.maxX() && !found; x++)
                        found = grid.material(x, y, z) == FLUID;
                }
            }
            assertThat(found).as("water in %s of %s", room.kind.name(), blueprint).isTrue();
        }
    }

    private static Stream<Arguments> depths()
    {
        return dungeons().filter(arguments -> ((DungeonBlueprint) arguments.get()[0]).theme() == DungeonTheme.DEPTHS);
    }

    private static EnumMap<DungeonMaterial, Integer> count(DungeonGrid grid)
    {
        var counts = new EnumMap<DungeonMaterial, Integer>(DungeonMaterial.class);
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                    counts.merge(grid.material(x, y, z), 1, Integer::sum);
            }
        }
        return counts;
    }

    @ParameterizedTest
    @MethodSource("depths")
    void stillDepths_holdNoWater(DungeonBlueprint blueprint)
    {
        assertThat(count(PLANS.of(blueprint).grid())).doesNotContainKey(FLUID);
    }

    @ParameterizedTest
    @MethodSource("depths")
    void stillDepths_holdReefLifeAndSmokers(DungeonBlueprint blueprint)
    {
        var counts = count(PLANS.of(blueprint).grid());
        assertThat(counts).as("smokers of %s", blueprint).containsKey(SMOKER_VENT);
        assertThat(counts).as("coral of %s", blueprint).containsKey(CORAL_GROWTH);
        assertThat(counts).as("drifting algae of %s", blueprint).containsKey(DRIFT_ALGAE_TIP);
        assertThat(counts).as("coral blocks of %s", blueprint).containsKey(CORAL_BLOCK);
        assertThat(counts).as("kelp of %s", blueprint).containsKey(KELP_TIP);
        assertThat(counts).as("tube worms of %s", blueprint).containsKey(TALL_PLANT);
    }

    @Test
    void stillDepths_doNotComeInSmall()
    {
        var medium = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, 1, 0);
        int x = medium.origin().getX();
        int z = medium.origin().getZ();
        int rowBefore = z - 1024;

        assertThat(DungeonAddress.at(x, z)).isEqualTo(medium);
        assertThat(DungeonAddress.at(x, rowBefore)).isNull();
        assertThatThrownBy(() -> new DungeonAddress(DungeonSize.SMALL, DungeonTheme.DEPTHS, 1, 0)).isInstanceOf(IllegalArgumentException.class);

        var smallCathedral = new DungeonAddress(DungeonSize.SMALL, DungeonTheme.CATHEDRAL, 1, 0);
        assertThat(DungeonAddress.at(smallCathedral.origin().getX(), smallCathedral.origin().getZ())).isEqualTo(smallCathedral);
    }

    @Test
    void harderStillDepths_holdMoreSmokers()
    {
        double easy = averageSmokers(DungeonAddress.MIN_DIFFICULTY);
        double hard = averageSmokers(DungeonAddress.MAX_DIFFICULTY);
        assertThat(hard).isGreaterThan(easy * 1.3);
    }

    private static double averageSmokers(int difficulty)
    {
        int seeds = 16;
        int smokers = 0;
        for (int seed = 0; seed < seeds; seed++)
        {
            var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, difficulty, DungeonLayout.BURIED, 104729L * seed);
            smokers += count(DungeonPlan.generate(blueprint).grid()).getOrDefault(SMOKER_VENT, 0);
        }
        return smokers / (double) seeds;
    }

    /**
     * Everything alive stands on something a player could not walk through, and survives its first block update in the world.
     */
    @ParameterizedTest
    @MethodSource("depths")
    void stillDepthsLife_isAttachedToSolidSurfaces(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    var material = grid.material(x, y, z);
                    switch (material)
                    {
                        case CORAL_GROWTH, GLOW_ALGAE, BARNACLE, ANEMONE ->
                        {
                            var facing = DungeonCell.facing(grid.cell(x, y, z));
                            var support = grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ());
                            assertThat(isSolidSupport(support)).as("%s on %s at %s %s %s facing %s of %s", material, support, x, y, z, facing, blueprint).isTrue();
                        }
                        case KELP, KELP_TIP ->
                        {
                            var below = grid.material(x, y - 1, z);
                            assertThat(below == KELP || isSolidSupport(below)).as("kelp on %s at %s %s %s of %s", below, x, y, z, blueprint).isTrue();
                            if (material == KELP)
                                assertThat(grid.material(x, y + 1, z)).isIn(KELP, KELP_TIP);
                        }
                        case DRIFT_ALGAE, DRIFT_ALGAE_TIP ->
                        {
                            var above = grid.material(x, y + 1, z);
                            assertThat(above == DRIFT_ALGAE || isSolidSupport(above)).as("algae under %s at %s %s %s of %s", above, x, y, z, blueprint).isTrue();
                            if (material == DRIFT_ALGAE)
                                assertThat(grid.material(x, y - 1, z)).isIn(DRIFT_ALGAE, DRIFT_ALGAE_TIP);
                        }
                        case TALL_PLANT ->
                        {
                            boolean upper = DungeonCell.flipped(grid.cell(x, y, z));
                            if (upper)
                                assertThat(grid.material(x, y - 1, z)).isEqualTo(TALL_PLANT);
                            else
                            {
                                assertThat(isSolidSupport(grid.material(x, y - 1, z))).as("tube worms at %s %s %s of %s", x, y, z, blueprint).isTrue();
                                assertThat(grid.material(x, y + 1, z)).isEqualTo(TALL_PLANT);
                            }
                        }
                        default ->
                        {
                        }
                    }
                }
            }
        }
    }

    private static boolean isSolidSupport(DungeonMaterial material)
    {
        return material != TEMPLATE && material.isCube() && !material.isOpen();
    }

    @ParameterizedTest
    @MethodSource("depths")
    void smokers_haveRoomToFireAndStayAwayFromTheEntry(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    if (grid.material(x, y, z) != SMOKER_VENT)
                        continue;
                    assertThat(Math.abs(x - entry[0]) + Math.abs(z - entry[2])).as("smoker %s %s %s of %s", x, y, z, blueprint).isGreaterThanOrEqualTo(10);
                    for (int up = 1; up <= 2; up++)
                        assertThat(grid.material(x, y + up, z).isPassable()).as("above smoker %s %s %s of %s", x, y, z, blueprint).isTrue();
                }
            }
        }
    }

    /**
     * A corridor flight ends on a step level with the floor it climbs to, not below a full block that has to be jumped onto.
     */
    @ParameterizedTest
    @MethodSource("dungeons")
    void corridorStairs_endOnAStepLevelWithTheUpperFloor(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var top : plan.stairTops())
        {
            short cell = grid.cell(top.x(), top.y(), top.z());
            assertThat(DungeonCell.material(cell)).as("%s", top).isEqualTo(STAIRS);
            assertThat(DungeonCell.facing(cell)).as("%s", top).isEqualTo(top.up());        }
    }

    /**
     * Every tread of a corridor flight has room over it to walk up: three blocks over one with a higher tread after it, which the player's
     * head passes over on the way up, and two over the top one, which leads onto level floor.
     */
    @ParameterizedTest
    @MethodSource("dungeons")
    void corridorStairs_haveHeadroomOverEveryTread(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var top : plan.stairTops())
        {
            for (int down = 0; down < DungeonSize.CELL; down++)
            {
                int x = top.x() - top.up().getStepX() * down, y = top.y() - down, z = top.z() - top.up().getStepZ() * down;
                assertThat(grid.material(x, y, z)).as("tread %s below %s of %s", down, top, blueprint).isEqualTo(STAIRS);
                for (int up = 1; up <= (down == 0 ? 2 : 3); up++)
                    assertThat(grid.material(x, y + up, z).isPassable()).as("%s over tread %s below %s of %s", up, down, top, blueprint).isTrue();
            }
        }
    }

    /**
     * The Rime Bastion's tower and wall flights keep the stair rule in the finished plan, after frost, erosion and hazards have had their turn:
     * three blocks clear over a tread a higher one follows, two over the top one.
     */
    @ParameterizedTest
    @MethodSource("rime")
    void rimeStairs_keepTheirHeadroomInTheFinishedPlan(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var room : plan.rooms())
        {
            if (!room.kind.name().equals("round_tower") && !room.kind.name().equals("curtain_wall"))
                continue;
            for (int y = room.minY(); y <= room.maxY(); y++)
            {
                for (int z = room.minZ(); z <= room.maxZ(); z++)
                {
                    for (int x = room.minX(); x <= room.maxX(); x++)
                    {
                        short cell = grid.cell(x, y, z);
                        if (DungeonCell.material(cell) != STAIRS)
                            continue;
                        var facing = DungeonCell.facing(cell);
                        boolean higher = grid.material(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
                        for (int up = 1; up <= (higher ? 3 : 2); up++)
                            assertThat(grid.material(x, y + up, z).isPassable()).as("%s over tread %d %d %d of %s in %s", up, x, y, z, room.kind.name(), blueprint).isTrue();
                    }
                }
            }
        }
    }

    private static Stream<Arguments> rime()
    {
        return dungeons().filter(arguments -> ((DungeonBlueprint) arguments.get()[0]).theme() == DungeonTheme.RIME);
    }

    private static Stream<Arguments> monastery()
    {
        return dungeons().filter(arguments -> ((DungeonBlueprint) arguments.get()[0]).theme() == DungeonTheme.MONASTERY);
    }

    /**
     * The undercrofts cut into the rock under a monastery's buildings are reached on foot from the entry, left again by climbing their flight, and
     * keep three blocks clear over every tread a higher one follows, two over the top one.
     */
    @ParameterizedTest
    @MethodSource("monastery")
    void monasteryUndercrofts_areWalkedIntoAndClimbedOutOf(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var reached = walk(plan);
        for (var room : plan.rooms())
        {
            int floor = room.minY();
            int[] landing = null;
            for (int z = room.minZ(); z <= room.maxZ(); z++)
            {
                for (int x = room.minX(); x <= room.maxX(); x++)
                {
                    for (int y = floor - RoomCanvas.BELOW; y < floor; y++)
                    {
                        if (!isInFlight(grid, x, y, z))
                            continue;
                        var facing = DungeonCell.facing(grid.cell(x, y, z));
                        boolean higher = grid.material(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
                        for (int up = 1; up <= (higher ? 3 : 2); up++)
                            assertThat(grid.material(x, y + up, z).isPassable()).as("%s over tread %d %d %d of %s in %s", up, x, y, z, room.kind.name(), blueprint).isTrue();
                        if (y == floor - RoomCanvas.BELOW + 1)
                            landing = new int[] { x - facing.getStepX(), y, z - facing.getStepZ() };
                    }
                }
            }
            if (landing == null)
                continue;
            assertThat(reached.get(index(grid, landing[0], landing[1], landing[2]))).as("undercroft landing %s of %s in %s", java.util.Arrays.toString(landing), room.kind.name(), blueprint).isTrue();
            var climbed = walk(plan, landing);
            boolean out = false;
            for (int z = room.minZ(); z <= room.maxZ() && !out; z++)
            {
                for (int x = room.minX(); x <= room.maxX() && !out; x++)
                    out = climbed.get(index(grid, x, floor + 1, z));
            }
            assertThat(out).as("climbing out of the undercroft of %s in %s", room.kind.name(), blueprint).isTrue();
        }
    }

    /**
     * A stair with another a step higher or lower along its heading, as in a flight, unlike a bench or a stair a warp left on its own.
     */
    private static boolean isInFlight(DungeonGrid grid, int x, int y, int z)
    {
        short cell = grid.cell(x, y, z);
        if (DungeonCell.material(cell) != STAIRS)
            return false;
        var facing = DungeonCell.facing(cell);
        for (int step = -1; step <= 1; step += 2)
        {
            short next = grid.cell(x + facing.getStepX() * step, y + step, z + facing.getStepZ() * step);
            if (DungeonCell.material(next) == STAIRS && DungeonCell.facing(next) == facing)
                return true;
        }
        return false;
    }

    @Test
    void monasteries_haveUndercroftsAndCoveredWays()
    {
        int undercrofts = 0;
        int covered = 0;
        for (var arguments : monastery().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            var grid = plan.grid();
            for (var room : plan.rooms())
            {
                for (int y = room.minY() - RoomCanvas.BELOW; y < room.minY(); y++)
                {
                    for (int z = room.minZ(); z <= room.maxZ(); z++)
                    {
                        for (int x = room.minX(); x <= room.maxX(); x++)
                        {
                            if (isInFlight(grid, x, y, z))
                                undercrofts++;
                        }
                    }
                }
            }
            for (int y = 1; y < grid.height; y++)
            {
                for (int z = 0; z < grid.depth; z++)
                {
                    for (int x = 0; x < grid.width; x++)
                    {
                        if (grid.material(x, y, z) == ROOF_SLAB && grid.material(x, y - 1, z) == CEILING)
                            covered++;
                    }
                }
            }
        }
        assertThat(undercrofts).as("undercroft treads").isGreaterThan(20);
        assertThat(covered).as("covered gallery roof").isGreaterThan(100);
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void generation_isDeterministic(DungeonBlueprint blueprint)
    {
        if (blueprint.size() == DungeonSize.LARGE)
            return;

        var first = PLANS.of(blueprint).grid();
        var second = DungeonPlan.generate(blueprint).grid();
        for (int y = 0; y < first.height; y++)
        {
            for (int z = 0; z < first.depth; z++)
            {
                for (int x = 0; x < first.width; x++)
                    assertThat(first.cell(x, y, z)).isEqualTo(second.cell(x, y, z));
            }
        }
    }

    @ParameterizedTest
    @MethodSource("dungeons")
    void returnRift_floatsWithinReachOfTheArrival(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        var rift = plan.returnRift();

        assertThat(grid.material(rift[0], rift[1], rift[2])).as("rift of %s", blueprint).isEqualTo(RETURN_RIFT);
        assertThat(Math.abs(rift[0] - entry[0]) + Math.abs(rift[2] - entry[2])).isLessThanOrEqualTo(2);
        assertThat(rift[1]).isEqualTo(entry[1] + 1);

        int rifts = 0;
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                {
                    if (grid.material(x, y, z) == RETURN_RIFT)
                        rifts++;
                }
            }
        }
        assertThat(rifts).as("rifts in %s", blueprint).isEqualTo(1);
    }

    static int index(DungeonGrid grid, int x, int y, int z)
    {
        return (y * grid.depth + z) * grid.width + x;
    }

    private static boolean canStand(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 1, z))
            return false;

        var below = grid.material(x, y - 1, z);
        boolean support = !below.isPassable() && below != FENCE && below != WOOD_FENCE && below != METAL_WALL && below != GRATE && below != TEMPLATE;
        return support && grid.material(x, y, z).isPassable() && grid.material(x, y + 1, z).isPassable();
    }

    static BitSet walk(DungeonPlan plan)
    {
        return walk(plan, plan.entry());
    }

    static BitSet walk(DungeonPlan plan, int[] entry)
    {
        var grid = plan.grid();
        var reached = new BitSet(grid.width * grid.height * grid.depth);
        var queue = new ArrayDeque<int[]>();
        assertThat(canStand(grid, entry[0], entry[1], entry[2])).as("start %s of %s", java.util.Arrays.toString(entry), plan.blueprint()).isTrue();

        reached.set(index(grid, entry[0], entry[1], entry[2]));
        queue.add(entry);
        int[][] sides = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        while (!queue.isEmpty())
        {
            var at = queue.poll();
            for (var side : sides)
            {
                int x = at[0] + side[0];
                int z = at[2] + side[1];
                for (int y = at[1] + MAX_STEP_UP; y >= at[1] - MAX_DROP; y--)
                {
                    if (!canStand(grid, x, y, z) || !grid.material(x, Math.max(y, at[1]) + 1, z).isPassable())
                        continue;
                    if (y > at[1] && !grid.material(at[0], y + 1, at[2]).isPassable())
                        continue;

                    int key = index(grid, x, y, z);
                    if (!reached.get(key))
                    {
                        reached.set(key);
                        queue.add(new int[] { x, y, z });
                    }
                }
            }
        }
        return reached;
    }
}
