package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.content.theatre.StageLift;
import net.voxelindustry.voidheart.common.content.theatre.StageTraps;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class TheatreRoomsTest
{
    private static final int TRIALS = 80;
    private static final int MAX_DROP = 8;
    private static final int MIN_TRAP_DROP = 5;

    @Test
    void auditorium_flightsClimbFromTheStallsOntoTheDeck()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            var c = draw(TheatreRooms::auditorium, cells(random, 6, 8), cells(random, 4, 6), cells(random, 6, 8), random);
            assertStairRule(c, "auditorium " + trial);
            if (!hasStairs(c))
                continue;
            built++;
            assertThat(reachesHeight(c, TheatreRooms.DECK)).as("deck of auditorium %s (%dx%dx%d)%n%s", trial, c.w, c.h, c.d, side(c)).isTrue();
        }
        assertThat(built).as("auditoriums with a flight").isGreaterThan(TRIALS * 3 / 4);
    }

    @Test
    void rehearsalStage_flightsClimbOntoTheDeck()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            var c = draw(TheatreRooms::rehearsalStage, cells(random, 3, 5), cells(random, 3, 4), cells(random, 3, 5), random);
            assertStairRule(c, "stage " + trial);
            if (!hasStairs(c))
                continue;
            built++;
            assertThat(reachesHeight(c, TheatreRooms.DECK)).as("deck of stage %s (%dx%dx%d)%n%s", trial, c.w, c.h, c.d, side(c)).isTrue();
        }
        assertThat(built).as("stages with a flight").isGreaterThan(TRIALS * 3 / 4);
    }

    @Test
    void grandFoyer_stairClimbsOntoTheBalcony()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            var c = draw(TheatreRooms::grandFoyer, cells(random, 4, 6), cells(random, 3, 4), cells(random, 4, 6), random);
            assertStairRule(c, "foyer " + trial);
            if (!hasStairs(c))
                continue;
            built++;
            assertThat(reachesHeight(c, TheatreRooms.DECK)).as("balcony of foyer %s (%dx%dx%d)%n%s", trial, c.w, c.h, c.d, side(c)).isTrue();
        }
        assertThat(built).as("foyers with a stair").isGreaterThan(TRIALS * 3 / 4);
    }

    @Test
    void flyTower_flightClimbsToTheFirstGallery()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            var c = draw(TheatreRooms::flyTower, cells(random, 2, 3), cells(random, 4, 6), cells(random, 2, 3), random);
            assertStairRule(c, "fly tower " + trial);
            if (!hasStairs(c))
                continue;
            built++;
            assertThat(reachesHeight(c, 6)).as("gallery of fly tower %s (%dx%dx%d)%n%s", trial, c.w, c.h, c.d, side(c)).isTrue();
        }
        assertThat(built).as("fly towers with a flight").isGreaterThan(TRIALS / 2);
    }

    /** A trap drops whoever it opens under far enough to hurt, never so far it kills, onto the understage floor. */
    @Test
    void stageTraps_dropFiveToEightBlocksOntoSolidFloor()
    {
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            for (var c : List.of(draw(TheatreRooms::auditorium, cells(random, 6, 8), cells(random, 4, 6), cells(random, 6, 8), random),
                    draw(TheatreRooms::rehearsalStage, cells(random, 3, 5), cells(random, 3, 4), cells(random, 3, 5), random)))
            {
                int traps = 0;
                for (var trap : positions(c, STAGE_TRAP))
                {
                    traps++;
                    int y = trap.getY() - 1;
                    while (y > -RoomCanvas.BELOW && c.get(trap.getX(), y, trap.getZ()).isPassable())
                        y--;
                    int drop = trap.getY() - y;
                    var floor = c.get(trap.getX(), y, trap.getZ());
                    assertThat(drop).as("drop under trap %s in trial %d", trap, trial).isBetween(MIN_TRAP_DROP, MAX_DROP);
                    assertThat(floor.isCube() && !floor.isPassable()).as("floor under trap %s in trial %d: %s", trap, trial, floor).isTrue();
                }
                assertThat(traps).as("traps in trial %d", trial).isPositive();
            }
        }
    }

    /** Turned, a stage's winch finds its lift and raises it flush with the deck, a way back up out of the understage. */
    @Test
    void stageLift_risesFlushWithTheDeckFromItsWinch()
    {
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            var c = draw(TheatreRooms::auditorium, cells(random, 6, 8), cells(random, 4, 6), cells(random, 6, 8), random);
            var lifts = positions(c, STAGE_LIFT);
            var winches = positions(c, LIFT_WINCH);
            assertThat(lifts).as("lift in trial %d", trial).isNotEmpty();
            assertThat(winches).as("winch in trial %d", trial).hasSize(1);

            var platform = StageTraps.joined(lifts.getFirst(), lifts::contains, StageLift.MOST_PLATFORM);
            assertThat(platform).containsExactlyInAnyOrderElementsOf(lifts);
            assertThat(lifts).allSatisfy(lift -> assertThat(Math.max(Math.abs(lift.getX() - winches.getFirst().getX()), Math.max(
                    Math.abs(lift.getY() - winches.getFirst().getY()), Math.abs(lift.getZ() - winches.getFirst().getZ())))).isLessThanOrEqualTo(StageLift.WINCH_REACH));

            int up = StageLift.travel(platform, pos -> isSolid(c, pos));
            assertThat(up).as("rise of the lift in trial %d", trial).isEqualTo(TheatreRooms.DECK);
        }
    }

    private static boolean isSolid(RoomCanvas c, BlockPos pos)
    {
        if (pos.getX() < 0 || pos.getZ() < 0 || pos.getX() > c.w || pos.getZ() > c.d || pos.getY() < -RoomCanvas.BELOW || pos.getY() > c.h)
            return false;
        var material = c.get(pos.getX(), pos.getY(), pos.getZ());
        return material.isCube() && !material.isPassable() || material == STAGE_LIFT;
    }

    private static int cells(RandomSource random, int min, int max)
    {
        return DungeonSize.CELL * (min + random.nextInt(max - min + 1));
    }

    private static List<BlockPos> positions(RoomCanvas c, DungeonMaterial wanted)
    {
        var found = new ArrayList<BlockPos>();
        for (int y = -RoomCanvas.BELOW; y <= c.h; y++)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    if (c.get(x, y, z) == wanted)
                        found.add(new BlockPos(x, y, z));
                }
            }
        }
        return found;
    }

    // Draws the room, then cuts walkways from one to three doors at cell middles as the plan does
    private static RoomCanvas draw(Consumer<RoomCanvas> builder, int w, int h, int d, RandomSource random)
    {
        var c = new RoomCanvas(w, h, d, random, null, false);
        builder.accept(c);
        int doors = 1 + random.nextInt(3);
        for (int i = 0; i < doors; i++)
        {
            switch (random.nextInt(4))
            {
                case 0 -> c.carveWalkway(0, middle(d, random));
                case 1 -> c.carveWalkway(w, middle(d, random));
                case 2 -> c.carveWalkway(middle(w, random), 0);
                default -> c.carveWalkway(middle(w, random), d);
            }
        }
        c.finish();
        return c;
    }

    private static int middle(int side, RandomSource random)
    {
        return DungeonSize.CELL * random.nextInt(side / DungeonSize.CELL) + DungeonSize.CELL / 2;
    }

    private static boolean hasStairs(RoomCanvas c)
    {
        return !positions(c, STAIRS).isEmpty();
    }

    /**
     * Three blocks clear over every tread a higher one follows, two over the top one.
     */
    private static void assertStairRule(RoomCanvas c, String room)
    {
        for (var tread : positions(c, STAIRS))
        {
            int x = tread.getX(), y = tread.getY(), z = tread.getZ();
            var facing = facing(c, x, y, z);
            boolean higher = c.get(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
            for (int up = 1; up <= (higher ? 3 : 2); up++)
                assertThat(c.get(x, y + up, z).isPassable()).as("%s over tread %d %d %d of %s", up, x, y, z, room).isTrue();
        }
    }

    private static Direction facing(RoomCanvas c, int x, int y, int z)
    {
        return DungeonCell.facing(c.cells().cell(x, y + RoomCanvas.BELOW, z));
    }

    /**
     * Walks from the room's middle, in half blocks: a step may rise half a block, a whole one only from a tread onto the next tread up its flight,
     * and every place stood on needs two blocks clear over it.
     */
    private static boolean reachesHeight(RoomCanvas c, int goalY)
    {
        var seen = new boolean[c.w + 1][c.h + 1 + RoomCanvas.BELOW][c.d + 1];
        var open = new ArrayDeque<int[]>();
        open.add(new int[] { c.w / 2, 0, c.d / 2 });
        seen[c.w / 2][RoomCanvas.BELOW][c.d / 2] = true;
        while (!open.isEmpty())
        {
            var at = open.poll();
            if (at[1] == goalY && c.get(at[0], at[1], at[2]) != STAIRS)
                return true;

            var from = c.get(at[0], at[1], at[2]);
            int surface = surface(from, at[1]);
            for (var side : Direction.Plane.HORIZONTAL)
            {
                int x = at[0] + side.getStepX();
                int z = at[2] + side.getStepZ();
                if (x < 0 || z < 0 || x > c.w || z > c.d)
                    continue;
                for (int y = Math.max(1 - RoomCanvas.BELOW, at[1] - MAX_DROP); y <= Math.min(c.h - 2, at[1] + 1); y++)
                {
                    var to = c.get(x, y, z);
                    if (seen[x][y + RoomCanvas.BELOW][z] || !standable(c, x, y, z))
                        continue;
                    int rise = surface(to, y) - surface;
                    boolean upFlight = rise == 2 && to == STAIRS && from == STAIRS && facing(c, x, y, z) == side && facing(c, at[0], at[1], at[2]) == side;
                    if (rise > 1 && !upFlight || -rise > MAX_DROP * 2)
                        continue;
                    seen[x][y + RoomCanvas.BELOW][z] = true;
                    open.add(new int[] { x, y, z });
                }
            }
        }
        return false;
    }

    private static boolean standable(RoomCanvas c, int x, int y, int z)
    {
        var material = c.get(x, y, z);
        if (material != STAIRS && (!material.isCube() || material.isPassable()))
            return false;
        return y + 2 <= c.h && c.get(x, y + 1, z).isPassable() && c.get(x, y + 2, z).isPassable();
    }

    private static int surface(DungeonMaterial material, int y)
    {
        return material == STAIRS ? y * 2 + 1 : y * 2 + 2;
    }

    // A side view across the room's middle for failure messages: S stairs, T traps, # solid, . open
    private static String side(RoomCanvas c)
    {
        var text = new StringBuilder();
        for (int y = c.h; y >= -RoomCanvas.BELOW; y--)
        {
            for (int x = 0; x <= c.w; x++)
            {
                var material = c.get(x, y, 1);
                text.append(material == STAIRS ? 'S' : material == STAGE_TRAP ? 'T' : material.isPassable() ? '.' : '#');
            }
            text.append('\n');
        }
        return text.toString();
    }
}
