package net.voxelindustry.voidheart.client.render.conquest.last;

import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.BRICK;
import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.CARVED;
import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.DARK;
import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.FLUTED;
import static net.voxelindustry.voidheart.client.render.conquest.last.HallStuff.PALE;

/**
 * The hall the last scene is seen in, in half blocks, as if somebody had built it of blocks, slabs and stairs: a colonnade under a ribbed vault that
 * runs along z to a wider, higher room with great windows right across its end, steps before them for the seat and a square opening in its ceiling.
 */
final class HallPlan
{
    static final int    NAVE = 12, SPRING = 34, NAVE_END = 98;
    static final int    ROOM_SIDE = 28, ROOM_TOP = 56;
    static final int    BACK = 134, GLASS = 136;
    /** Just within the wall the hall is come in by. */
    static final double COMES_IN = 0.9;
    /** The opening, half as wide as it is, and how the light falling through it leans toward the seat for each half block it falls. */
    static final int    OPENING_Z = 106, OPENING_R = 6;
    static final double LEANS = 0.34;
    static final int    DAIS_TOP = 4, SEAT_Z = 118;
    /** Middle across, half width, foot and where the arch springs of each window, the widest first, then from the middle out to one side. */
    static final int[][] WINDOWS = { { 0, 12, 6, 38 }, { 17, 3, 6, 36 }, { 24, 2, 6, 32 } };

    private static final int COLUMN_X = 15, COLUMN_FIRST = 5, COLUMN_EVERY = 14, COLUMN_LAST = 89;
    private static final int CAPITAL = 22, ARCHITRAVE = 28;
    private static final int BAND = 8;
    private static final int THICK = 2;

    private HallPlan()
    {
    }

    /** With the seat in it, a globe set in it for each world. */
    static HallGrid lay(int worlds)
    {
        var grid = new HallGrid(-ROOM_SIDE - THICK, -THICK, -THICK, ROOM_SIDE + THICK, ROOM_TOP + 2 * THICK, GLASS + THICK);
        floor(grid);
        aisles(grid);
        for (int z = COLUMN_FIRST; z <= COLUMN_LAST; z += COLUMN_EVERY)
            column(grid, z);
        entablature(grid);
        vault(grid);
        room(grid);
        for (var window : WINDOWS)
            window(grid, window);
        ceiling(grid);
        steps(grid);
        SeatPlan.set(grid, worlds);
        return grid;
    }

    private static void floor(HallGrid grid)
    {
        for (int x = 0; x < ROOM_SIDE; x += 2)
            for (int z = -2; z < GLASS; z += 2)
            {
                boolean along = x % 8 == 6, across = Math.floorMod(z, 8) == 0;
                grid.both(x, -THICK, z, x + 2, 0, z + 2, along && across ? CARVED : along || across ? PALE : DARK);
            }
    }

    private static void column(HallGrid grid, int z)
    {
        square(grid, z, 0, 1, DARK);
        round(grid, z, 4, 1, 2, PALE);
        round(grid, z, 3, 2, CAPITAL + 4, FLUTED);
        round(grid, z, 4, BAND - 1, BAND, DARK);
        square(grid, z, 3, BAND, BAND + 2, CARVED);
        round(grid, z, 4, BAND + 2, BAND + 3, DARK);
        round(grid, z, 4, CAPITAL - 1, CAPITAL, DARK);
        square(grid, z, 3, CAPITAL, CAPITAL + 2, CARVED);
        // Its scrolls, one under each corner of the slab it carries
        round(grid, z, 4, CAPITAL + 2, CAPITAL + 3, PALE);
        grid.both(COLUMN_X - 4, CAPITAL + 2, z - 4, COLUMN_X + 4, CAPITAL + 4, z + 4, CARVED, (x, y, at) -> Math.abs(x - COLUMN_X) > 2 && Math.abs(at - z) > 2);
        square(grid, z, CAPITAL + 4, CAPITAL + 5, DARK);
        square(grid, z, CAPITAL + 5, ARCHITRAVE, PALE);
    }

    private static void round(HallGrid grid, int atZ, int radius, int from, int to, HallStuff stuff)
    {
        grid.both(COLUMN_X - radius, from, atZ - radius, COLUMN_X + radius, to, atZ + radius, stuff, (x, y, z) -> Math.hypot(x - COLUMN_X, z - atZ) < radius);
    }

