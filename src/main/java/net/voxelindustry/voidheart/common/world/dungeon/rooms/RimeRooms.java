package net.voxelindustry.voidheart.common.world.dungeon.rooms;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * A northern border keep in grey stone and dark timber, frozen where it stood: halls with trussed roofs, a gatehouse with its portcullises down,
 * a curtain wall with a walk along its battlements, and towers climbed by stairs that turn at each corner.
 */
final class RimeRooms
{
    private static final int HEADROOM = 3;
    private static final int TOP_HEADROOM = 2;
    private static final int LOWEST_SAFE_TREAD = HEADROOM + 1;
    private static final int RING = 2;
    private static final int CHAMFER = 2;

    private RimeRooms()
    {
    }

    static void greatHall(RoomCanvas c)
    {
        Architecture.walls(c);
        int length = c.length();
        int breadth = c.breadth();
        int beam = Math.max(4, c.h - 2);
        int aisle = Math.max(2, breadth / 4);

        for (int u = 4; u < length; u += 4)
        {
            for (int v : new int[] { aisle, breadth - aisle })
                RoomShapes.columnUV(c, u, v, 1, beam - 1, COLUMN);
            truss(c, u, beam);
        }
        for (int u = 2; u < length; u += 4)
        {
            RoomShapes.lancet(c, u, 0, 3, Math.max(3, beam - 2), 0, WINDOW);
            RoomShapes.lancet(c, u, breadth, 3, Math.max(3, beam - 2), 0, WINDOW);
        }

        int mid = breadth / 2;
        c.fillUV(1, 1, mid, length - 1, 1, mid, RUNNER);
        if (breadth >= 10)
        {
            table(c, 3, length - 6, mid - 2, -1);
            table(c, 3, length - 6, mid + 2, 1);
        }
        hearth(c, length, mid);
        for (int u = 6; u < length - 2; u += 8)
            hang(c, u, mid, Math.max(1, c.h / 3));
        frostFloor(c, c.w * c.d / 48);
    }

    // A tie beam of dark timber across the hall, with braces down to the walls
    private static void truss(RoomCanvas c, int u, int beam)
    {
        int breadth = c.breadth();
        for (int v = 1; v < breadth; v++)
            c.setUV(u, beam, v, LOG, c.side());
        c.setUV(u, beam - 1, 1, ROOF_STAIRS, c.side().getOpposite(), true);
        c.setUV(u, beam - 1, breadth - 1, ROOF_STAIRS, c.side(), true);
        if (c.h - beam > 1)
            c.setUV(u, beam + 1, breadth / 2, FRAME, Direction.UP);
    }

    // A trestle table with a bench along one side, its back to the table
    private static void table(RoomCanvas c, int fromU, int toU, int v, int benchSide)
    {
        if (toU <= fromU)
            return;
        var away = benchSide > 0 ? c.side() : c.side().getOpposite();
        for (int u = fromU; u <= toU; u++)
        {
            c.setUV(u, 1, v, ROOF_SLAB, Direction.DOWN, true);
            c.setUV(u, 1, v + benchSide, ROOF_STAIRS, away);
        }
        c.setUV(fromU, 1, v, WOOD_FENCE);
        c.setUV(toU, 1, v, WOOD_FENCE);
    }

    // A cold soul fire under a chimney breast at the hall's far end
    private static void hearth(RoomCanvas c, int length, int mid)
    {
        int u = length - 1;
        c.fillUV(u, 1, mid - 2, u, Math.min(c.h - 1, 4), mid + 2, WALL_TRIM);
        c.setUV(u, 1, mid, CAMPFIRE, c.back());
        c.setUV(u, 2, mid, AIR);
        c.setUV(u, 1, mid - 1, AIR);
        c.setUV(u, 1, mid + 1, AIR);
        for (int y = 5; y < c.h; y++)
            c.fillUV(u, y, mid - 1, u, y, mid + 1, WALL);
        c.setUV(u - 1, 1, mid - 2, ANVIL, c.side());
        c.setUV(u - 1, 1, mid + 2, BARREL, Direction.UP);
    }

