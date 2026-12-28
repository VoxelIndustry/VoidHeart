package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * An Art Nouveau city in pale stone and green bronze, split open by geodes: glass-roofed arcades, the atrium of a grand store, a metro entrance
 * sunk under a bronze arch, a conservatory gone to crystal, salons, a clock tower and the bank's vault. Crystal grows into the rooms here and there,
 * and the geodes themselves are grown over the whole city once it is mangled.
 */
public final class GeodeRooms
{
    public static final String ARCADE = "arcade";
    public static final String STORE_ATRIUM = "store_atrium";
    public static final String METRO_ENTRANCE = "metro_entrance";
    public static final String CONSERVATORY = "conservatory";
    public static final String SALON = "salon";
    public static final String CLOCK_TOWER = "clock_tower";
    public static final String VAULT = "vault";

    private static final int HEADROOM = 3;
    private static final int TOP_HEADROOM = 2;
    private static final int SHOPFRONT_TOP = 3;
    private static final int BAY = 4;
    private static final int MIN_RISE = 3;
    // Architecture's atrium climbs in two lanes from x 5 to 10; a railing must leave their landings open
    private static final int ATRIUM_LANES_END = 11;
    private static final int ATRIUM_GALLERY = 4;
    private static final int ATRIUM_STOREY = 8;
    private static final int METRO_DEPTH = 3;
    private static final int METRO_PLATFORM = 2;

    private GeodeRooms()
    {
    }

    /**
     * A covered shopping street: shopfronts of glass between bronze mullions, wrought balconies over them, and a barrel vault of canopy glass on
     * bronze ribs. A singing crystal has grown through the floor of its middle line, and spikes have crept over the tiles.
     */
    static void arcade(RoomCanvas c)
    {
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        int rise = Math.max(MIN_RISE, Math.min(breadth / 2, c.h - 8));
        int springline = Math.max(SHOPFRONT_TOP + 2, c.h - 1 - rise);
        canopyVault(c, springline);

        int mid = breadth / 2;
        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
                c.setUV(u, 0, v, Math.abs(v - mid) <= 1 ? FLOOR_TRIM : FLOOR);
        }
        for (int v : new int[] { 0, breadth })
        {
            var inward = v == 0 ? c.side() : c.side().getOpposite();
            for (int u = 1; u < length; u++)
            {
                boolean mullion = u % BAY == 0;
                for (int y = 1; y <= SHOPFRONT_TOP; y++)
                    c.setUV(u, y, v, mullion ? FRAME : WINDOW);
                c.setUV(u, SHOPFRONT_TOP + 1, v, WALL_TRIM);
            }
            int balcony = SHOPFRONT_TOP + 2;
            if (balcony + 2 > springline)
                continue;
            for (int u = BAY / 2; u + 1 < length; u += BAY)
            {
                int out = v == 0 ? 1 : breadth - 1;
                for (int du = -1; du <= 1; du++)
                {
                    c.setUV(u + du, balcony, out, SLAB, Direction.DOWN, true);
                    c.setUV(u + du, balcony + 1, out, FENCE);
                    c.setUV(u + du, balcony + 1, v, du == 0 ? WINDOW : PANEL);
                    c.setUV(u + du, balcony + 2, v, du == 0 ? WINDOW : PANEL);
                }
                c.setUV(u, balcony - 1, out, STAIRS, inward.getOpposite(), true);
            }
        }

        for (int u = BAY; u < length; u += BAY * 2)
            pendant(c, u, mid);