    private static void square(HallGrid grid, int atZ, int from, int to, HallStuff stuff)
    {
        square(grid, atZ, 4, from, to, stuff);
    }

    private static void square(HallGrid grid, int atZ, int half, int from, int to, HallStuff stuff)
    {
        grid.both(COLUMN_X - half, from, atZ - half, COLUMN_X + half, to, atZ + half, stuff);
    }

    private static void aisles(HallGrid grid)
    {
        grid.both(22, 0, -THICK, 26, ARCHITRAVE, NAVE_END, BRICK);
        for (int z = COLUMN_FIRST; z <= COLUMN_LAST; z += COLUMN_EVERY)
        {
            grid.both(21, 0, z - 1, 22, ARCHITRAVE, z + 1, FLUTED);
            grid.both(20, 0, z - 2, 22, 1, z + 2, DARK);
            // An empty niche between two of them
            int middle = z + COLUMN_EVERY / 2;
            grid.both(22, 4, middle - 2, 24, 18, middle + 2, null, (x, y, at) -> y < 17 || Math.abs(at - middle) < 1);
            grid.both(21, 3, middle - 2, 22, 4, middle + 2, PALE);
        }
    }

    private static void entablature(HallGrid grid)
    {
        // Over the columns, its last courses standing out over the nave, and the aisle's ceiling behind them
        grid.both(NAVE, ARCHITRAVE, -THICK, 26, SPRING + 2, NAVE_END, PALE);
        grid.both(NAVE, ARCHITRAVE + 2, -THICK, NAVE + 2, ARCHITRAVE + 4, NAVE_END, CARVED);
        grid.both(NAVE - 1, ARCHITRAVE + 4, -THICK, NAVE, SPRING, NAVE_END, PALE);
        grid.both(NAVE - 2, SPRING - 1, -THICK, NAVE - 1, SPRING, NAVE_END, PALE);
    }

    private static void vault(HallGrid grid)
    {
        grid.fill(-NAVE - 4, SPRING, -THICK, NAVE + 4, SPRING + NAVE + 4, NAVE_END, DARK, (x, y, z) -> within(x, y, NAVE + 4) && !within(x, y, NAVE + 1));
        grid.fill(-NAVE - 4, SPRING, -THICK, NAVE + 4, SPRING + NAVE + 4, NAVE_END, PALE, (x, y, z) ->
        {
            // A rib over each pair of columns and one between, and one along its top
            double off = Math.abs(Math.IEEEremainder(z - COLUMN_FIRST, COLUMN_EVERY));
            boolean rib = off < 2 || off > COLUMN_EVERY / 2.0 - 1 || Math.abs(x) < 2;
            return rib && !within(x, y, NAVE) && within(x, y, NAVE + 2);
        });
    }

    private static boolean within(double x, double y, double radius)
    {
        return Math.hypot(x, y - SPRING) < radius;
    }

    private static void room(HallGrid grid)
    {
        // The wall the colonnade comes out through, with an opening for it and for each aisle
        grid.fill(-ROOM_SIDE, 0, NAVE_END - 2, ROOM_SIDE, ROOM_TOP, NAVE_END, BRICK, (x, y, z) ->
        {
            double off = Math.abs(x);
            boolean nave = y < SPRING ? off < NAVE : within(x, y, NAVE);
            return !nave && !(off > 16 && off < 20 && y < CAPITAL);
        });
        pier(grid);
        grid.both(ROOM_SIDE, 0, NAVE_END - 2, ROOM_SIDE + THICK, ROOM_TOP, GLASS + THICK, BRICK);
        grid.box(-ROOM_SIDE, 0, BACK, ROOM_SIDE, ROOM_TOP, GLASS + THICK, BRICK);
        int under = ROOM_TOP - 4;
        for (int side : new int[] { 12, 20, 26 })
        {
            grid.both(side, 0, BACK - 1, side + 2, under, BACK, FLUTED);
            grid.both(side, 0, BACK - 2, side + 2, 2, BACK, PALE);
            grid.both(side, under - 2, BACK - 2, side + 2, under, BACK, CARVED);
        }
        for (int z = NAVE_END + 4; z < BACK; z += 8)
        {
            grid.both(ROOM_SIDE - 1, 0, z, ROOM_SIDE, under, z + 2, FLUTED);
            grid.both(ROOM_SIDE - 2, 0, z, ROOM_SIDE, 2, z + 2, PALE);
        }
        // Round all of it, under its ceiling
        course(grid, under, under + 2, 1, CARVED);
        course(grid, under + 2, under + 3, 1, PALE);
        course(grid, under + 3, ROOM_TOP, 2, PALE);
    }