    /**
     * The gatehouse's passage, its two portcullises frozen part way down, with guard posts along its walls.
     */
    static void gatehouse(RoomCanvas c)
    {
        Architecture.monument(c);
        int length = c.length();
        int breadth = c.breadth();

        for (int u : new int[] { length / 3, length * 2 / 3 })
        {
            for (int y = 1; y < c.h; y++)
            {
                c.setUV(u, y, 1, WALL_TRIM);
                c.setUV(u, y, breadth - 1, WALL_TRIM);
            }
            // Down to the height a walker clears, since the doors' walkways only reach that high
            for (int v = 2; v < breadth - 1; v++)
            {
                for (int y = RoomCanvas.WALKWAY_HEIGHT + 1; y < c.h; y++)
                    c.setUV(u, y, v, GRATE);
            }
        }

        for (int u = 2; u < length - 1; u += 4)
        {
            if (u == length / 3 || u == length * 2 / 3)
                continue;
            for (int v : new int[] { 1, breadth - 1 })
            {
                var material = switch (c.random.nextInt(4))
                {
                    case 0 -> BARREL;
                    case 1 -> ANVIL;
                    default -> c.random.nextBoolean() ? CAMPFIRE : WOOD_FENCE;
                };
                c.setUV(u, 1, v, material, v == 1 ? c.side() : c.side().getOpposite());
                if (material == WOOD_FENCE)
                    c.setUV(u, 2, v, LANTERN);
            }
        }
        for (int u = 2; u < length; u += 4)
        {
            RoomShapes.lancet(c, u, 0, 2, Math.max(2, Math.min(c.h - 2, 4)), 0, WINDOW);
            RoomShapes.lancet(c, u, breadth, 2, Math.max(2, Math.min(c.h - 2, 4)), 0, WINDOW);
        }
        frostFloor(c, c.w * c.d / 64);
    }

    /**
     * A stretch of curtain wall over a snowed in ward, its battlements reached by a flight along the wall's inner face.
     */
    static void curtainWall(RoomCanvas c)
    {
        c.rigid = true;
        c.open(SOIL);
        int length = c.length();
        int breadth = c.breadth();
        int top = Math.max(1, Math.min(c.h - 1 - TOP_HEADROOM, 6));
        int thickness = Math.min(3, breadth / 3);

        for (int u = 0; u <= length; u++)
        {
            for (int v = 0; v <= thickness; v++)
            {
                for (int y = 1; y < top; y++)
                    c.setUV(u, y, v, v == thickness && u % 4 == 0 ? COLUMN : y == top - 1 ? WALL_TRIM : WALL);
                c.setUV(u, top, v, v == 0 || v == thickness ? FLOOR_TRIM : FLOOR);
            }
            if (top + 1 < c.h)
                c.setUV(u, top + 1, 0, u % 2 == 0 ? WALL : FENCE);
        }

        for (int u = 2; u < length - 1; u += 5)
        {
            int v = thickness + 3 + c.random.nextInt(Math.max(1, breadth - thickness - 4));
            if (v >= breadth)
                continue;
            c.setUV(u, 1, v, WOOD_FENCE);
            c.setUV(u, 2, v, LANTERN);
        }
        for (int i = 0; i < c.w * c.d / 10; i++)
        {
            int u = 1 + c.random.nextInt(Math.max(1, length - 1));
            int v = thickness + 1 + c.random.nextInt(Math.max(1, breadth - thickness - 1));
            if (c.random.nextInt(3) == 0)
                c.setUV(u, 1, v, PLANT);
        }

        if (!c.fragment && top >= 2)
            c.afterDoors(canvas -> wallStairs(canvas, thickness, top));
    }

    private static void wallStairs(RoomCanvas c, int thickness, int top)
    {
        int length = c.length();
        for (int start = 1; start + top < length; start++)
        {
            for (boolean rising : new boolean[] { true, false })
            {
                int from = rising ? start : length - start;
                var heading = rising ? c.forward() : c.back();
                int step = rising ? 1 : -1;
                if (!clearOfWalkways(c, from, step, thickness, top))
                    continue;

                for (int v = thickness + 1; v <= thickness + RING; v++)
                {
                    for (int y = 1; y <= HEADROOM; y++)
                    {
                        c.setUV(from, y, v, AIR);
                        c.keepUV(from, y, v);
                    }
                    for (int tread = 1; tread <= top; tread++)
                    {
                        int u = from + step * tread;
                        c.setUV(u, tread, v, STAIRS, heading);
                        c.keepUV(u, tread, v);
                        for (int y = tread + 1; y <= tread + HEADROOM && y < c.h; y++)
                        {
                            c.setUV(u, y, v, AIR);
                            c.keepUV(u, y, v);
                        }
                    }
                }
                for (int v = thickness + 1; v <= thickness + RING; v++)
                {
                    for (int tread = 1; tread <= top; tread++)
                    {
                        int u = from + step * tread;
                        support(c, c.alongX ? u : v, tread, c.alongX ? v : u);
                    }
                }
                // The flight tops out beside the wall walk rather than onto it ahead, so the walk beside the top tread is its landing
                for (int y = top; y <= top + TOP_HEADROOM; y++)
                    c.keepUV(from + step * top, y, thickness);
                return;
            }
        }
    }

