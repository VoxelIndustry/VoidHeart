package net.voxelindustry.voidheart.client.curse;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.curse.PsalmSite;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the knell's prints go once they leave the player: on along a line, a foot each side of it, climbing a block or dropping a few, and into the first
 * wall that stands in the way, the last of them set on the wall's face. Pure, so it is tested without a world.
 */
public final class KnellLayout
{
    /** From one print to the next, which is from one foot to the other. */
    public static final double STRIDE = 0.78;
    /** How far each foot falls off the line it walks. */
    public static final double SPREAD = 0.14;
    /** How high the print on a wall sits above the floor at its foot. */
    public static final double WALL_LIFT = 0.12;

    private static final int    DIRECTIONS    = 16;
    private static final int    DROP          = 3;
    private static final double MIN_WALL_AWAY = 3;

    /**
     * @param yaw     where the toes point, as an entity's yaw: 0 toward +Z, 90 toward -X
     * @param wallX   for a print on a wall, the way its face looks out, else 0
     * @param variant which of the drawn prints, so that neighbours differ
     */
    public record Print(double x, double y, double z, float yaw, boolean left, int wallX, int wallZ, int variant)
    {
        public boolean onWall()
        {
            return wallX != 0 || wallZ != 0;
        }
    }

    private KnellLayout()
    {
    }

    /**
     * The trail from beside the player toward the wall nearest the way they look, trying directions further and further round from it, or straight on
     * where no wall stands near enough.
     */
    public static List<Print> towardWall(PsalmSite.Terrain terrain, double fromX, double fromZ, int feet, float yaw, int strides, boolean leftFirst, long seed)
    {
        List<Print> straight = null;
        for (int i = 0; i < DIRECTIONS; i++)
        {
            // 0, +1, -1, +2, -2... steps round from the way they look
            int turn = (i + 1) / 2 * (i % 2 == 1 ? 1 : -1);
            float heading = yaw + turn * 360F / DIRECTIONS;
            var trail = walk(terrain, fromX, fromZ, feet, heading, strides, leftFirst, seed);
            if (i == 0)
                straight = trail;
            if (!trail.isEmpty() && trail.getLast().onWall() && Math.hypot(trail.getLast().x() - fromX, trail.getLast().z() - fromZ) >= MIN_WALL_AWAY)
                return trail;
        }
        return straight;
    }

    /**
     * Walks from a point along a heading for at most so many strides, ending early where the ground falls away too far or a wall stands.
     */
    public static List<Print> walk(PsalmSite.Terrain terrain, double fromX, double fromZ, int feet, float yaw, int strides, boolean leftFirst, long seed)
    {
        double forwardX = -Mth.sin(yaw * Mth.DEG_TO_RAD);
        double forwardZ = Mth.cos(yaw * Mth.DEG_TO_RAD);
        // Facing +Z, the left hand is toward +X
        double leftX = forwardZ;
        double leftZ = -forwardX;

        var prints = new ArrayList<Print>();
        int y = feet;
        double lineX = fromX;
        double lineZ = fromZ;
        boolean left = leftFirst;
        for (int i = 0; i < strides; i++)
        {
            double nextX = lineX + forwardX * STRIDE;
            double nextZ = lineZ + forwardZ * STRIDE;
            double side = left ? SPREAD : -SPREAD;
            double printX = nextX + leftX * side;
            double printZ = nextZ + leftZ * side;
            int cellX = Mth.floor(printX);
            int cellZ = Mth.floor(printZ);

            var ground = groundAhead(terrain, cellX, y, cellZ);
            if (ground == null)
            {
                var wall = wallPrint(terrain, lineX, lineZ, printX, printZ, cellX, cellZ, y, yaw, left, variant(seed, i));
                if (wall != null)
                    prints.add(wall);
                break;
            }
            if (ground == Integer.MIN_VALUE)
                break;

            y = ground;
            prints.add(new Print(printX, y, printZ, yaw, left, 0, 0, variant(seed, i)));
            lineX = nextX;
            lineZ = nextZ;
            left = !left;
        }
        return prints;
    }

    /**
     * The floor of the cell ahead for a walker whose feet are at {@code y}: the same height, a block up or a few down. Null where a wall stands in the way,
     * {@link Integer#MIN_VALUE} where the ground falls away too far.
     */
    static @Nullable Integer groundAhead(PsalmSite.Terrain terrain, int x, int y, int z)
    {
        if (terrain.open(x, y, z) && terrain.open(x, y + 1, z))
        {
            for (int down = 0; down <= DROP; down++)
            {
                if (!terrain.open(x, y - down, z))
                    return Integer.MIN_VALUE;
                if (terrain.standsOn(x, y - down - 1, z))
                    return y - down;
            }
            return Integer.MIN_VALUE;
        }
        if (terrain.standsOn(x, y, z) && terrain.open(x, y + 1, z) && terrain.open(x, y + 2, z))
            return y + 1;
        return null;
    }

    /**
     * The print set on the face of the wall the walk ran into: the face nearest where it came from with room to stand before it, or null where none has.
     */
    private static @Nullable Print wallPrint(PsalmSite.Terrain terrain, double fromX, double fromZ, double toX, double toZ, int cellX, int cellZ, int y,
                                             float yaw, boolean left, int variant)
    {
        // Only blocked overhead, there is no wall at the print's height to set it on
        if (terrain.open(cellX, y, cellZ))
            return null;
        int faceX = 0;
        int faceZ = 0;
        double nearest = Double.MAX_VALUE;
        for (int[] face : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}})
        {
            int beforeX = cellX + face[0];
            int beforeZ = cellZ + face[1];
            if (!terrain.open(beforeX, y, beforeZ) || !terrain.open(beforeX, y + 1, beforeZ))
                continue;
            double distance = Math.hypot(cellX + 0.5 + face[0] * 0.5 - fromX, cellZ + 0.5 + face[1] * 0.5 - fromZ);
            if (distance < nearest)
            {
                nearest = distance;
                faceX = face[0];
                faceZ = face[1];
            }
        }
        if (faceX == 0 && faceZ == 0)
            return null;

        double x = faceX != 0 ? (faceX < 0 ? cellX : cellX + 1) : Mth.clamp(toX, cellX + 0.25, cellX + 0.75);
        double z = faceZ != 0 ? (faceZ < 0 ? cellZ : cellZ + 1) : Mth.clamp(toZ, cellZ + 0.25, cellZ + 0.75);
        return new Print(x, y + WALL_LIFT, z, yaw, left, faceX, faceZ, variant);
    }

    private static int variant(long seed, int index)
    {
        return (int) Math.floorMod(seed * 31 + index * 0x9E3779B97F4A7C15L >>> 33, 2L);
    }
}
