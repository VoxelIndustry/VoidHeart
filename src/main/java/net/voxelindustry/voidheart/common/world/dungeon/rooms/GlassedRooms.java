package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * A Persian city the void burned to glass in one flash: domes, iwans and minarets in sun sandstone and glazed tile, streets run to glass, and on the
 * walls the shadows of the people it caught. Dunes, sinking sand and sandfalls come afterwards, in GlassedDunes, once the void has mangled the rooms.
 */
public final class GlassedRooms
{
    public static final String MOSQUE = "mosque";
    public static final String BAZAAR = "bazaar";
    public static final String WALLED_GARDEN = "walled_garden";
    public static final String BATHHOUSE = "bathhouse";
    public static final String CARAVANSERAI = "caravanserai";
    public static final String WIND_TOWER = "wind_tower";
    public static final String TREASURY = "treasury";

    /** One tile in this many on a dome came out of the flash crazed. */
    private static final int CRAZED_ONE_IN = 5;
    private static final int TILE_BAND_SPACING = 4;
    private static final int ARCADE_SPACING = 4;
    /** One stretch of wall in this many along a bazaar holds a shadow of the crowd. */
    private static final int CROWD_ONE_IN = 3;

    private GlassedRooms()
    {
    }

    private static DungeonMaterial tile(RoomCanvas c)
    {
        return c.random.nextInt(CRAZED_ONE_IN) == 0 ? TILE_CRAZED : TILE;
    }