    // The foot of the flight and its low treads must not stand in a walkway, which they would block
    private static boolean clearOfWalkways(RoomCanvas c, int from, int step, int thickness, int top)
    {
        for (int tread = 0; tread <= Math.min(top, LOWEST_SAFE_TREAD - 1); tread++)
        {
            for (int v = thickness + 1; v <= thickness + RING; v++)
            {
                int u = from + step * tread;
                int x = c.alongX ? u : v;
                int z = c.alongX ? v : u;
                if (c.isWalkway(x, 1, z))
                    return false;
            }
        }
        return true;
    }

    /**
     * A round tower, its stair turning at each corner up the inside of the wall to a lookout floor with arrow slits.
     */
    static void roundTower(RoomCanvas c)
    {
        c.rigid = true;
        c.shell(WALL, FLOOR, CEILING);
        Architecture.gridFloor(c, 0);
        for (int z = 0; z <= c.d; z++)
        {
            for (int x = 0; x <= c.w; x++)
            {
                if (isTowerWall(c, x, z))
                {
                    for (int y = 1; y < c.h; y++)
                        c.set(x, y, z, y % 8 == 0 ? WALL_TRIM : WALL);
                }
            }
        }

        for (int y = 3; y < c.h - 1; y += 4)
        {
            c.set(c.w / 2, y, 0, WINDOW);
            c.set(c.w / 2, y, c.d, WINDOW);
            c.set(0, y, c.d / 2, WINDOW);
            c.set(c.w, y, c.d / 2, WINDOW);
        }
        c.set(RING + 1, 1, c.d / 2, BARREL, Direction.UP);
        c.set(c.w - RING - 1, 1, c.d / 2, BARREL, Direction.UP);

        int lookout = c.h - 1 - HEADROOM;
        if (c.fragment || lookout < LOWEST_SAFE_TREAD || c.w < 8 || c.d < 8)
        {
            c.set(c.w / 2, 1, c.d / 2, LANTERN);
            return;
        }
        c.afterDoors(canvas -> towerStairs(canvas, lookout));
    }

    static boolean isTowerWall(RoomCanvas c, int x, int z)
    {
        int fromX = Math.min(x, c.w - x);
        int fromZ = Math.min(z, c.d - z);
        return fromX == 0 || fromZ == 0 || fromX + fromZ <= CHAMFER;
    }

    static void towerStairs(RoomCanvas c, int lookout)
    {
        for (int corner = 0; corner < 4; corner++)
        {
            for (boolean clockwise : new boolean[] { true, false })
            {
                var steps = spiral(1, 1, c.w - 1, c.d - 1, corner, clockwise, lookout);
                if (steps.stream().anyMatch(step -> step.y > 0 && step.y < LOWEST_SAFE_TREAD && c.isWalkway(step.x, 1, step.z)))
                    continue;

                lay(c, steps, lookout);
                return;
            }
        }
        c.set(c.w / 2, 1, c.d / 2, LANTERN);
    }

