package net.voxelindustry.voidheart.common.world.dungeon;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.RoomCanvas;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where a mob may walk in a room from its doors, on foot alone: level floor, and a block up or down by a stair, a slab or a jump, so a
 * ledge or the top of a wall it could only drop from or never reach stays out. Moves both ways under the same rule, so what is reached from a door
 * can walk back to it. Pure: it reads the plan's grid alone.
 */
public final class RoomWalk
{
    private static final Map<DungeonRoom, LongSet> WALKS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    private RoomWalk()
    {
    }

    /**
     * @return the blocks a mob may stand in, its feet in them, packed by {@link #pack}
     */
    public static LongSet of(DungeonGrid grid, DungeonRoom room)
    {
        var known = WALKS.get(room);
        if (known != null)
            return known;
        var walk = walk(grid, room);
        WALKS.put(room, walk);
        return walk;
    }

    public static boolean reaches(DungeonGrid grid, DungeonRoom room, int x, int y, int z)
    {
        return of(grid, room).contains(pack(x, y, z));
    }

    public static long pack(int x, int y, int z)
    {
        return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | (long) z & 0xFFFFF;
    }

    public static int x(long packed)
    {
        return (int) (packed >>> 40 & 0xFFFFF);
    }

    public static int y(long packed)
    {
        return (int) (packed >>> 20 & 0xFFFFF);
    }

    public static int z(long packed)
    {
        return (int) (packed & 0xFFFFF);
    }

    static LongSet walk(DungeonGrid grid, DungeonRoom room)
    {
        int lowest = Math.max(1, room.minY() - RoomCanvas.BELOW);
        var reached = new LongOpenHashSet();
        var queue = new LongArrayFIFOQueue();
        for (var door : room.doors)
        {
            // The doorway stands in the wall, and the block past it is the room's own floor
            for (int step = 0; step <= 1; step++)
            {
                int x = door.x() + door.into().getStepX() * step;
                int z = door.z() + door.into().getStepZ() * step;
                int y = door.y() + 1;
                if (isInRoom(room, lowest, x, y, z) && canStand(grid, x, y, z) && reached.add(pack(x, y, z)))
                    queue.enqueue(pack(x, y, z));
            }
        }

        while (!queue.isEmpty())
        {
            long at = queue.dequeueLong();
            int x = x(at);
            int y = y(at);
            int z = z(at);
            for (var side : SIDES)
            {
                int nx = x + side[0];
                int nz = z + side[1];
                for (int dy = -1; dy <= 1; dy++)
                {
                    int ny = y + dy;
                    if (!isInRoom(room, lowest, nx, ny, nz) || !canStand(grid, nx, ny, nz))
                        continue;
                    // A block up or down by a stair or slab, or by a jump with room over the lower block, so each move can be walked back
                    if (dy == 1 && !canClimb(grid, x, y, z, grid.material(nx, y, nz)) || dy == -1 && !canClimb(grid, nx, ny, nz, grid.material(x, ny, z)))
                        continue;
                    long next = pack(nx, ny, nz);
                    if (reached.add(next))
                        queue.enqueue(next);
                }
            }
        }
        return reached;
    }

    /**
     * Whether a mob standing at the lower block can rise onto the higher one beside it, whose floor is {@code step}.
     */
    private static boolean canClimb(DungeonGrid grid, int x, int y, int z, DungeonMaterial step)
    {
        return isHalf(step) || grid.isInside(x, y + 2, z) && isRoomFor(grid.material(x, y + 2, z));
    }

    private static boolean isInRoom(DungeonRoom room, int lowest, int x, int y, int z)
    {
        return x >= room.minX() && x <= room.maxX() && z >= room.minZ() && z <= room.maxZ() && y >= lowest && y <= room.maxY();
    }

    /**
     * Something under the feet to stand on, and room for a body two blocks tall.
     */
    public static boolean canStand(DungeonGrid grid, int x, int y, int z)
    {
        if (!grid.isInside(x, y - 1, z) || !grid.isInside(x, y + 1, z))
            return false;
        var floor = grid.material(x, y - 1, z);
        return !floor.isPassable() && !isFence(floor) && isRoomFor(grid.material(x, y, z)) && isRoomFor(grid.material(x, y + 1, z));
    }

    private static boolean isRoomFor(DungeonMaterial material)
    {
        return material.isPassable() && material != DungeonMaterial.FLUID || material == DungeonMaterial.DOOR;
    }

    private static boolean isFence(DungeonMaterial material)
    {
        return material == DungeonMaterial.FENCE || material == DungeonMaterial.WOOD_FENCE || material == DungeonMaterial.METAL_WALL
               || material == DungeonMaterial.WINDOW;
    }

    private static boolean isHalf(DungeonMaterial material)
    {
        return switch (material)
        {
            case STAIRS, SLAB, METAL_STAIRS, METAL_SLAB, ROOF_STAIRS, ROOF_SLAB -> true;
            default -> false;
        };
    }
}
