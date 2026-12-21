package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Finds everywhere a Void Armor wearer gets to from a starting point. The frame is 0.9 wide and crouches under 2 blocks, so it needs every way two
 * blocks wide, as a single door's open leaf leaves less than its width, and room to rise a block over where it steps up from. It steps up a whole
 * block, so it climbs onto props.
 */
final class FrameWalker
{
    private static final int MAX_DROP = 3;

    /** What stands where, so a walk may read past a canvas, as through an opened hatch. */
    interface Space
    {
        UnderwayMaterial get(int x, int y, int z);

        UnderwayProp propAt(int x, int y, int z);
    }

    private final Space canvas;
    private final Set<Long> reached = new HashSet<>();

    FrameWalker(UnderwayCanvas canvas, int startX, int startY, int startZ)
    {
        this(new Space()
        {
            @Override
            public UnderwayMaterial get(int x, int y, int z)
            {
                return canvas.get(x, y, z);
            }

            @Override
            public UnderwayProp propAt(int x, int y, int z)
            {
                return canvas.propAt(x, y, z);
            }
        }, startX, startY, startZ);
    }

    FrameWalker(Space canvas, int startX, int startY, int startZ)
    {
        this.canvas = canvas;
        if (!canStand(startX, startY, startZ))
            throw new IllegalArgumentException("Nowhere to stand at " + startX + " " + startY + " " + startZ);

        var open = new ArrayDeque<int[]>();
        open.add(new int[] { startX, startY, startZ });
        reached.add(key(startX, startY, startZ));
        while (!open.isEmpty())
        {
            int[] at = open.poll();
            for (int swim = -1; swim <= 1; swim += 2)
            {
                if (canvas.get(at[0], at[1] + swim, at[2]) == UnderwayMaterial.WATER && canStand(at[0], at[1] + swim, at[2]) && reached.add(key(at[0], at[1] + swim, at[2])))
                    open.add(new int[] { at[0], at[1] + swim, at[2] });
            }
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                int x = at[0] + Compass.dx(direction);
                int z = at[2] + Compass.dz(direction);
                for (int y = at[1] + 1; y >= at[1] - MAX_DROP; y--)
                {
                    if (!canStand(x, y, z))
                    {
                        if (y <= at[1] && !isClear(x, y + 1, z))
                            break;
                        continue;
                    }
                    if (isWide(at, direction, x, y, z) && reached.add(key(x, y, z)))
                        open.add(new int[] { x, y, z });
                    break;
                }
            }
        }
    }

    boolean reaches(int x, int y, int z)
    {
        return reached.contains(key(x, y, z));
    }

    /** Whether the step has a lane beside it on one side, at both ends, so the frame passes two blocks wide, and rising, room over where it rises from. */
    private boolean isWide(int[] from, int direction, int x, int y, int z)
    {
        boolean climbs = y > from[1];
        if (climbs && !isClear(from[0], from[1] + 2, from[2]))
            return false;
        for (int side = 1; side < Compass.COUNT; side += 2)
        {
            int beside = (direction + side) % Compass.COUNT;
            int sx = Compass.dx(beside);
            int sz = Compass.dz(beside);
            if (hasRoom(from[0] + sx, from[1], from[2] + sz, climbs) && hasRoom(x + sx, y, z + sz, false))
                return true;
        }
        return false;
    }

    private boolean hasRoom(int x, int y, int z, boolean rising)
    {
        return isClear(x, y, z) && isClear(x, y + 1, z) && (!rising || isClear(x, y + 2, z));
    }

    private boolean canStand(int x, int y, int z)
    {
        var feet = canvas.get(x, y, z);
        if (canvas.propAt(x, y, z) != null || canvas.propAt(x, y + 1, z) != null)
            return false;
        // A prop is never higher than its block, so the frame's step takes it onto its top
        return feet.isOpen() && canvas.get(x, y + 1, z).isOpen() && (feet == UnderwayMaterial.WATER || !canvas.get(x, y - 1, z).isOpen() || canvas.propAt(x, y - 1, z) != null);
    }

    private boolean isClear(int x, int y, int z)
    {
        return canvas.get(x, y, z).isOpen() && canvas.propAt(x, y, z) == null;
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) ^ ((long) (z & 0xFFFFF) << 20) ^ (y & 0xFFFFF);
    }
}