    /** What the colonnade ends in, banded as its columns are. */
    private static void pier(HallGrid grid)
    {
        int from = NAVE_END - 4;
        grid.both(NAVE, 0, from, 16, ARCHITRAVE, NAVE_END, FLUTED);
        grid.both(NAVE, 0, from, 16, 1, NAVE_END, DARK);
        grid.both(NAVE, 1, from, 16, 3, NAVE_END, PALE);
        for (int band : new int[] { BAND, CAPITAL })
        {
            grid.both(NAVE, band - 1, from, 16, band + 3, NAVE_END, DARK);
            grid.both(NAVE, band, from, 16, band + 2, NAVE_END, CARVED);
        }
        grid.both(NAVE, CAPITAL + 4, from, 16, CAPITAL + 5, NAVE_END, DARK);
        grid.both(NAVE, CAPITAL + 5, from, 16, ARCHITRAVE, NAVE_END, PALE);
    }

    private static void course(HallGrid grid, int from, int to, int out, HallStuff stuff)
    {
        grid.both(ROOM_SIDE - out, from, NAVE_END, ROOM_SIDE, to, BACK, stuff);
        grid.box(-ROOM_SIDE, from, BACK - out, ROOM_SIDE, to, BACK, stuff);
    }

    private static void window(HallGrid grid, int[] window)
    {
        int at = window[0], half = window[1], foot = window[2], spring = window[3], top = spring + half;
        int from = Math.max(0, at - half);
        grid.both(from, foot, BACK, at + half, top, GLASS + THICK, null, (x, y, z) -> arched(x - at, y, half, spring));
        // Its arch stands out from the wall, as the sill under it does
        grid.both(Math.max(0, at - half - 1), spring, BACK - 1, at + half + 1, top + 1, BACK, PALE, (x, y, z) ->
                arched(x - at, y, half + 1, spring) && !arched(x - at, y, half, spring));
        grid.both(from, foot - 1, BACK - 2, at + half, foot, BACK, PALE);
        // Barred up to where its arch springs, the arch left clear for what is seen through it
        grid.both(from, foot, GLASS - 1, at + half, spring, GLASS, DARK, (x, y, z) ->
                half > 5 && x > 4 && x < 5 || Math.floorMod((int) Math.floor(y) - foot, 8) == 7);
    }

    private static boolean arched(double across, double y, double half, double spring)
    {
        return Math.abs(across) < half && (y <= spring || Math.hypot(across, y - spring) < half);
    }

    private static void ceiling(HallGrid grid)
    {
        grid.fill(-ROOM_SIDE - THICK, ROOM_TOP, NAVE_END - 2, ROOM_SIDE + THICK, ROOM_TOP + THICK, GLASS + THICK, PALE, (x, y, z) ->
        {
            double off = Math.abs(x), from = Math.max(off, Math.abs(z - OPENING_Z));
            boolean beam = Math.floor(off / 2) % 4 == 3 || Math.floorMod((int) Math.floor(z / 2), 4) == 0;
            return from > OPENING_R && (beam || from < OPENING_R + 2);
        });
        grid.fill(-ROOM_SIDE - THICK, ROOM_TOP + THICK, NAVE_END - 2, ROOM_SIDE + THICK, ROOM_TOP + 2 * THICK, GLASS + THICK, DARK, (x, y, z) ->
                Math.max(Math.abs(x), Math.abs(z - OPENING_Z)) > OPENING_R);
    }

    private static void steps(HallGrid grid)
    {
        for (int step = 0; step < DAIS_TOP; step++)
        {
            int out = DAIS_TOP - 1 - step;
            grid.box(-10 - out, step, 108 - out, 10 + out, step + 1, Math.min(BACK - 2, 126 + out), PALE);
        }
    }
}