    private static void lay(RoomCanvas c, List<Step> steps, int lookout)
    {
        for (int z = 1; z < c.d; z++)
        {
            for (int x = 1; x < c.w; x++)
            {
                if (!isTowerWall(c, x, z))
                    c.set(x, lookout, z, (x + z) % 4 == 0 ? PLANKS : FLOOR);
            }
        }
        for (var step : steps)
        {
            if (isTowerWall(c, step.x, step.z))
                continue;
            if (step.facing == null)
            {
                if (step.y > 0)
                    c.set(step.x, step.y, step.z, PANEL);
            }
            else
                c.set(step.x, step.y, step.z, STAIRS, step.facing);
            // Kept from frost, erosion and icicles, which come after the room is stamped
            for (int y = Math.max(1, step.y); y <= step.y + HEADROOM && y < c.h; y++)
                c.keep(step.x, y, step.z);
            for (int y = step.y + 1; y <= step.y + HEADROOM && y < c.h; y++)
                c.set(step.x, y, step.z, AIR);
        }
        for (var step : steps)
        {
            if (step.y > 0 && !isTowerWall(c, step.x, step.z))
                support(c, step.x, step.y, step.z);
        }

        int cx = c.w / 2;
        int cz = c.d / 2;
        for (int y = lookout - 1; y > lookout - 3; y--)
            c.set(cx, y, cz, CHAIN, Direction.UP);
        c.set(cx, lookout - 3, cz, LANTERN, Direction.DOWN, true);
        c.set(cx, lookout + 1, cz, CHEST, Direction.SOUTH);
        for (int x : new int[] { RING + 1, c.w - RING - 1 })
        {
            for (int z : new int[] { RING + 1, c.d - RING - 1 })
            {
                if (c.get(x, lookout, z).isCube() && c.get(x, lookout + 1, z).isOpen())
                    c.set(x, lookout + 1, z, LANTERN);
            }
        }
    }

    /**
     * Masonry under a tread or landing down to the floor, so a flight stands on something instead of hanging in the air. It stops short of a
     * walkway and of the headroom over a lower tread, which leaves an arch where a way passes under.
     */
    private static void support(RoomCanvas c, int x, int top, int z)
    {
        for (int y = top - 1; y >= 1; y--)
        {
            if (!c.get(x, y, z).isOpen() || c.isWalkway(x, y, z) || isOverStep(c, x, y, z))
                return;
            c.set(x, y, z, WALL);
        }
    }

    private static boolean isOverStep(RoomCanvas c, int x, int y, int z)
    {
        for (int below = y - 1; below >= Math.max(1, y - HEADROOM); below--)
        {
            var material = c.get(x, below, z);
            if (material == STAIRS || material == PANEL)
                return true;
        }
        return false;
    }

    private record Step(int x, int z, int y, Direction facing)
    {
    }

    /**
     * Runs two blocks wide along the inside of a box, turning on a square landing at each corner and rising one block a tread,
     * from the floor at a corner until a tread reaches the floor above.
     * Each lap rises at least four, so a tread always has its headroom under the lap above it.
     */
    private static List<Step> spiral(int x0, int z0, int x1, int z1, int start, boolean clockwise, int top)
    {
        int[][] corners = { { x0, z0 }, { x1 - 1, z0 }, { x1 - 1, z1 - 1 }, { x0, z1 - 1 } };
        var steps = new ArrayList<Step>();
        for (int dx = 0; dx < RING; dx++)
        {
            for (int dz = 0; dz < RING; dz++)
                steps.add(new Step(corners[start][0] + dx, corners[start][1] + dz, 0, null));
        }

        int y = 0;
        int from = start;
        while (true)
        {
            int to = Math.floorMod(from + (clockwise ? 1 : -1), 4);
            int[] a = corners[from];
            int[] b = corners[to];
            boolean alongX = a[1] == b[1];
            int fixed = alongX ? a[1] : a[0];
            int aAlong = alongX ? a[0] : a[1];
            int bAlong = alongX ? b[0] : b[1];
            int low = Math.min(aAlong, bAlong) + RING;
            int high = Math.max(aAlong, bAlong) - 1;
            var heading = alongX ? (bAlong > aAlong ? Direction.EAST : Direction.WEST) : (bAlong > aAlong ? Direction.SOUTH : Direction.NORTH);
            boolean ascending = bAlong > aAlong;

            for (int i = 0; i <= high - low; i++)
            {
                int along = ascending ? low + i : high - i;
                y++;
                for (int across = fixed; across < fixed + RING; across++)
                    steps.add(alongX ? new Step(along, across, y, heading) : new Step(across, along, y, heading));
                if (y == top)
                    return steps;
            }
            for (int dx = 0; dx < RING; dx++)
            {
                for (int dz = 0; dz < RING; dz++)
                    steps.add(new Step(b[0] + dx, b[1] + dz, y, null));
            }
            from = to;
        }
    }

