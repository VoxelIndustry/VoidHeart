package net.voxelindustry.voidheart.common.content.shores.tomb;

import org.jspecify.annotations.Nullable;

/**
 * Where an Unraised husk steps through its tomb's walls: into the wall face nearest it, and out of one behind whoever it hunts, a little way back from
 * their back, as near as its tomb's stone allows. A face is a wall two blocks tall beside a place feet can stand. Pure.
 */
public final class VeilStep
{
    /** How far it looks for a wall to sink into, and how far behind its quarry it would rather come out, and at most. */
    public static final int    ENTRY_REACH   = 4;
    public static final double BEHIND        = 2.5;
    public static final int    BEHIND_REACH  = 4;
    /** The least it comes out from its quarry, so it doesn't step out on top of them. */
    public static final double LEAST_APART   = 1.5;

    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    /** The tomb's blocks, as far as a step through them goes. */
    public interface Stone
    {
        boolean solid(int x, int y, int z);
    }

    /**
     * A face of a wall: the wall block at feet height, which way out of it its face looks, and the place feet stand before it.
     */
    public record Face(int wallX, int wallY, int wallZ, int outX, int outZ, int standX, int standZ)
    {
    }

    private VeilStep()
    {
    }

    /** Whether feet can stand at a place: on stone, with two blocks clear over it. */
    public static boolean stands(Stone stone, int x, int y, int z)
    {
        return stone.solid(x, y - 1, z) && !stone.solid(x, y, z) && !stone.solid(x, y + 1, z);
    }

    /** The face of the wall nearest a place at a height, within reach, or null where no wall is near. */
    public static @Nullable Face entry(Stone stone, double x, int y, double z, int @Nullable [] bounds)
    {
        Face best = null;
        double nearest = Double.MAX_VALUE;
        int cx = (int) Math.floor(x), cz = (int) Math.floor(z);
        for (int dz = -ENTRY_REACH; dz <= ENTRY_REACH; dz++)
        {
            for (int dx = -ENTRY_REACH; dx <= ENTRY_REACH; dx++)
            {
                var face = faceAt(stone, cx + dx, y, cz + dz, bounds, x, z);
                if (face == null)
                    continue;
                double distance = square(face.standX + 0.5 - x) + square(face.standZ + 0.5 - z);
                if (distance < nearest)
                {
                    nearest = distance;
                    best = face;
                }
            }
        }
        return best;
    }

    /**
     * The face of a wall to come out of behind someone, its quarry, looking along a heading in degrees as the game counts them: the standing place nearest
     * to a little way back from their back, no nearer them than {@link #LEAST_APART}, or null where no wall stands behind them.
     */
    public static @Nullable Face exit(Stone stone, double x, int y, double z, float yaw, int @Nullable [] bounds)
    {
        double radians = Math.toRadians(yaw);
        // The game's heading: 0 looks south, along +z, and a quarter turn looks west
        double lookX = -Math.sin(radians), lookZ = Math.cos(radians);
        double backX = x - lookX * BEHIND, backZ = z - lookZ * BEHIND;
        Face best = null;
        double nearest = Double.MAX_VALUE;
        int cx = (int) Math.floor(backX), cz = (int) Math.floor(backZ);
        for (int height : new int[] { y, y + 1, y - 1 })
        {
            for (int dz = -BEHIND_REACH; dz <= BEHIND_REACH; dz++)
            {
                for (int dx = -BEHIND_REACH; dx <= BEHIND_REACH; dx++)
                {
                    var face = faceAt(stone, cx + dx, height, cz + dz, bounds, x, z);
                    if (face == null)
                        continue;
                    double sx = face.standX + 0.5, sz = face.standZ + 0.5;
                    if (square(sx - x) + square(sz - z) < LEAST_APART * LEAST_APART)
                        continue;
                    // Behind them only: never out of a wall they face
                    if ((sx - x) * lookX + (sz - z) * lookZ > 0)
                        continue;
                    double distance = square(sx - backX) + square(sz - backZ) + Math.abs(height - y) * 4;
                    if (distance < nearest)
                    {
                        nearest = distance;
                        best = face;
                    }
                }
            }
        }
        return best;
    }

    /**
     * The face of the wall a standing place is backed by, the one turned most toward a point, or null where the place can't be stood in or no wall backs
     * it.
     */
    private static @Nullable Face faceAt(Stone stone, int x, int y, int z, int @Nullable [] bounds, double towardX, double towardZ)
    {
        if (bounds != null && (x < bounds[0] || x > bounds[3] || y < bounds[1] || y > bounds[4] || z < bounds[2] || z > bounds[5]))
            return null;
        if (!stands(stone, x, y, z))
            return null;
        Face best = null;
        double most = -Double.MAX_VALUE;
        for (int[] side : SIDES)
        {
            int wx = x - side[0], wz = z - side[1];
            if (!stone.solid(wx, y, wz) || !stone.solid(wx, y + 1, wz))
                continue;
            // The face looking most toward the point, so what comes out of it comes out facing in
            double toward = side[0] * (towardX - (x + 0.5)) + side[1] * (towardZ - (z + 0.5));
            if (toward > most)
            {
                most = toward;
                best = new Face(wx, y, wz, side[0], side[1], x, z);
            }
        }
        return best;
    }

    private static double square(double value)
    {
        return value * value;
    }
}