    /**
     * A hollow half sphere of glazed tile standing on {@code baseY}, its inside left open, crowned with a gold finial.
     */
    static void dome(RoomCanvas c, int cx, int cz, int baseY, int radius)
    {
        int top = Math.min(radius, c.h - 2 - baseY);
        if (top < 2)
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
                    int x = cx + dx, y = baseY + dy, z = cz + dz;
                    if (x < 0 || z < 0 || x > c.w || z > c.d)
                        continue;
                    if (distance <= inner)
                        c.set(x, y, z, AIR);
                    else if (distance <= outer)
                        c.set(x, y, z, tile(c));
                }
            }
        }
        c.set(cx, baseY + top + 1, cz, METAL_WALL);
    }

    /**
     * A tall pointed arch cut into a wall across the room at {@code u}, centred on {@code v}, framed by a raised tile portal reaching above the wall:
     * an iwan.
     */
    static void iwan(RoomCanvas c, int u, int v, int halfWidth, int archTop)
    {
        int portalTop = Math.min(c.h - 1, archTop + 2);
        for (int y = 1; y <= portalTop; y++)
        {
            for (int offset = -halfWidth - 1; offset <= halfWidth + 1; offset++)
                c.setUV(u, y, v + offset, y == portalTop ? WALL_TRIM : TILE);
        }
        for (int y = 1; y <= archTop; y++)
        {
            int half = y >= archTop - halfWidth ? Math.max(0, halfWidth - (y - (archTop - halfWidth))) : halfWidth;
            for (int offset = -half; offset <= half; offset++)
                c.setUV(u, y, v + offset, AIR);
        }
    }

    /**
     * A square shaft of sandstone banded with tile, with a balcony near its top and a finial.
     */
    static void minaret(RoomCanvas c, int x, int z, int top)
    {
        if (top < 6)
            return;
        for (int y = 1; y <= top; y++)
        {
            var material = y % TILE_BAND_SPACING == 0 ? TILE : WALL;
            c.fill(x - 1, y, z - 1, x + 1, y, z + 1, material);
        }
        int balcony = top - 3;
        for (int dz = -2; dz <= 2; dz++)
        {
            for (int dx = -2; dx <= 2; dx++)
            {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2)
                    c.set(x + dx, balcony, z + dz, SLAB);
            }
        }
        c.set(x, top + 1, z, METAL_WALL);
    }

    /**
     * Someone the flash caught before a wall: two blocks of shadow on the wall's face toward the room.
     */
    static void shadow(RoomCanvas c, int x, int y, int z, Direction towardRoom)
    {
        c.set(x, y, z, SHADOW, towardRoom, false);
        c.set(x, y + 1, z, SHADOW, towardRoom, true);
    }

    private static void shadowUV(RoomCanvas c, int u, int y, int v, Direction towardRoom)
    {
        if (c.alongX)
            shadow(c, u, y, v, towardRoom);
        else
            shadow(c, v, y, u, towardRoom);
    }

    private static void glassTree(RoomCanvas c, int x, int z, int height)
    {
        RoomShapes.column(c, x, z, 1, height, LOG);
        for (int dy = -1; dy <= 1; dy++)
            RoomShapes.disc(c, x, height + dy, z, dy == 0 ? 2 : 1, LEAVES);
        c.set(x, height + 2, z, LEAVES);
    }

    /**
     * A street become a vaulted arcade of stalls, lamps down its glass aisle and the crowd still on its walls.
     */
    static void bazaar(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        int top = Math.max(4, Math.min(c.h - 2, 6));
        c.fillUV(1, 0, mid - 1, length - 1, 0, mid + 1, GLASS_FLOOR);
        Architecture.ribs(c, c.h - 1, ARCADE_SPACING);

        for (int u = 2; u < length - 1; u += ARCADE_SPACING)
        {
            for (int v : new int[] { 3, breadth - 3 })
            {
                if (v <= 1 || v >= breadth - 1)
                    continue;
                RoomShapes.columnUV(c, u, v, 1, top - 1, COLUMN);
                c.setUV(u, top, v, TILE);
            }
            // A stall between each pair of columns, its counter and awning against the wall
            for (int v : new int[] { 1, breadth - 1 })
            {
                var towardRoom = v == 1 ? c.side() : c.side().getOpposite();
                c.setUV(u + 1, 1, v, WALL_TRIM);
                c.setUV(u + 2, 1, v, c.random.nextBoolean() ? BARREL : SLAB);
                c.setUV(u + 1, 3, v, SLAB, Direction.DOWN, true);
                c.setUV(u + 2, 3, v, SLAB, Direction.DOWN, true);
                // Never on the end wall, where it would face into the side wall
                if (c.random.nextInt(CROWD_ONE_IN) == 0 && u + 3 < length)
                    shadowUV(c, u + 3, 1, v == 1 ? 0 : breadth, towardRoom);
            }
        }
        for (int u = 4; u < length - 2; u += 8)
        {
            if (c.alongX)
                c.hangingLantern(u, mid, Math.max(1, c.h / 3));
            else
                c.hangingLantern(mid, u, Math.max(1, c.h / 3));
        }
    }

    /**
     * The quarter's landmark: a glass court before a domed prayer hall, the hall's iwan facing the court and a minaret at the court's far corner.
     */
    static void mosque(RoomCanvas c)
    {
        c.open(FLOOR);
        int length = c.length();
        int breadth = c.breadth();
        int hallDepth = Math.max(8, Math.min(length / 2, breadth - 2));
        int hallStart = length - hallDepth;
        int wallTop = Math.max(5, Math.min(8, c.h / 3));

        // The court, run to glass, with tile lines dividing it
        for (int u = 0; u < hallStart; u++)
        {
            for (int v = 0; v <= breadth; v++)
                c.setUV(u, 0, v, u % 4 == 0 || v % 4 == 0 ? FLOOR_TRIM : GLASS_FLOOR);
        }

        // The prayer hall
        for (int y = 1; y <= wallTop; y++)
        {
            c.fillUV(hallStart, y, 0, length, y, 0, WALL);
            c.fillUV(hallStart, y, breadth, length, y, breadth, WALL);
            c.fillUV(hallStart, y, 0, hallStart, y, breadth, WALL);
            c.fillUV(length, y, 0, length, y, breadth, WALL);
        }
        c.fillUV(hallStart, wallTop + 1, 0, length, wallTop + 1, breadth, CEILING);
        c.fillUV(hallStart + 1, 0, 1, length - 1, 0, breadth - 1, FLOOR_TRIM);
        c.fillUV(hallStart + 2, 1, breadth / 2 - 1, length - 2, 1, breadth / 2 + 1, RUNNER);
        c.setUV(length - 1, 1, breadth / 2, METAL_CUT);
        c.setUV(length - 1, 2, breadth / 2, CANDLE);

        int radius = Math.min(hallDepth, breadth) / 2 - 1;
        int domeU = hallStart + hallDepth / 2;
        int domeV = breadth / 2;
        int cx = c.alongX ? domeU : domeV;
        int cz = c.alongX ? domeV : domeU;
        // The dome opens into the hall under it
        for (int dz = -radius + 1; dz <= radius - 1; dz++)
        {
            for (int dx = -radius + 1; dx <= radius - 1; dx++)
            {
                if (dx * dx + dz * dz < (radius - 1) * (radius - 1))
                    c.set(cx + dx, wallTop + 1, cz + dz, AIR);
            }
        }
        dome(c, cx, cz, wallTop + 1, radius);
        c.hangingLantern(cx, cz, Math.max(2, c.h - wallTop - 2));

        iwan(c, hallStart, breadth / 2, 2, wallTop);
        int minaretU = 2;
        int minaretV = breadth - 2;
        if (c.alongX)
            minaret(c, minaretU, minaretV, c.h - 3);
        else
            minaret(c, minaretV, minaretU, c.h - 3);
    }

    /**
     * A garden behind its walls, quartered by paths around a dry pool, its trees fused to glass.
     */
    static void walledGarden(RoomCanvas c)
    {
        c.open(FLOOR);
        int wallTop = Math.min(c.h - 1, 4);
        for (int y = 1; y <= wallTop; y++)
        {
            var material = y == wallTop ? TILE : WALL;
            c.fill(0, y, 0, c.w, y, 0, material);
            c.fill(0, y, c.d, c.w, y, c.d, material);
            c.fill(0, y, 0, 0, y, c.d, material);
            c.fill(c.w, y, 0, c.w, y, c.d, material);
        }

        int mx = c.w / 2;
        int mz = c.d / 2;
        c.fill(1, 0, mz - 1, c.w - 1, 0, mz + 1, FLOOR_TRIM);
        c.fill(mx - 1, 0, 1, mx + 1, 0, c.d - 1, FLOOR_TRIM);
        int half = Math.max(1, Math.min(c.w, c.d) / 6);
        c.pool(mx - half, mz - half, mx + half, mz + half, 1);

        int treeHeight = Math.min(c.h - 3, 4);
        for (int qx : new int[] { mx / 2, mx + (c.w - mx) / 2 })
        {
            for (int qz : new int[] { mz / 2, mz + (c.d - mz) / 2 })
            {
                if (treeHeight >= 3 && Math.abs(qx - mx) > half + 2 && Math.abs(qz - mz) > half + 2)
                    glassTree(c, qx, qz, treeHeight);
                c.set(qx + 1, 1, qz - 2, PLANT);
            }
        }
    }

    /**
     * A bath house whose floor the flash turned mostly to brittle glass over a sand cellar, around dry basins, lit through glass skylights.
     */
    static void bathhouse(RoomCanvas c)
    {
        Architecture.walls(c);
        for (int z = 2; z <= c.d - 2; z++)
        {
            for (int x = 2; x <= c.w - 2; x++)
            {
                c.set(x, 0, z, BRITTLE_GLASS);
                c.set(x, -1, z, SAND);
                c.set(x, -2, z, ROCK);
            }
        }
        int basin = Math.max(1, Math.min(c.w, c.d) / 8);
        c.pool(2, 2, 2 + basin, 2 + basin, 2);
        c.pool(c.w - 2 - basin, c.d - 2 - basin, c.w - 2, c.d - 2, 2);

        for (int z = 2; z < c.d - 1; z += 3)
        {
            for (int x = 2; x < c.w - 1; x += 3)
                c.set(x, c.h, z, (x + z) % 2 == 0 ? WINDOW : TILE);
        }
        for (int u = 3; u < c.length() - 2; u += 4)
        {
            c.setUV(u, 1, 1, CANDLE);
            c.setUV(u, 1, c.breadth() - 1, CANDLE);
        }
    }

    /**
     * A caravan court with two storeys of galleries on every side, half of it under a dune.
     */
    static void caravanserai(RoomCanvas c)
    {
        c.open(FLOOR);
        int wallTop = Math.min(c.h - 1, 9);
        // Clear of a walkway's headroom, which would cut through anything lower
        int gallery = wallTop >= 7 ? RoomCanvas.WALKWAY_HEIGHT + 1 : 0;
        for (int y = 1; y <= wallTop; y++)
        {
            var material = y == wallTop ? TILE : WALL;
            c.fill(0, y, 0, c.w, y, 0, material);
            c.fill(0, y, c.d, c.w, y, c.d, material);
            c.fill(0, y, 0, 0, y, c.d, material);
            c.fill(c.w, y, 0, c.w, y, c.d, material);
        }
        // The upper gallery runs three blocks deep around the court on columns
        if (gallery > 0)
        {
            for (int z = 0; z <= c.d; z++)
            {
                for (int x = 0; x <= c.w; x++)
                {
                    boolean band = x <= 3 || z <= 3 || x >= c.w - 3 || z >= c.d - 3;
                    if (band)
                        c.set(x, gallery, z, FLOOR);
                    boolean front = band && (x == 3 || z == 3 || x == c.w - 3 || z == c.d - 3);
                    if (front && (x + z) % 3 == 0)
                        RoomShapes.column(c, x, z, 1, gallery - 1, COLUMN);
                    else if (front)
                        c.set(x, gallery + 1, z, FENCE);
                }
            }
        }

        // The dune, deepest against the far wall
        for (int z = 1; z < c.d; z++)
        {
            for (int x = c.w / 2; x < c.w; x++)
            {
                int depth = Math.min(RoomCanvas.WALKWAY_HEIGHT, (x - c.w / 2) / 3 + (int) (Math.sin(z * 0.4) + 1));
                for (int y = 1; y <= depth; y++)
                {
                    if (c.get(x, y, z).isOpen())
                        c.set(x, y, z, SAND);
                }
            }
        }
    }

    /**
     * A windcatcher over the quarter: a tall tower open near its top on every side, over a cool basin.
     */
    static void windTower(RoomCanvas c)
    {
        Architecture.walls(c);
        int mx = c.w / 2;
        int mz = c.d / 2;
        int vents = c.h - 3;
        for (int u = 2; u < c.length() - 1; u += 3)
        {
            RoomShapes.lancet(c, u, 0, vents - 3, vents, 0, AIR);
            RoomShapes.lancet(c, u, c.breadth(), vents - 3, vents, 0, AIR);
        }
        for (int y = TILE_BAND_SPACING; y < c.h; y += TILE_BAND_SPACING)
        {
            c.fill(0, y, 0, c.w, y, 0, TILE);
            c.fill(0, y, c.d, c.w, y, c.d, TILE);
            c.fill(0, y, 0, 0, y, c.d, TILE);
            c.fill(c.w, y, 0, c.w, y, c.d, TILE);
        }
        c.pool(mx - 1, mz - 1, mx + 1, mz + 1, 1);
        c.hangingLantern(mx, mz, c.h / 2);
    }

    /**
     * Where the city kept its gold, behind screens of Ravenous Gold lattice, with its chests still in place.
     */
    static void treasury(RoomCanvas c)
    {
        Architecture.monument(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
                c.setUV(u, 0, v, (u + v) % 2 == 0 ? FLOOR_TRIM : TILE);
        }
        for (int u = 2; u < length - 1; u++)
        {
            for (int y = 1; y <= 3; y++)
            {
                var screen = (u + y) % 2 == 0 ? METAL_WALL : AIR;
                c.setUV(u, y, 2, screen);
                c.setUV(u, y, breadth - 2, screen);
            }
        }
        int mid = breadth / 2;
        c.fillUV(length / 2 - 1, 1, mid - 1, length / 2 + 1, 1, mid + 1, METAL_CUT);
        c.setUV(length / 2, 2, mid, CANDLE);
        c.setUV(length - 2, 1, mid - 1, CHEST, c.forward().getOpposite());
        c.setUV(length - 2, 1, mid + 1, CHEST, c.forward().getOpposite());
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
    }
}
