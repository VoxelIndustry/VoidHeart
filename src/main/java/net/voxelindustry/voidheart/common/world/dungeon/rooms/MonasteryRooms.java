package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.Collections;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Monasteries on the tops of stone pillars: each room is a terrace open to the wind with a whitewashed building on it under red tile, a church domed in
 * lead, a refectory, a gallery of cells, a scriptorium, a winch house, a terrace of bells and a lead-sheathed treasury. The terrace around a building
 * is where the wind blows and the ledges crumble; the plan stands each one on its own pillar. Under most buildings the monks cut rooms into the
 * pillar's rock, a crypt, a cellar, an archive or hermits' cells, reached by a flight down from inside.
 */
public final class MonasteryRooms
{
    public static final String KATHOLIKON = "katholikon";
    public static final String REFECTORY = "refectory";
    public static final String CELLS = "cells";
    public static final String WINCH_HOUSE = "winch_house";
    public static final String BELL_TERRACE = "bell_terrace";
    public static final String TREASURY = "treasury";
    public static final String SCRIPTORIUM = "scriptorium";

    /** The open ring of terrace left around a building. */
    public static final int TERRACE = 3;
    private static final int PARAPET_ONE_IN = 3;
    private static final int GARDEN_ONE_IN = 2;
    /** How deep an undercroft is cut under the terrace: all the canvas holds under a floor, which leaves three blocks clear over its own. */
    public static final int UNDERCROFT_DEPTH = RoomCanvas.BELOW;
    /** The flight down runs along a wall: a landing, four treads, then the building's floor. */
    private static final int FLIGHT_CELLS = 5;
    private static final int PIER_SPACING = 4;
    private static final int PIERS_FROM_SPAN = 8;

    /** What a rock-cut room under a building holds. */
    enum Undercroft
    {
        CRYPT,
        CELLAR,
        ARCHIVE,
        HERMITAGE
    }

    private MonasteryRooms()
    {
    }

    // Shared parts -----------------------------------------------------------------------------------------------------------------------------