    /**
     * Bunks along both walls and a long table down the middle, the stove long out.
     */
    static void barracks(RoomCanvas c)
    {
        Architecture.monument(c);
        int length = c.length();
        int breadth = c.breadth();

        for (int u = 2; u < length - 1; u += 3)
        {
            for (int v : new int[] { 1, breadth - 1 })
            {
                var inward = v == 1 ? c.side() : c.side().getOpposite();
                int foot = v + (v == 1 ? 1 : -1);
                c.setUV(u, 1, v, PLANKS);
                c.setUV(u, 1, foot, ROOF_SLAB);
                if (c.h >= 6)
                {
                    c.setUV(u, 3, v, ROOF_SLAB, Direction.DOWN, true);
                    c.setUV(u, 3, foot, ROOF_SLAB, Direction.DOWN, true);
                    c.setUV(u + 1, 1, v, WOOD_FENCE);
                    c.setUV(u + 1, 2, v, WOOD_FENCE);
                }
                if (c.random.nextInt(3) == 0)
                    c.setUV(u, 2, v, CANDLE);
                c.setUV(u + 1, 1, foot, c.random.nextInt(4) == 0 ? BARREL : AIR, inward);
            }
        }

        if (breadth >= 8)
            table(c, 3, length - 3, breadth / 2, 1);
        c.setUV(1, 1, breadth / 2, FURNACE, c.forward());
        c.setUV(length - 1, 1, breadth / 2, CAULDRON);
        if (c.h >= 8)
            hang(c, length / 2, breadth / 2, 2);
        else
            c.setUV(length / 2, 2, breadth / 2, LANTERN);
        frostFloor(c, c.w * c.d / 48);
    }

    /**
     * Racks of the keep's arms along the walls and a smithy at the far end, its forge as cold as the rest.
     */
    static void armoury(RoomCanvas c)
    {
        Architecture.monument(c);
        int length = c.length();
        int breadth = c.breadth();

        for (int u = 2; u < length - 4; u += 2)
        {
            for (int v : new int[] { 1, breadth - 1 })
            {
                c.setUV(u, 1, v, METAL_WALL);
                if (c.h >= 5)
                    c.setUV(u, 2, v, c.random.nextInt(3) == 0 ? METAL_SLAB : METAL_WALL);
                c.setUV(u + 1, 1, v, c.random.nextInt(3) == 0 ? BARREL : WOOD_FENCE, Direction.UP);
            }
        }
        for (int u = 4; u < length - 4; u += 4)
        {
            c.setUV(u, 1, breadth / 2, METAL_CUT);
            c.setUV(u, 2, breadth / 2, METAL_SLAB);
        }

        int far = length - 2;
        c.setUV(far, 1, 1, FORGE, c.back());
        c.setUV(far, 1, breadth - 1, FURNACE, c.back());
        c.setUV(far - 1, 1, breadth / 2, ANVIL, c.side());
        c.setUV(far + 1, 1, breadth / 2, CAULDRON);
        for (int y = 1; y < c.h; y++)
            c.setUV(far + 1, y, 1, PIPE);
        if (c.h >= 8)
            hang(c, length / 2, breadth / 2, 2);
        else
            c.setUV(length / 2, 2, breadth / 2, LANTERN);
        frostFloor(c, c.w * c.d / 64);
    }

    // Black ice where meltwater ran and froze on the flagstones
    private static void frostFloor(RoomCanvas c, int patches)
    {
        for (int i = 0; i < patches; i++)
        {
            int cx = 2 + c.random.nextInt(Math.max(1, c.w - 3));
            int cz = 2 + c.random.nextInt(Math.max(1, c.d - 3));
            int radius = 1 + c.random.nextInt(2);
            for (int z = cz - radius; z <= cz + radius; z++)
            {
                for (int x = cx - radius; x <= cx + radius; x++)
                {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (x < 1 || z < 1 || x >= c.w || z >= c.d || dx * dx + dz * dz > radius * radius + c.random.nextInt(2))
                        continue;
                    var ground = c.get(x, 0, z);
                    if (ground == FLOOR || ground == FLOOR_TRIM)
                        c.set(x, 0, z, VOID_ICE);
                }
            }
        }
    }

    private static void hang(RoomCanvas c, int u, int v, int drop)
    {
        if (c.alongX)
            c.hangingLantern(u, v, drop);
        else
            c.hangingLantern(v, u, drop);
    }
}
