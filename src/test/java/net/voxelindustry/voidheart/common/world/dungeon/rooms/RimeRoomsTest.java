package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class RimeRoomsTest
{
    private static final int TRIALS = 120;
    private static final int MAX_DROP = 8;

    @Test
    void towerStairs_climbFromTheFloorToTheLookout()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (2 + random.nextInt(2));
            int d = DungeonSize.CELL * (2 + random.nextInt(2));
            int h = DungeonSize.CELL * (3 + random.nextInt(3));
            var c = draw(RimeRooms::roundTower, w, h, d, random);

            int lookout = h - 4;
            boolean hasChest = c.get(w / 2, lookout + 1, d / 2) == CHEST;
            assertStairRule(c, "tower " + trial);
            if (!hasChest)
                continue;

            built++;
            assertThat(reachesHeight(c, lookout)).as("lookout of tower %s (%dx%dx%d)%n%s", trial, w, h, d, side(c)).isTrue();
        }
        assertThat(built).as("towers with a climb").isGreaterThan(TRIALS * 3 / 4);
    }

    @Test
    void wallStairs_climbFromTheWardOntoTheWalk()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (3 + random.nextInt(4));
            int d = DungeonSize.CELL * (3 + random.nextInt(4));
            int h = DungeonSize.CELL * (2 + random.nextInt(2));
            var c = draw(RimeRooms::curtainWall, w, h, d, random);
            assertStairRule(c, "wall " + trial);

            int top = Math.min(h - 3, 6);
            if (!hasStairs(c))
                continue;

            built++;
            assertThat(reachesHeight(c, top)).as("walk of wall %s (%dx%dx%d)", trial, w, h, d).isTrue();
        }
        assertThat(built).as("walls with a flight").isGreaterThan(TRIALS * 3 / 4);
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
        for (int y = 1; y < c.h; y++)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    if (c.get(x, y, z) == STAIRS)
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * Three blocks clear over every tread a higher one follows, two over the top one.
     */
    private static void assertStairRule(RoomCanvas c, String room)
    {
        for (int y = 1; y < c.h; y++)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    if (c.get(x, y, z) != STAIRS)
                        continue;
                    var facing = facing(c, x, y, z);
                    boolean higher = c.get(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
                    for (int up = 1; up <= (higher ? 3 : 2); up++)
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
     * Walks from the room's middle, in half blocks: a step may rise half a block, a whole one only from a tread onto the next tread up its flight,
     * and every place stood on needs two blocks clear over it.
     */
    private static boolean reachesHeight(RoomCanvas c, int goalY)
    {
        var seen = new boolean[c.w + 1][c.h + 1][c.d + 1];
        var open = new ArrayDeque<int[]>();
        open.add(new int[] { c.w / 2, 0, c.d / 2 });
        seen[c.w / 2][0][c.d / 2] = true;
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
                for (int y = Math.max(0, at[1] - MAX_DROP); y <= Math.min(c.h - 2, at[1] + 1); y++)
                {
                    var to = c.get(x, y, z);
                    if (seen[x][y][z] || !standable(c, x, y, z))
                        continue;
                    int rise = surface(to, y) - surface;
                    boolean upFlight = rise == 2 && to == STAIRS && from == STAIRS && facing(c, x, y, z) == side && facing(c, at[0], at[1], at[2]) == side;
                    if (rise > 1 && !upFlight || -rise > MAX_DROP * 2)
                        continue;
                    seen[x][y][z] = true;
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

    // A side view across the room's middle for failure messages: S stairs, # solid, . open
    private static String side(RoomCanvas c)
    {
        var text = new StringBuilder();
        for (int y = c.h; y >= 0; y--)
        {
            for (int x = 0; x <= c.w; x++)
            {
                var material = c.get(x, y, 1);
                text.append(material == STAIRS ? 'S' : material.isPassable() ? '.' : '#');
            }
            text.append('\n');
        }
        return text.toString();
    }
}
