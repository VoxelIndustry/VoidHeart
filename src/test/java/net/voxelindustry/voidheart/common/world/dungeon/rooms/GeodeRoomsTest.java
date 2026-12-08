package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class GeodeRoomsTest
{
    private static final int TRIALS = 120;
    private static final int MAX_DROP = 8;
    private static final int PLATFORM = -3;

    @Test
    void metroStairs_climbFromThePlatformBackToTheHall()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (3 + random.nextInt(2));
            int d = DungeonSize.CELL * (3 + random.nextInt(2));
            int h = DungeonSize.CELL * (2 + random.nextInt(2));
            var c = draw(GeodeRooms::metroEntrance, w, h, d, random);
            assertStairRule(c, "metro " + trial);

            int[] platform = find(c, PLATFORM, FLOOR);
            if (platform == null)
                continue;
            built++;
            assertThat(reaches(c, platform, 0)).as("hall from the platform of metro %s (%dx%dx%d)", trial, w, h, d).isTrue();
        }
        assertThat(built).as("metro entrances with a platform").isGreaterThan(TRIALS / 2);
    }

    @Test
    void clockTower_climbsToItsLookout()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (2 + random.nextInt(2));
            int d = DungeonSize.CELL * (2 + random.nextInt(2));
            int h = DungeonSize.CELL * (3 + random.nextInt(3));
            var c = draw(GeodeRooms::clockTower, w, h, d, random);
            assertStairRule(c, "clock tower " + trial);
            int lookout = h - 4;
            if (c.get(w / 2, lookout + 1, d / 2) != CHEST)
                continue;
            built++;
            assertThat(reaches(c, new int[] { w / 2, 0, d / 2 }, lookout)).as("lookout of clock tower %s", trial).isTrue();
        }
        assertThat(built).as("clock towers with a climb").isGreaterThan(TRIALS * 3 / 4);
    }

    @Test
    void everyRoom_drawsWithoutLeavingHalfASingingCrystal()
    {
        List<Consumer<RoomCanvas>> rooms = List.of(GeodeRooms::arcade, GeodeRooms::storeAtrium, GeodeRooms::metroEntrance, GeodeRooms::conservatory,
                GeodeRooms::salon, GeodeRooms::clockTower, GeodeRooms::vault);
        int[][] sizes = { { 4, 8, 3, 5 }, { 5, 6, 3, 5 }, { 3, 4, 2, 3 }, { 3, 5, 2, 3 }, { 2, 4, 1, 2 }, { 2, 3, 3, 5 }, { 2, 3, 1, 2 } };
        for (int room = 0; room < rooms.size(); room++)
        {
            for (int trial = 0; trial < 30; trial++)
            {
                var random = RandomSource.create(trial * 31L + room);
                int[] size = sizes[room];
                int w = DungeonSize.CELL * (size[0] + random.nextInt(size[1] - size[0] + 1));
                int d = DungeonSize.CELL * (size[0] + random.nextInt(size[1] - size[0] + 1));
                int h = DungeonSize.CELL * (size[2] + random.nextInt(size[3] - size[2] + 1));
                var c = draw(rooms.get(room), w, h, d, random);
                for (int y = 1; y < c.h; y++)
                {
                    for (int z = 0; z <= c.d; z++)
                    {
                        for (int x = 0; x <= c.w; x++)
                        {
                            var material = c.get(x, y, z);
                            if (material != SINGING_AZURIUM && material != SINGING_RUBRUM)
                                continue;
                            short cell = c.rawCell(x, y + RoomCanvas.BELOW, z);
                            if (DungeonCell.flipped(cell))
                                assertThat(c.get(x, y - 1, z)).as("under the top half at %d %d %d of room %d", x, y, z, room).isEqualTo(material);
                            else
                                assertThat(c.get(x, y + 1, z)).as("over the lower half at %d %d %d of room %d", x, y, z, room).isEqualTo(material);
                        }
                    }
                }
            }
        }
    }

    @Test
    void vaultProfile_springsFromBothWallsToTheCrown()
    {
        int[] heights = GeodeRooms.vaultProfile(16, 7, 11);
        assertThat(heights[0]).isEqualTo(7);
        assertThat(heights[16]).isEqualTo(7);
        assertThat(heights[8]).isEqualTo(11);
        for (int v = 0; v <= 16; v++)
            assertThat(heights[v]).isEqualTo(heights[16 - v]);
    }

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

    private static int[] find(RoomCanvas c, int y, DungeonMaterial material)
    {
        for (int z = 0; z <= c.d; z++)
        {
            for (int x = 0; x <= c.w; x++)
            {
                if (c.get(x, y, z) == material && standable(c, x, y, z))
                    return new int[] { x, y, z };
            }
        }
        return null;
    }

    /**
     * Three blocks clear over every tread a higher one follows, two over the top one.
     */
    private static void assertStairRule(RoomCanvas c, String room)
    {
        for (int y = 1 - RoomCanvas.BELOW; y < c.h; y++)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    if (c.get(x, y, z) != STAIRS)
                        continue;
                    var facing = facing(c, x, y, z);
                    boolean higher = c.get(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
                    for (int up = 1; up <= (higher ? 3 : 2) && y + up <= c.h; up++)
                        assertThat(c.get(x, y + up, z).isPassable()).as("%s over tread %d %d %d of %s", up, x, y, z, room).isTrue();
                }
            }
        }
    }

    private static Direction facing(RoomCanvas c, int x, int y, int z)
    {
        return DungeonCell.facing(c.cells().cell(x, y + RoomCanvas.BELOW, z));
    }

    /**
     * Walks in half blocks: a step may rise half a block, a whole one only from a tread onto the next tread up its flight, and every place stood on
     * needs two blocks clear over it. Reached once it stands off the stairs at the goal height.
     */
    private static boolean reaches(RoomCanvas c, int[] start, int goalY)
    {
        int low = -RoomCanvas.BELOW;
        var seen = new boolean[c.w + 1][c.h + 1 - low][c.d + 1];
        var open = new ArrayDeque<int[]>();
        open.add(start);
        seen[start[0]][start[1] - low][start[2]] = true;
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
                for (int y = Math.max(low, at[1] - MAX_DROP); y <= Math.min(c.h - 2, at[1] + 1); y++)
                {
                    var to = c.get(x, y, z);
                    if (seen[x][y - low][z] || !standable(c, x, y, z))
                        continue;
                    int rise = surface(to, y) - surface;
                    boolean upFlight = rise == 2 && to == STAIRS && from == STAIRS && facing(c, x, y, z) == side && facing(c, at[0], at[1], at[2]) == side;
                    if (rise > 1 && !upFlight || -rise > MAX_DROP * 2)
                        continue;
                    seen[x][y - low][z] = true;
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
}
