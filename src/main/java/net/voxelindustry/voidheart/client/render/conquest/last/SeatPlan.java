package net.voxelindustry.voidheart.client.render.conquest.last;

import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.GOLD;
import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.VELVET;

/** The seat at the hall's end, of blocks as the hall is: a tall back under a half round of rays, set with a globe for each world brought in. */
final class SeatPlan
{
    private static final int FOOT = HallPlan.DAIS_TOP, MID = HallPlan.SEAT_Z;
    /** Where the half round over its back stands, over its foot. */
    private static final int ROUND = 20;
    private static final double ROUND_R = 5.5;
    /** A ray's half blocks to one side, across and over where the half round stands. */
    private static final int[][] RAYS = { { 0, 5 }, { 0, 6 }, { 0, 7 }, { 0, 8 }, { 3, 4 }, { 3, 5 }, { 3, 6 }, { 4, 6 }, { 4, 7 },
            { 5, 3 }, { 5, 4 }, { 6, 4 }, { 6, 5 }, { 7, 5 } };
    /** Where each world's globe is set, the first hauled first: over its back, on its corners, then down its posts. */
    private static final int[][] GLOBES = { { -1, 22, 2 }, { 2, 21, 2 }, { -4, 21, 2 }, { 5, 21, 3 }, { -7, 21, 3 },
            { 4, 17, 1 }, { -6, 17, 1 }, { 4, 14, 1 }, { -6, 14, 1 } };
    static final int MOST_GLOBES = GLOBES.length;

    private SeatPlan()
    {
    }

    static void set(HallGrid grid, int worlds)
    {
        base(grid);
        arms(grid);
        back(grid);
        rays(grid);
        for (int globe = 0; globe < Math.min(worlds, MOST_GLOBES); globe++)
            grid.globe(globe, GLOBES[globe][0], FOOT + GLOBES[globe][1], MID + GLOBES[globe][2]);
    }

    private static void base(HallGrid grid)
    {
        both(grid, 0, 0, -8, 8, 1, 6, GOLD);
        both(grid, 0, 1, -6, 7, 2, 5, GOLD);
        both(grid, 0, 2, -4, 4, 4, 4, GOLD);
        // A foot at each corner
        both(grid, 4, 2, -5, 6, 5, -3, GOLD);
        both(grid, 4, 2, -6, 7, 3, -3, GOLD);
        both(grid, 4, 3, -3, 5, 5, 2, GOLD);
        both(grid, 0, 4, -5, 5, 5, 3, GOLD);
        both(grid, 0, 5, -4, 4, 6, 3, VELVET);
    }

    private static void arms(HallGrid grid)
    {
        both(grid, 4, 5, -5, 6, 8, -3, GOLD);
        both(grid, 4, 8, -5, 6, 9, 4, GOLD);
        // Each ends in a scroll
        both(grid, 4, 7, -6, 7, 10, -4, GOLD);
        both(grid, 5, 8, -6, 6, 9, -5, null);
    }

    private static void back(HallGrid grid)
    {
        both(grid, 0, 5, 3, 4, 18, 5, GOLD);
        both(grid, 0, 6, 3, 3, 17, 4, VELVET);
        both(grid, 3, 6, 2, 4, 18, 3, GOLD);
        both(grid, 0, 17, 2, 4, 18, 3, GOLD);
        both(grid, 4, 2, 2, 6, 18, 5, GOLD);
        both(grid, 0, 18, 2, 6, 19, 5, GOLD);
        both(grid, 0, 19, 1, 7, ROUND, 6, GOLD);
        // What a globe stands on at its corners
        both(grid, 5, ROUND, 3, 7, ROUND + 1, 5, GOLD);
    }

    private static void rays(HallGrid grid)
    {
        grid.fill(-5, FOOT + ROUND, MID + 3, 5, FOOT + ROUND + 5, MID + 5, GOLD, (x, y, z) -> Math.hypot(x, y - FOOT - ROUND) < ROUND_R);
        for (var ray : RAYS)
            both(grid, ray[0], ROUND + ray[1], 3, ray[0] + 1, ROUND + ray[1] + 1, 4, GOLD);
    }

    private static void both(HallGrid grid, int x0, int y0, int z0, int x1, int y1, int z1, @Nullable HallStuff stuff)
    {
        grid.both(x0, FOOT + y0, MID + z0, x1, FOOT + y1, MID + z1, stuff);
    }
}
