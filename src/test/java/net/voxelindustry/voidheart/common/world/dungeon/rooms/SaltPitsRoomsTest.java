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

class SaltPitsRoomsTest
{
    private static final int TRIALS = 120;
    private static final int MAX_DROP = 8;

    @Test
    void stairHall_climbsFromTheFloorOntoItsGallery()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (2 + random.nextInt(3));
            int d = DungeonSize.CELL * (2 + random.nextInt(3));
            int h = DungeonSize.CELL * (2 + random.nextInt(2));
            var c = draw(SaltPitsRooms::stairHall, w, h, d, random);
            assertStairRule(c, "stair hall " + trial);
            int top = topTread(c);
            if (top < 0)
                continue;

            built++;
            // The top tread is level with the gallery's floor
            assertThat(reachesHeight(c, top)).as("gallery of stair hall %s (%dx%dx%d)", trial, w, h, d).isTrue();
        }
        assertThat(built).as("stair halls with a flight").isGreaterThan(TRIALS / 2);
    }

    @Test
    void shaft_ladderRunsFromTheFloorToItsTopLanding()
    {
        int built = 0;
        for (int trial = 0; trial < TRIALS; trial++)
        {
            var random = RandomSource.create(trial);
            int w = DungeonSize.CELL * (2 + random.nextInt(2));
            int d = DungeonSize.CELL * (2 + random.nextInt(2));
            int h = DungeonSize.CELL * (3 + random.nextInt(3));
            var c = draw(SaltPitsRooms::shaft, w, h, d, random);

            int ladderX = -1, highest = 0;
            for (int x = 0; x <= c.w; x++)
            {
                if (c.get(x, 1, 1) == LADDER)
                    ladderX = x;
            }
            if (ladderX < 0)
                continue;
            built++;
            while (c.get(ladderX, highest + 1, 1) == LADDER)
                highest++;
            for (int y = 1; y <= highest; y++)
            {
                assertThat(c.get(ladderX, y, 0).isCube()).as("wall behind ladder at %d of shaft %s", y, trial).isTrue();
                assertThat(DungeonCell.facing(c.cells().cell(ladderX, y + RoomCanvas.BELOW, 1))).isEqualTo(Direction.SOUTH);
            }
            int landing = highest - 1;
            boolean beside = c.get(ladderX - 1, landing, 1) == PLANKS || c.get(ladderX + 1, landing, 1) == PLANKS
                             || c.get(ladderX, landing, 2) == PLANKS;
            assertThat(beside).as("top landing beside ladder top %d of shaft %s (%dx%dx%d)", highest, trial, w, h, d).isTrue();
            assertThat(c.get(ladderX, landing + 1, 2).isPassable() || c.get(ladderX + 1, landing + 1, 1).isPassable()).isTrue();
        }
        assertThat(built).as("shafts with a ladder").isGreaterThan(TRIALS / 2);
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

    private static int topTread(RoomCanvas c)
    {
        int top = -1;
        for (int y = 1; y < c.h; y++)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    if (c.get(x, y, z) == STAIRS)
                        top = Math.max(top, y);
                }
            }
        }
        return top;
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
     * Walks from anywhere on the floor, in half blocks: a step may rise half a block, a whole one only from a tread onto the next tread up its flight,
     * and every place stood on needs two blocks clear over it. Reaching the goal means standing on something other than a tread at that height.
     */
    private static boolean reachesHeight(RoomCanvas c, int goalY)
    {
        var seen = new boolean[c.w + 1][c.h + 1][c.d + 1];
        var open = new ArrayDeque<int[]>();
        for (int z = 1; z < c.d; z++)
        {
            for (int x = 1; x < c.w; x++)
            {
                if (standable(c, x, 0, z))
                {
                    seen[x][0][z] = true;
                    open.add(new int[] { x, 0, z });
                }
            }
        }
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
}