    /**
     * A terrace of flagstones over the whole room, edged with pillar rock, open to the sky. A low parapet guards some of its sides, which shelters
     * what stands behind it from the wind.
     */
    static void terrace(RoomCanvas c)
    {
        c.open(FLOOR);
        for (int z = 0; z <= c.d; z++)
        {
            for (int x = 0; x <= c.w; x++)
            {
                if (x == 0 || z == 0 || x == c.w || z == c.d)
                    c.set(x, 0, z, FLOOR_TRIM);
            }
        }
        if (c.fragment)
            return;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (c.random.nextInt(PARAPET_ONE_IN) == 0)
                parapet(c, side);
        }
    }

    private static void parapet(RoomCanvas c, Direction side)
    {
        int length = side.getAxis() == Direction.Axis.X ? c.d : c.w;
        for (int along = 0; along <= length; along++)
        {
            int x = side == Direction.EAST ? c.w : side == Direction.WEST ? 0 : along;
            int z = side == Direction.SOUTH ? c.d : side == Direction.NORTH ? 0 : along;
            c.set(x, 1, z, along % 4 == 0 ? WALL_TRIM : FENCE);
        }
    }

    /**
     * A whitewashed house on a course of pillar rock, its small windows high in the wall, under a pitched roof of red tile that stops at the room's
     * ceiling. Its timber ceiling is left open where the roof leaves no room for one.
     */
    static void building(RoomCanvas c, int x0, int z0, int x1, int z1, int wallTop)
    {
        wallTop = Math.min(wallTop, c.h - 1);
        c.fill(x0 + 1, 1, z0 + 1, x1 - 1, wallTop, z1 - 1, AIR);
        for (int y = 1; y <= wallTop; y++)
        {
            var material = y == 1 ? WALL_TRIM : WALL;
            for (int x = x0; x <= x1; x++)
            {
                c.set(x, y, z0, material);
                c.set(x, y, z1, material);
            }
            for (int z = z0; z <= z1; z++)
            {
                c.set(x0, y, z, material);
                c.set(x1, y, z, material);
            }
        }
        int windowY = Math.min(wallTop - 1, 3);
        if (windowY >= 2)
        {
            for (int x = x0 + 2; x < x1 - 1; x += 3)
            {
                c.set(x, windowY, z0, WINDOW);
                c.set(x, windowY, z1, WINDOW);
            }
            for (int z = z0 + 2; z < z1 - 1; z += 3)
            {
                c.set(x0, windowY, z, WINDOW);
                c.set(x1, windowY, z, WINDOW);
            }
        }
        roof(c, x0, z0, x1, z1, wallTop + 1, x1 - x0 >= z1 - z0);
    }

    /**
     * Tile stairs climbing from both eaves to a slab ridge, overhanging the walls by one, gables filled with whitewash.
     */
    static void roof(RoomCanvas c, int x0, int z0, int x1, int z1, int bottom, boolean ridgeAlongX)
    {
        int low = (ridgeAlongX ? z0 : x0) - 1;
        int high = (ridgeAlongX ? z1 : x1) + 1;
        int from = (ridgeAlongX ? x0 : z0) - 1;
        int to = (ridgeAlongX ? x1 : z1) + 1;
        for (int step = 0; low + step <= high - step; step++)
        {
            int a = low + step;
            int b = high - step;
            int y = bottom + step;
            boolean last = y >= c.h || a + 1 >= b - 1;
            for (int along = from; along <= to; along++)
            {
                if (last)
                {
                    for (int across = a; across <= b; across++)
                        roofCell(c, ridgeAlongX, along, Math.min(y, c.h), across, ROOF_SLAB, Direction.DOWN);
                    continue;
                }
                roofCell(c, ridgeAlongX, along, y, a, ROOF_STAIRS, ridgeAlongX ? Direction.SOUTH : Direction.EAST);
                roofCell(c, ridgeAlongX, along, y, b, ROOF_STAIRS, ridgeAlongX ? Direction.NORTH : Direction.WEST);
                // The gable ends, between the slopes
                if (along == from + 1 || along == to - 1)
                {
                    for (int across = a + 1; across < b; across++)
                        roofCell(c, ridgeAlongX, along, y, across, WALL, Direction.UP);
                }
            }
            if (last)
                return;
        }
    }

    private static void roofCell(RoomCanvas c, boolean ridgeAlongX, int along, int y, int across, net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial material,
                                 Direction facing)
    {
        int x = ridgeAlongX ? along : across;
        int z = ridgeAlongX ? across : along;
        if (x < 0 || z < 0 || x > c.w || z > c.d || y > c.h)
            return;
        c.set(x, y, z, material, facing);
    }

    // Undercrofts ------------------------------------------------------------------------------------------------------------------------------

    /**
     * Cuts a room into the pillar's rock under a building, its walls the rock itself and its roof the building's floor, and lays a flight down to it
     * from inside the building once the doors' walkways are cut. Too small to hold the flight, the rock is left whole.
     */
    static void undercroft(RoomCanvas c, int x0, int z0, int x1, int z1, Undercroft kind)
    {
        if (c.fragment)
            return;
        x0 = Math.max(x0, 1);
        z0 = Math.max(z0, 1);
        x1 = Math.min(x1, c.w - 1);
        z1 = Math.min(z1, c.d - 1);
        int spanX = x1 - x0 - 1;
        int spanZ = z1 - z0 - 1;
        if (Math.max(spanX, spanZ) < FLIGHT_CELLS || Math.min(spanX, spanZ) < 3 || c.underTaken.test(x0, z0, x1, z1))
            return;

        int floor = -UNDERCROFT_DEPTH;
        for (int y = floor; y < 0; y++)
        {
            for (int z = z0; z <= z1; z++)
            {
                for (int x = x0; x <= x1; x++)
                {
                    boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                    c.set(x, y, z, wall ? ROCK : y == floor ? FLOOR : AIR);
                }
            }
        }
        // Rock left standing as piers under a wide roof
        if (Math.max(spanX, spanZ) >= PIERS_FROM_SPAN)
        {
            for (int z = z0 + PIER_SPACING; z <= z1 - PIER_SPACING; z += PIER_SPACING)
            {
                for (int x = x0 + PIER_SPACING; x <= x1 - PIER_SPACING; x += PIER_SPACING)
                    c.fill(x, floor + 1, z, x, -1, z, ROCK);
            }
        }

        switch (kind)
        {
            case CRYPT -> crypt(c, x0, z0, x1, z1);
            case CELLAR -> cellar(c, x0, z0, x1, z1);
            case ARCHIVE -> archive(c, x0, z0, x1, z1);
            case HERMITAGE -> hermitage(c, x0, z0, x1, z1);
        }

        int fx0 = x0, fz0 = z0, fx1 = x1, fz1 = z1;
        c.afterDoors(canvas -> flightDown(canvas, fx0, fz0, fx1, fz1));
    }

    /** Tombs cut along the long walls, icons over them and candles at their feet. */
    private static void crypt(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        int y = -UNDERCROFT_DEPTH + 1;
        boolean alongX = x1 - x0 >= z1 - z0;
        int length = alongX ? x1 - x0 : z1 - z0;
        for (int along = 2; along < length - 1; along += 3)
        {
            for (int side = 0; side < 2; side++)
            {
                int x = alongX ? x0 + along : side == 0 ? x0 + 1 : x1 - 1;
                int z = alongX ? (side == 0 ? z0 + 1 : z1 - 1) : z0 + along;
                c.set(x, y, z, SLAB, Direction.DOWN);
                int wx = alongX ? x : side == 0 ? x0 : x1;
                int wz = alongX ? (side == 0 ? z0 : z1) : z;
                var into = alongX ? (side == 0 ? Direction.SOUTH : Direction.NORTH) : side == 0 ? Direction.EAST : Direction.WEST;
                c.set(wx, y + 1, wz, ICON, into);
                c.set(x + (alongX ? 1 : 0) + into.getStepX(), y, z + (alongX ? 0 : 1) + into.getStepZ(), CANDLE);
            }
        }
    }

    /** Barrels and hay stacked against the walls, a lantern by the stair. */
    private static void cellar(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        int y = -UNDERCROFT_DEPTH + 1;
        for (int x = x0 + 1; x < x1; x++)
        {
            if (c.random.nextInt(3) != 0)
                c.set(x, y, z0 + 1, (x & 3) == 0 ? HAY : BARREL, Direction.UP);
            if (c.random.nextInt(3) != 0)
                c.set(x, y, z1 - 1, BARREL, Direction.UP);
        }
        c.set(x1 - 1, y, (z0 + z1) / 2, LANTERN);
        c.set(x0 + 1, y, (z0 + z1) / 2, LANTERN);
    }

    /** Shelves of the monastery's books along the walls, a reading desk in the middle. */
    private static void archive(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        int y = -UNDERCROFT_DEPTH + 1;
        for (int x = x0 + 1; x < x1; x++)
        {
            for (int z : new int[] { z0 + 1, z1 - 1 })
            {
                if ((x - x0) % 4 == 0)
                    c.set(x, y, z, CANDLE);
                else
                {
                    c.set(x, y, z, BOOKSHELF);
                    c.set(x, y + 1, z, BOOKSHELF);
                }
            }
        }
        c.set((x0 + x1) / 2, y, (z0 + z1) / 2, LECTERN, Direction.NORTH);
    }

    /** Hermits' cells cut into the rock off a passage: a plank cot and a candle in each. */
    private static void hermitage(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        int y = -UNDERCROFT_DEPTH + 1;
        boolean alongX = x1 - x0 >= z1 - z0;
        int length = alongX ? x1 - x0 : z1 - z0;
        int breadth = alongX ? z1 - z0 : x1 - x0;
        // Partitions reach two thirds of the way across, leaving the passage along the far wall
        int reach = Math.max(1, breadth * 2 / 3 - 1);
        for (int along = 3; along < length - 1; along += 3)
        {
            for (int across = 1; across <= reach; across++)
            {
                for (int up = y; up < 0; up++)
                    c.set(alongX ? x0 + along : x0 + across, up, alongX ? z0 + across : z0 + along, ROCK);
            }
            int cotAlong = along - 1;
            c.set(alongX ? x0 + cotAlong : x0 + 1, y, alongX ? z0 + 1 : z0 + cotAlong, PLANKS);
            c.set(alongX ? x0 + cotAlong - 1 : x0 + 1, y, alongX ? z0 + 1 : z0 + cotAlong - 1, CANDLE);
        }
    }

    /**
     * A flight from the undercroft's floor up to the building's along one of its walls, clear of the doors' walkways: a landing, four treads on
     * rock, the top one in the floor it leads onto, three blocks clear over each tread and a rail beside the open stairwell.
     */
    private static void flightDown(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        // Each lane: along x or not, the line it runs on, where its landing lies, which way it climbs, which way the room lies beside it
        var lanes = new ArrayList<int[]>();
        for (int side = 0; side < 2; side++)
        {
            int lineZ = side == 0 ? z0 + 1 : z1 - 1;
            int inwardZ = side == 0 ? 1 : -1;
            lanes.add(new int[] { 1, lineZ, x0 + 1, 1, inwardZ });
            lanes.add(new int[] { 1, lineZ, x1 - 1, -1, inwardZ });
            int lineX = side == 0 ? x0 + 1 : x1 - 1;
            int inwardX = side == 0 ? 1 : -1;
            lanes.add(new int[] { 0, lineX, z0 + 1, 1, inwardX });
            lanes.add(new int[] { 0, lineX, z1 - 1, -1, inwardX });
        }
        Collections.shuffle(lanes, new java.util.Random(c.random.nextLong()));
        for (var lane : lanes)
        {
            if (fitsFlight(c, lane, x0, z0, x1, z1))
            {
                layFlight(c, lane);
                return;
            }
        }
        // No way down clear of the walkways: the rock stays whole, so nothing is left sealed in it
        c.fill(x0, -UNDERCROFT_DEPTH, z0, x1, -1, z1, ROCK);
    }

    private static int laneX(int[] lane, int step)
    {
        return lane[0] == 1 ? lane[2] + lane[3] * step : lane[1];
    }

    private static int laneZ(int[] lane, int step)
    {
        return lane[0] == 1 ? lane[1] : lane[2] + lane[3] * step;
    }

    private static boolean fitsFlight(RoomCanvas c, int[] lane, int x0, int z0, int x1, int z1)
    {
        // The landing and every tread stand inside the undercroft, so the top one never cuts into the building's wall
        for (int step = 0; step < FLIGHT_CELLS; step++)
        {
            int x = laneX(lane, step);
            int z = laneZ(lane, step);
            if (x <= x0 || x >= x1 || z <= z0 || z >= z1)
                return false;
        }
        // Nothing a walkway needs is cut away, from the treads' headroom to the floor at the top
        for (int step = 1; step <= FLIGHT_CELLS; step++)
        {
            int x = laneX(lane, step);
            int z = laneZ(lane, step);
            if (x < 0 || z < 0 || x > c.w || z > c.d)
                return false;
            for (int y = 0; y <= RoomCanvas.WALKWAY_HEIGHT; y++)
            {
                if (step < FLIGHT_CELLS && (c.isWalkway(x, y, z) || c.isKept(x, y, z)))
                    return false;
            }
        }
        int topX = laneX(lane, FLIGHT_CELLS);
        int topZ = laneZ(lane, FLIGHT_CELLS);
        var top = c.get(topX, 0, topZ);
        return top.isCube() && !top.isOpen() && c.get(topX, 1, topZ).isPassable() && c.get(topX, 2, topZ).isPassable();
    }

    private static void layFlight(RoomCanvas c, int[] lane)
    {
        int floor = -UNDERCROFT_DEPTH;
        // Stairs and a room cut under the floor would come apart if warped
        c.rigid = true;
        var heading = lane[0] == 1 ? (lane[3] > 0 ? Direction.EAST : Direction.WEST) : lane[3] > 0 ? Direction.SOUTH : Direction.NORTH;
        // The landing, cleared of whatever the room left there
        for (int y = floor + 1; y < 0; y++)
            clearAndKeep(c, laneX(lane, 0), y, laneZ(lane, 0));
        c.keep(laneX(lane, 0), floor, laneZ(lane, 0));
        for (int tread = 0; tread < FLIGHT_CELLS - 1; tread++)
        {
            int x = laneX(lane, tread + 1);
            int z = laneZ(lane, tread + 1);
            int y = floor + 1 + tread;
            // Solid rock under each tread
            for (int under = floor + 1; under < y; under++)
            {
                c.set(x, under, z, ROCK);
                c.keep(x, under, z);
            }
            c.set(x, y, z, STAIRS, heading);
            c.keep(x, y, z);
            for (int up = y + 1; up <= y + 3; up++)
                clearAndKeep(c, x, up, z);
        }
        int topX = laneX(lane, FLIGHT_CELLS);
        int topZ = laneZ(lane, FLIGHT_CELLS);
        for (int y = 0; y <= 2; y++)
            c.keep(topX, y, topZ);

        // A rail along the room's side of the open stairwell, and across its far end
        int[] inward = lane[0] == 1 ? new int[] { 0, lane[4] } : new int[] { lane[4], 0 };
        for (int step = 0; step < FLIGHT_CELLS - 1; step++)
        {
            int x = laneX(lane, step) + inward[0];
            int z = laneZ(lane, step) + inward[1];
            rail(c, x, z);
        }
        rail(c, laneX(lane, 0), laneZ(lane, 0));
    }

    private static void rail(RoomCanvas c, int x, int z)
    {
        if (x < 0 || z < 0 || x > c.w || z > c.d)
            return;
        // The floor beside the stairwell is kept, so no ledge hazard takes it for a terrace's edge
        c.keep(x, 0, z);
        if (c.get(x, 1, z).isOpen() && !c.isWalkway(x, 1, z))
        {
            c.set(x, 1, z, WOOD_FENCE);
            c.keep(x, 1, z);
        }
    }

    private static void clearAndKeep(RoomCanvas c, int x, int y, int z)
    {
        if (!c.get(x, y, z).isPassable() || c.get(x, y, z) == CANDLE || c.get(x, y, z) == LANTERN)
            c.set(x, y, z, AIR);
        c.keep(x, y, z);
    }

    /**
     * Icons on the inside of a wall, facing into the room, at eye height.
     */
    private static void icons(RoomCanvas c, int x0, int z0, int x1, int z1, int y)
    {
        for (int x = x0 + 2; x < x1 - 1; x += 2)
        {
            c.set(x, y, z0, ICON, Direction.SOUTH);
            c.set(x, y, z1, ICON, Direction.NORTH);
        }
    }

    private static void garden(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        if (x1 < x0 || z1 < z0)
            return;
        for (int z = z0; z <= z1; z++)
        {
            for (int x = x0; x <= x1; x++)
            {
                c.set(x, 0, z, SOIL);
                if (c.random.nextInt(3) == 0)
                    c.set(x, 1, z, PLANT);
            }
        }
    }

    private static void maybeGarden(RoomCanvas c, int x0, int z0)
    {
        if (c.fragment || c.random.nextInt(GARDEN_ONE_IN) != 0)
            return;
        int size = 1 + c.random.nextInt(2);
        garden(c, x0, z0, x0 + size, z0 + size);
    }

    // Rooms ------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The main church atop the tallest pillar: a cross of whitewashed arms under red tile around a drum that carries a dome of lead, an icon screen
     * across its far arm, and candles before it.
     */
    public static void katholikon(RoomCanvas c)
    {
        terrace(c);
        int cx = c.w / 2;
        int cz = c.d / 2;
        int arm = Math.max(3, Math.min(c.w, c.d) / 2 - TERRACE - 1);
        int half = Math.max(2, arm / 2);
        int wallTop = Math.min(c.h - 3, 5);

        building(c, cx - arm, cz - half, cx + arm, cz + half, wallTop);
        building(c, cx - half, cz - arm, cx + half, cz + arm, wallTop);
        // The crossing is open between the arms, under the drum
        c.fill(cx - half + 1, 1, cz - half + 1, cx + half - 1, c.h - 1, cz + half - 1, AIR);

        int drumTop = Math.min(c.h - 3, wallTop + 3);
        for (int y = wallTop + 1; y <= drumTop; y++)
        {
            for (int dz = -half; dz <= half; dz++)
            {
                for (int dx = -half; dx <= half; dx++)
                {
                    boolean rim = Math.abs(dx) == half || Math.abs(dz) == half;
                    if (!rim)
                        continue;
                    boolean window = y == drumTop - 1 && (dx == 0 || dz == 0);
                    c.set(cx + dx, y, cz + dz, window ? WINDOW : WALL);
                }
            }
        }
        dome(c, cx, cz, drumTop + 1, half);

        // An icon screen across the east arm, a gap in its middle
        int screen = cx + arm - 2;
        for (int z = cz - half + 1; z <= cz + half - 1; z++)
        {
            for (int y = 1; y <= Math.min(wallTop, 4); y++)
            {
                boolean gap = Math.abs(z - cz) <= 1 && y <= 3;
                c.set(screen, y, z, gap ? AIR : y == 1 ? WALL_TRIM : ICON, Direction.WEST);
            }
        }
        for (int z = cz - half + 1; z <= cz + half - 1; z += 2)
            c.set(screen - 1, 1, z, CANDLE);
        c.set(cx + arm - 1, 1, cz, LECTERN, Direction.WEST);
        icons(c, cx - arm, cz - half, screen - 1, cz + half, 3);

        if (c.h - 1 > drumTop)
            c.hangingLantern(cx, cz, Math.max(2, (c.h - wallTop) / 2));
        else
            c.set(cx, 2, cz, LANTERN);
        undercroft(c, cx - arm, cz - half, cx + arm, cz + half, Undercroft.CRYPT);
        maybeGarden(c, 1, 1);
    }

    private static void dome(RoomCanvas c, int cx, int cz, int baseY, int radius)
    {
        int top = Math.min(radius, c.h - baseY);
        if (top < 1)
            return;
        double outer = radius + 0.5;
        double inner = radius - 0.6;
        for (int dy = 0; dy <= top; dy++)
        {
            for (int dz = -radius; dz <= radius; dz++)
            {
                for (int dx = -radius; dx <= radius; dx++)
                {
                    double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    int x = cx + dx;
                    int z = cz + dz;
                    if (x < 0 || z < 0 || x > c.w || z > c.d)
                        continue;
                    if (distance <= inner)
                        c.set(x, baseY + dy, z, AIR);
                    else if (distance <= outer)
                        c.set(x, baseY + dy, z, METAL_BLOCK);
                }
            }
        }
    }

    /**
     * A long hall where the monks ate in silence: stone tables down its length, frescoed walls, a reader's lectern at the far end.
     */
    public static void refectory(RoomCanvas c)
    {
        terrace(c);
        int x0 = c.alongX ? TERRACE - 1 : TERRACE;
        int z0 = c.alongX ? TERRACE : TERRACE - 1;
        int x1 = c.w - x0;
        int z1 = c.d - z0;
        if (x1 - x0 < 4 || z1 - z0 < 4)
        {
            x0 = 1;
            z0 = 1;
            x1 = c.w - 1;
            z1 = c.d - 1;
        }
        int wallTop = Math.min(c.h - 3, 4);
        building(c, x0, z0, x1, z1, wallTop);

        int length = c.alongX ? x1 - x0 : z1 - z0;
        int mid = c.alongX ? (z0 + z1) / 2 : (x0 + x1) / 2;
        int start = (c.alongX ? x0 : z0) + 2;
        for (int u = start; u < start + length - 4; u++)
        {
            c.setUV(u, 1, mid, SLAB, Direction.DOWN, true);
            c.setUV(u, 1, mid - 1, STAIRS, c.side());
            c.setUV(u, 1, mid + 1, STAIRS, c.side().getOpposite());
        }
        c.setUV(start + length - 3, 1, mid, LECTERN, c.back());
        for (int u = start; u < start + length - 4; u += 3)
            c.setUV(u, 2, mid, CANDLE);
        if (c.alongX)
            icons(c, x0, z0, x1, z1, 3);
        undercroft(c, x0, z0, x1, z1, Undercroft.CELLAR);
        maybeGarden(c, 1, 1);
    }

    /**
     * A row of monks' cells, each a narrow room with a cot and a candle, off a timber gallery along the building's front.
     */
    public static void cells(RoomCanvas c)
    {
        terrace(c);
        int length = c.length();
        int breadth = c.breadth();
        int back = Math.max(4, breadth - TERRACE);
        int front = Math.max(2, back - 4);
        int wallTop = Math.min(c.h - 3, 4);
        if (length < 6)
            return;

        for (int y = 1; y <= wallTop; y++)
        {
            for (int u = 1; u < length; u++)
            {
                c.setUV(u, y, back, y == 1 ? WALL_TRIM : WALL);
                c.setUV(u, y, front, u % 3 == 2 ? (y <= 2 ? AIR : WALL) : y == 1 ? WALL_TRIM : WALL);
            }
            for (int v = front; v <= back; v++)
            {
                c.setUV(1, y, v, WALL);
                c.setUV(length - 1, y, v, WALL);
            }
        }
        // Partitions between the cells, each with its cot and candle
        for (int u = 1; u < length; u += 3)
        {
            for (int y = 1; y <= wallTop; y++)
            {
                for (int v = front + 1; v < back; v++)
                    c.setUV(u, y, v, WALL);
            }
            if (u + 2 < length)
            {
                c.setUV(u + 1, 1, back - 1, PLANKS);
                c.setUV(u + 2, 1, back - 1, CANDLE);
            }
        }
        for (int u = 1; u < length; u++)
        {
            for (int v = front; v <= back; v++)
                c.setUV(u, wallTop + 1, v, ROOF_SLAB);
        }
        // The gallery: a timber walk with a rail before the doors, roofed by the eaves
        for (int u = 1; u < length; u++)
        {
            c.setUV(u, 0, front - 1, PLANKS);
            if (front - 2 >= 0)
                c.setUV(u, 1, front - 2, u % 4 == 1 ? COLUMN : WOOD_FENCE, Direction.UP);
            c.setUV(u, wallTop + 1, front - 1, ROOF_SLAB);
        }
        if (c.alongX)
            undercroft(c, 1, front, length - 1, back, Undercroft.HERMITAGE);
        else
            undercroft(c, front, 1, back, length - 1, Undercroft.HERMITAGE);
    }

    /**
     * A small house hung over the drop, its great windlass and net that once hauled up everything the monastery ate.
     */
    public static void winchHouse(RoomCanvas c)
    {
        terrace(c);
        int length = c.length();
        int breadth = c.breadth();
        int wallTop = Math.min(c.h - 3, 4);
        int u0 = 1;
        int u1 = Math.max(u0 + 4, length / 2 + 1);
        int v0 = 1;
        int v1 = Math.max(v0 + 4, breadth - TERRACE);
        if (c.alongX)
            building(c, u0, v0, u1, v1, wallTop);
        else
            building(c, v0, u0, v1, u1, wallTop);

        // The windlass: a timber drum on two posts, chain running out of the open end
        int mid = (v0 + v1) / 2;
        int drumY = Math.min(2, wallTop - 1);
        for (int v = v0 + 1; v < v1; v++)
            c.setUV(u1 - 2, drumY, v, LOG, c.side());
        c.setUV(u1 - 2, 1, v0 + 1, COLUMN, Direction.UP);
        c.setUV(u1 - 2, 1, v1 - 1, COLUMN, Direction.UP);
        for (int y = 1; y <= Math.min(3, wallTop); y++)
            c.setUV(u1, y, mid, AIR);
        c.setUV(u1, 1, mid - 1, BARREL, Direction.UP);
        c.setUV(u1 - 1, 1, mid + 1, HAY);
        c.setUV(u1 - 3, 1, mid, LANTERN);
        if (c.alongX)
            undercroft(c, u0, v0, u1, v1, Undercroft.CELLAR);
        else
            undercroft(c, v0, u0, v1, u1, Undercroft.CELLAR);
    }

    /**
     * The scriptorium: a tall whitewashed hall filling most of its terrace, shelves of books up its long walls under the windows, copyists' desks
     * down its middle with candles beside them, and the archive cut into the rock under it.
     */
    public static void scriptorium(RoomCanvas c)
    {
        terrace(c);
        int inset = TERRACE - 1;
        int x0 = inset;
        int z0 = inset;
        int x1 = c.w - inset;
        int z1 = c.d - inset;
        if (x1 - x0 < 6 || z1 - z0 < 5)
        {
            x0 = 1;
            z0 = 1;
            x1 = c.w - 1;
            z1 = c.d - 1;
        }
        int wallTop = Math.min(c.h - 3, 6);
        building(c, x0, z0, x1, z1, wallTop);

        boolean alongX = x1 - x0 >= z1 - z0;
        int length = alongX ? x1 - x0 : z1 - z0;
        for (int along = 1; along < length; along++)
        {
            // A bay left open every third, where a reader stands at the shelves
            if (along % 3 == 0)
                continue;
            for (int side = 0; side < 2; side++)
            {
                int x = alongX ? x0 + along : side == 0 ? x0 + 1 : x1 - 1;
                int z = alongX ? (side == 0 ? z0 + 1 : z1 - 1) : z0 + along;
                for (int y = 1; y <= Math.min(2, wallTop - 2); y++)
                    c.set(x, y, z, BOOKSHELF);
            }
        }
        int midX = (x0 + x1) / 2;
        int midZ = (z0 + z1) / 2;
        for (int along = 3; along < length - 2; along += 4)
        {
            int x = alongX ? x0 + along : midX;
            int z = alongX ? midZ : z0 + along;
            c.set(x, 1, z, LECTERN, alongX ? Direction.EAST : Direction.SOUTH);
            c.set(alongX ? x + 1 : x, 1, alongX ? z : z + 1, CANDLE);
        }
        c.set(x0 + 1, 1, z0 + 1, LANTERN);
        c.set(x1 - 1, 1, z1 - 1, LANTERN);
        if (alongX)
            icons(c, x0, z0, x1, z1, Math.min(4, wallTop - 1));
        undercroft(c, x0, z0, x1, z1, Undercroft.ARCHIVE);
    }

    /**
     * An open terrace of bells hung in timber frames, where the monastery rang its hours across the drop.
     */
    public static void bellTerrace(RoomCanvas c)
    {
        terrace(c);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        for (int u = 3; u < length - 2; u += 5)
            bellFrame(c, u, mid);
        if (!c.fragment)
            c.setUV(length / 2, 1, 1, LANTERN);
    }

    /**
     * Two posts and a beam across them, a bell hanging under the beam's middle. A beam's middle is where a terrace's wind may be kept.
     */
    static void bellFrame(RoomCanvas c, int u, int v)
    {
        if (c.h < 5)
            return;
        for (int y = 1; y <= 2; y++)
        {
            c.setUV(u, y, v - 1, WOOD_FENCE);
            c.setUV(u, y, v + 1, WOOD_FENCE);
        }
        c.setUV(u, 3, v - 1, FRAME, c.side());
        c.setUV(u, 3, v, FRAME, c.side());
        c.setUV(u, 3, v + 1, FRAME, c.side());
        c.setUV(u, 2, v, BELL, c.forward());
    }

    /**
     * A strongroom with lead-sheathed walls and a single door, where the monastery kept its relics.
     */
    public static void treasury(RoomCanvas c)
    {
        c.shell(METAL_CUT, FLOOR, METAL_BLOCK);
        Architecture.gridFloor(c, 0);
        int mid = c.breadth() / 2;
        for (int u = 2; u < c.length() - 1; u += 2)
        {
            c.setUV(u, 1, 1, ICON, c.side());
            c.setUV(u, 1, c.breadth() - 1, BARREL, Direction.UP);
        }
        c.setUV(c.length() - 2, 1, mid, CHEST, c.back());
        c.setUV(c.length() / 2, 2, mid, CANDLE);
        if (c.h >= 5)
            c.setUV(c.length() / 2, c.h - 1, mid, LANTERN, Direction.DOWN, true);
    }
}