        spikePatches(c, c.w * c.d / 96);
        c.afterDoors(canvas ->
        {
            for (int u : new int[] { length / 4, length * 3 / 4 })
                singingCrystal(canvas, u, mid);
        });
    }

    /**
     * The atrium of a grand store: ring galleries climbed by doubling stairs, under a skylight of canopy glass, with bronze railings along the
     * galleries and a singing crystal grown up through its floor.
     */
    static void storeAtrium(RoomCanvas c)
    {
        Architecture.atrium(c);
        for (int z = 1; z < c.d; z++)
        {
            for (int x = 1; x < c.w; x++)
            {
                int fromWall = Math.min(Math.min(x, c.w - x), Math.min(z, c.d - z));
                if (fromWall > ATRIUM_GALLERY)
                    c.set(x, c.h, z, x % BAY == 0 || z % BAY == 0 ? FRAME : CANOPY);
            }
        }
        for (int y = ATRIUM_STOREY; y < c.h - 2; y += ATRIUM_STOREY)
        {
            for (int z = ATRIUM_GALLERY; z <= c.d - ATRIUM_GALLERY; z++)
            {
                for (int x = ATRIUM_LANES_END; x <= c.w - ATRIUM_GALLERY; x++)
                {
                    boolean edge = x == c.w - ATRIUM_GALLERY || z == ATRIUM_GALLERY || z == c.d - ATRIUM_GALLERY;
                    if (edge && c.get(x, y, z).isCube() && c.get(x, y + 1, z).isOpen())
                        c.set(x, y + 1, z, FENCE);
                }
            }
        }
        c.afterDoors(canvas -> singingCrystal(canvas, canvas.w * 3 / 4, canvas.d * 3 / 4));
    }

    /**
     * A street hall with a metro entrance: a flight sunk under a bronze arch with two lamps to a platform below the floor, railed around.
     * The flight is laid once the doors' walkways are cut, where none crosses it.
     */
    static void metroEntrance(RoomCanvas c)
    {
        c.rigid = true;
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 2; u < length; u += BAY)
        {
            RoomShapes.lancet(c, u, 0, 2, Math.max(2, Math.min(c.h - 2, 5)), 1, WINDOW);
            RoomShapes.lancet(c, u, breadth, 2, Math.max(2, Math.min(c.h - 2, 5)), 1, WINDOW);
        }
        if (c.h >= 8)
        {
            for (int u = BAY; u < length; u += BAY)
                pendant(c, u, breadth / 2);
        }
        else
            c.setUV(length / 2, c.h - 1, breadth / 2, LANTERN, Direction.DOWN, true);
        if (!c.fragment)
            c.afterDoors(GeodeRooms::metroStairs);
    }

    private static void metroStairs(RoomCanvas c)
    {
        for (int width = 3; width >= 2; width--)
        {
            for (int platform = METRO_PLATFORM + 1; platform >= METRO_PLATFORM; platform--)
            {
                int run = METRO_DEPTH + platform;
                for (var heading : new Direction[] { Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH })
                {
                    boolean alongX = heading.getAxis() == Direction.Axis.X;
                    int spanX = alongX ? run : width;
                    int spanZ = alongX ? width : run;
                    for (int z0 = 2; z0 + spanZ + 1 < c.d; z0++)
                    {
                        for (int x0 = 2; x0 + spanX + 1 < c.w; x0++)
                        {
                            if (clearOfWalkways(c, x0 - 1, z0 - 1, x0 + spanX, z0 + spanZ))
                            {
                                sink(c, x0, z0, spanX, spanZ, heading, width, platform);
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean clearOfWalkways(RoomCanvas c, int x0, int z0, int x1, int z1)
    {
        for (int z = z0; z <= z1; z++)
        {
            for (int x = x0; x <= x1; x++)
            {
                for (int y = 0; y <= HEADROOM; y++)
                {
                    if (c.isWalkway(x, y, z) || c.isKept(x, y, z) || y > 0 && !c.get(x, y, z).isOpen())
                        return false;
                }
            }
        }
        return true;
    }

    /**
     * Digs the platform and lays the flight down to it. Walking down the heading, the first tread is level with the hall's floor, each one a block
     * lower, the platform one lower than the last. Stairs face the way up, so they face back.
     */
    private static void sink(RoomCanvas c, int x0, int z0, int spanX, int spanZ, Direction heading, int width, int platform)
    {
        boolean alongX = heading.getAxis() == Direction.Axis.X;
        int run = alongX ? spanX : spanZ;
        int floor = -METRO_DEPTH;
        var up = heading.getOpposite();

        for (int z = z0 - 1; z <= z0 + spanZ; z++)
        {
            for (int x = x0 - 1; x <= x0 + spanX; x++)
            {
                boolean inside = x >= x0 && x < x0 + spanX && z >= z0 && z < z0 + spanZ;
                for (int y = floor; y < 0; y++)
                    c.set(x, y, z, inside ? AIR : WALL);
                c.set(x, floor, z, inside ? FLOOR : WALL);
                if (!inside)
                    c.set(x, 0, z, FLOOR_TRIM);
            }
        }

        for (int step = 0; step < run; step++)
        {
            int along = heading.getAxisDirection() == Direction.AxisDirection.POSITIVE ? step : run - 1 - step;
            for (int across = 0; across < width; across++)
            {
                int x = alongX ? x0 + along : x0 + across;
                int z = alongX ? z0 + across : z0 + along;
                int tread = step < METRO_DEPTH ? -step : floor;
                if (step < METRO_DEPTH)
                    c.set(x, tread, z, STAIRS, up);
                // Masonry under each tread, which no lower tread's headroom reaches since the flight only descends away from it
                for (int y = floor + 1; y < tread; y++)
                    c.set(x, y, z, WALL);
                int clear = step == 0 ? TOP_HEADROOM : HEADROOM;
                for (int y = tread; y <= tread + clear; y++)
                {
                    if (y > tread)
                        c.set(x, y, z, AIR);
                    c.keep(x, y, z);
                }
            }
        }

        // A railing all round the opening but at the head of the flight, and the bronze arch over it with a lamp either side
        int headAlong = heading.getAxisDirection() == Direction.AxisDirection.POSITIVE ? -1 : run;
        for (int z = z0 - 1; z <= z0 + spanZ; z++)
        {
            for (int x = x0 - 1; x <= x0 + spanX; x++)
            {
                boolean inside = x >= x0 && x < x0 + spanX && z >= z0 && z < z0 + spanZ;
                int along = alongX ? x - x0 : z - z0;
                int across = alongX ? z - z0 : x - x0;
                boolean head = along == headAlong && across >= 0 && across < width;
                if (inside || head)
                    continue;
                boolean post = along == headAlong && (across == -1 || across == width);
                if (post)
                {
                    RoomShapes.column(c, x, z, 1, 3, FRAME);
                    c.set(x, 4, z, LANTERN);
                }
                else
                    c.set(x, 1, z, FENCE);
            }
        }
        for (int across = 0; across < width; across++)
        {
            int x = alongX ? x0 + headAlong : x0 + across;
            int z = alongX ? z0 + across : z0 + headAlong;
            if (c.get(x, 4, z).isOpen())
                c.set(x, 4, z, FRAME);
        }

        // The far end of the platform opens on a dark tunnel mouth
        int farAlong = heading.getAxisDirection() == Direction.AxisDirection.POSITIVE ? run : -1;
        for (int across = 0; across < width; across++)
        {
            int x = alongX ? x0 + farAlong : x0 + across;
            int z = alongX ? z0 + across : z0 + farAlong;
            c.set(x, floor + 1, z, WALL_TRIM);
            c.set(x, floor + 2, z, WALL_TRIM);
        }
    }

    /**
     * A glass house on a low plinth, its beds gone to crystal: clusters stand in the soil where palms were, and a dry fountain in the middle.
     */
    static void conservatory(RoomCanvas c)
    {
        c.shell(WALL, FLOOR, CEILING);
        int length = c.length();
        int breadth = c.breadth();
        int rise = Math.max(MIN_RISE, Math.min(breadth / 2, c.h - 4));
        int springline = Math.max(2, c.h - 1 - rise);
        canopyVault(c, springline);
        for (int v : new int[] { 0, breadth })
        {
            for (int u = 1; u < length; u++)
            {
                for (int y = 2; y < springline; y++)
                    c.setUV(u, y, v, u % 2 == 0 ? FRAME : WINDOW);
            }
        }
        for (int u : new int[] { 0, length })
        {
            for (int v = 1; v < breadth; v++)
            {
                for (int y = 2; y < springline; y++)
                    c.setUV(u, y, v, v % 2 == 0 ? FRAME : WINDOW);
            }
        }

        int mid = breadth / 2;
        for (int u = 2; u < length - 1; u += BAY)
        {
            for (int v : new int[] { 2, breadth - 2 })
                bed(c, u, v);
        }
        c.afterDoors(canvas ->
        {
            for (int u : new int[] { length / 2, length / 3, length * 2 / 3 })
            {
                for (int v : new int[] { mid, mid - 3, mid + 3 })
                {
                    if (fountain(canvas, u, v))
                        return;
                }
            }
        });
        pendant(c, length / 4, mid);
        pendant(c, length * 3 / 4, mid);
    }

    // A dry fountain basin with a crystal standing where its jet was, only where no walkway crosses
    private static boolean fountain(RoomCanvas c, int u, int v)
    {
        for (int du = -1; du <= 1; du++)
        {
            for (int dv = -1; dv <= 1; dv++)
            {
                int x = c.alongX ? u + du : v + dv;
                int z = c.alongX ? v + dv : u + du;
                if (x < 2 || z < 2 || x > c.w - 2 || z > c.d - 2 || c.isWalkway(x, 1, z) || !c.get(x, 1, z).isOpen() || !c.get(x, 2, z).isOpen())
                    return false;
            }
        }
        for (int du = -1; du <= 1; du++)
        {
            for (int dv = -1; dv <= 1; dv++)
            {
                if (du == 0 && dv == 0)
                    c.setUV(u, 1, v, COLUMN, Direction.UP);
                else
                    c.setUV(u + du, 1, v + dv, SLAB);
            }
        }
        c.setUV(u, 2, v, CLUSTER_AZURIUM, Direction.UP);
        return true;
    }

    // A raised bed edged in brick, with crystal standing in it
    private static void bed(RoomCanvas c, int u, int v)
    {
        for (int du = 0; du <= 1; du++)
        {
            c.setUV(u + du, 0, v, SOIL);
            var growth = c.random.nextInt(3);
            if (growth == 0)
                c.setUV(u + du, 1, v, crystal(c, true), Direction.UP);
            else if (growth == 1)
                c.setUV(u + du, 1, v, PLANT);
        }
    }

    /**
     * A salon with panelled walls, a carpet and shelves, where a geode has broken through one corner and lined it with crystal.
     */
    static void salon(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        for (int u = 1; u < length; u++)
        {
            c.setUV(u, 1, 0, PANEL);
            c.setUV(u, 1, breadth, PANEL);
        }
        for (int u = 2; u < length - 1; u++)
        {
            for (int v = 2; v < breadth - 1; v++)
                c.setUV(u, 1, v, RUNNER);
        }
        for (int u = 2; u < length - 1; u += 3)
        {
            c.setUV(u, 1, 1, BOOKSHELF);
            if (c.h >= 6)
                c.setUV(u, 2, 1, BOOKSHELF);
            c.setUV(u + 1, 1, 1, CANDLE);
        }
        c.setUV(length / 2, 1, breadth - 1, LECTERN, c.side().getOpposite());
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
        geodeCorner(c);
    }

    // Rind bulging in at one corner, its face lined with clusters
    private static void geodeCorner(RoomCanvas c)
    {
        boolean east = c.random.nextBoolean();
        boolean south = c.random.nextBoolean();
        int cx = east ? c.w : 0;
        int cz = south ? c.d : 0;
        int radius = Math.min(3, Math.min(c.w, c.d) / 3);
        int top = Math.min(c.h - 1, radius + 1);
        for (boolean lining : new boolean[] { false, true })
        {
            for (int y = 0; y <= top; y++)
            {
                for (int z = 0; z <= c.d; z++)
                {
                    for (int x = 0; x <= c.w; x++)
                    {
                        int dx = x - cx;
                        int dy = y - 1;
                        int dz = z - cz;
                        int distance = dx * dx + dz * dz + dy * dy;
                        if (distance > radius * radius)
                            continue;
                        boolean face = distance > (radius - 1) * (radius - 1);
                        if (!lining && !face)
                            c.set(x, y, z, GEODE_RIND);
                        else if (lining && face && y > 0 && (c.get(x, y, z).isOpen() || c.get(x, y, z) == RUNNER) && c.random.nextInt(3) == 0)
                        {
                            // Facing away from the corner, along whichever way the cell lies furthest from it
                            var facing = Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz)) ? (dy < 0 ? Direction.DOWN : Direction.UP)
                                    : Math.abs(dx) >= Math.abs(dz) ? (dx < 0 ? Direction.WEST : Direction.EAST) : (dz < 0 ? Direction.NORTH : Direction.SOUTH);
                            if (c.get(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ()).isCube())
                                c.set(x, y, z, crystal(c, true), facing);
                        }
                    }
                }
            }
        }
    }

    /**
     * A square clock tower climbed by a stair turning at each corner to a lookout, its four clock faces glazed in canopy glass, with clusters grown
     * high on the inside of its walls.
     */
    static void clockTower(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        Architecture.gridFloor(c, 0);
        for (int z = 0; z <= c.d; z++)
        {
            for (int x = 0; x <= c.w; x++)
            {
                if (RimeRooms.isTowerWall(c, x, z))
                {
                    for (int y = 1; y < c.h; y++)
                        c.set(x, y, z, y % 8 == 0 ? WALL_TRIM : WALL);
                }
            }
        }
        int lookout = c.h - 1 - HEADROOM;
        int face = Math.max(3, lookout - 4);
        clockFace(c, face);

        if (c.fragment || lookout < HEADROOM + 1 || c.w < 8 || c.d < 8)
        {
            c.set(c.w / 2, 1, c.d / 2, LANTERN);
            return;
        }
        c.afterDoors(canvas -> RimeRooms.towerStairs(canvas, lookout));
        c.afterDoors(canvas -> highClusters(canvas, lookout - 1));
    }

    private static void clockFace(RoomCanvas c, int y0)
    {
        int radius = Math.min(2, Math.min(c.w, c.d) / 2 - 2);
        if (radius < 1 || y0 + radius >= c.h - 1)
            return;
        for (int side = 0; side < 4; side++)
        {
            boolean alongX = side < 2;
            int fixed = side % 2 == 0 ? 0 : alongX ? c.d : c.w;
            int center = alongX ? c.w / 2 : c.d / 2;
            for (int dy = -radius; dy <= radius; dy++)
            {
                for (int ds = -radius; ds <= radius; ds++)
                {
                    if (ds * ds + dy * dy > radius * radius + 1)
                        continue;
                    var material = ds == 0 && dy >= 0 || dy == 0 && ds >= 0 && ds <= radius / 2 + 1 ? FRAME : CANOPY;
                    if (alongX)
                        c.set(center + ds, y0 + dy, fixed, material);
                    else
                        c.set(fixed, y0 + dy, center + ds, material);
                }
            }
        }
    }

    private static void highClusters(RoomCanvas c, int y)
    {
        if (y < 2)
            return;
        for (int z = 1; z < c.d; z++)
        {
            for (int x = 1; x < c.w; x++)
            {
                if (RimeRooms.isTowerWall(c, x, z) || c.isKept(x, y, z) || !c.get(x, y, z).isOpen() || c.random.nextInt(4) != 0)
                    continue;
                for (var facing : Direction.Plane.HORIZONTAL)
                {
                    if (RimeRooms.isTowerWall(c, x - facing.getStepX(), z - facing.getStepZ()))
                    {
                        c.set(x, y, z, crystal(c, false), facing);
                        break;
                    }
                }
            }
        }
    }

    /**
     * The bank's vault, behind red gates: its chests at the far end, a mosaic floor, and resonant points grown around the chests
     * that shatter on whoever strikes near them.
     */
    static void vault(RoomCanvas c)
    {
        Architecture.monument(c);
        int length = c.length();
        int breadth = c.breadth();
        int mid = breadth / 2;
        for (int u = 1; u < length; u++)
        {
            for (int v = 1; v < breadth; v++)
                c.setUV(u, 0, v, (u + v) % 3 == 0 ? FLOOR_TRIM : FLOOR);
        }
        for (int u = 2; u < length - 2; u++)
        {
            for (int y = 1; y <= 3; y++)
            {
                var bars = u % 2 == 0 ? METAL_WALL : AIR;
                c.setUV(u, y, 2, bars);
                c.setUV(u, y, breadth - 2, bars);
            }
        }
        int far = length - 2;
        for (int v = mid - 2; v <= mid + 2; v += 2)
            c.setUV(far, 1, v, CHEST, c.back());
        for (int v = mid - 3; v <= mid + 3; v++)
        {
            if (v > 0 && v < breadth && (v - mid) % 2 != 0)
                c.setUV(far, 1, v, resonant(c), Direction.UP);
        }
        c.setUV(far - 2, 1, mid - 1, resonant(c), Direction.UP);
        c.setUV(far - 2, 1, mid + 1, resonant(c), Direction.UP);
        c.setUV(far + 1, 2, mid, METAL_CUT);
        c.set(c.w / 2, c.h - 1, c.d / 2, LANTERN, Direction.DOWN, true);
    }

    /**
     * A barrel vault of canopy glass along u, springing from the side walls at {@code springline} and rising to the top of the room, ribbed in
     * bronze every bay. Above it the room is open, and its end walls are cut to the vault's curve.
     */
    static void canopyVault(RoomCanvas c, int springline)
    {
        int length = c.length();
        int breadth = c.breadth();
        int[] crown = vaultProfile(breadth, springline, c.h - 1);
        for (int v = 0; v <= breadth; v++)
        {
            int bottom = crown[v];
            int top = bottom;
            if (v > 0)
                top = Math.max(top, crown[v - 1] - 1);
            if (v < breadth)
                top = Math.max(top, crown[v + 1] - 1);
            for (int u = 0; u <= length; u++)
            {
                boolean end = u == 0 || u == length;
                for (int y = springline; y <= c.h; y++)
                {
                    DungeonMaterial material;
                    if (y >= bottom && y <= top)
                        material = end || u % BAY == 0 ? FRAME : CANOPY;
                    else if (y < bottom)
                        material = end || v == 0 || v == breadth ? WALL : AIR;
                    else
                        material = AIR;
                    c.setUV(u, y, v, material);
                }
            }
        }
    }

    /**
     * The height of a barrel vault's glass over each step across the room: a half ellipse from the springline at both walls to the crown.
     */
    public static int[] vaultProfile(int breadth, int springline, int crownY)
    {
        int rise = Math.max(0, crownY - springline);
        double half = breadth / 2.0;
        int[] heights = new int[breadth + 1];
        for (int v = 0; v <= breadth; v++)
        {
            double t = (v - half) / half;
            heights[v] = springline + (int) Math.round(rise * Math.sqrt(Math.max(0, 1 - t * t)));
        }
        return heights;
    }

    // A pendant of froglight on a bronze chain, hung from whatever roofs the room there
    private static void pendant(RoomCanvas c, int u, int v)
    {
        int y = c.h - 1;
        while (y > 4 && !getUV(c, u, y, v).isOpen())
            y--;
        if (y <= 4)
            return;
        int bottom = Math.max(4, y - 2);
        for (int chain = y; chain > bottom; chain--)
            c.setUV(u, chain, v, CHAIN, Direction.UP);
        c.setUV(u, bottom, v, GLOW);
    }

    private static DungeonMaterial getUV(RoomCanvas c, int u, int y, int v)
    {
        return c.alongX ? c.get(u, y, v) : c.get(v, y, u);
    }

    /**
     * A great singing crystal on the floor, off the walkways and with room around it, two blocks tall.
     */
    static void singingCrystal(RoomCanvas c, int x, int z)
    {
        if (x < 2 || z < 2 || x > c.w - 2 || z > c.d - 2 || c.isWalkway(x, 1, z) || c.isKept(x, 1, z) || c.isKept(x, 2, z))
            return;
        if (!c.get(x, 0, z).isCube() || !c.get(x, 1, z).isOpen() || !c.get(x, 2, z).isOpen())
            return;
        boolean azurium = c.random.nextBoolean();
        c.set(x, 1, z, azurium ? SINGING_AZURIUM : SINGING_RUBRUM, Direction.UP);
        c.set(x, 2, z, azurium ? SINGING_AZURIUM : SINGING_RUBRUM, Direction.UP, true);
    }

    // Spikes creep over the tiles in small patches; they cross walkways too, which sneaking makes safe
    private static void spikePatches(RoomCanvas c, int patches)
    {
        for (int i = 0; i < patches; i++)
        {
            int cx = 2 + c.random.nextInt(Math.max(1, c.w - 3));
            int cz = 2 + c.random.nextInt(Math.max(1, c.d - 3));
            var spikes = c.random.nextBoolean() ? SPIKES_AZURIUM : SPIKES_RUBRUM;
            for (int z = cz - 1; z <= cz + 1; z++)
            {
                for (int x = cx - 1; x <= cx + 1; x++)
                {
                    if (x < 1 || z < 1 || x >= c.w || z >= c.d || c.random.nextInt(4) == 0)
                        continue;
                    if (c.get(x, 0, z).isCube() && c.get(x, 1, z) == AIR)
                        c.set(x, 1, z, spikes);
                }
            }
        }
    }

    private static DungeonMaterial crystal(RoomCanvas c, boolean anyKind)
    {
        return anyKind && c.random.nextInt(3) == 0 ? CLUSTER_RUBRUM : CLUSTER_AZURIUM;
    }

    private static DungeonMaterial resonant(RoomCanvas c)
    {
        return c.random.nextBoolean() ? RESONANT_AZURIUM : RESONANT_RUBRUM;
    }
}
