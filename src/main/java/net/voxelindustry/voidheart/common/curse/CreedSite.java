package net.voxelindustry.voidheart.common.curse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

/**
 * A dark stretch of wall a little way off, in plain sight of the player and tall enough for a door: two blocks of wall with two blocks of open dark air
 * before them, standing on a floor.
 */
public final class CreedSite
{
    public static final int NEAREST  = 6;
    public static final int FARTHEST = 14;

    private static final int    HEADINGS = 16;
    private static final double STEP     = 0.2;

    private CreedSite()
    {
    }

    public interface Terrain
    {
        /** A whole solid block. */
        boolean wall(int x, int y, int z);

        /** Nothing to bump into. */
        boolean open(int x, int y, int z);

        /** Something to stand on. */
        boolean floor(int x, int y, int z);

        boolean dark(int x, int y, int z);
    }

    /**
     * @param x the lower block of the wall the door is set in
     * @param faceX one step from the wall to the air before it
     */
    public record Site(int x, int y, int z, int faceX, int faceZ)
    {
        public int airX()
        {
            return x + faceX;
        }

        public int airZ()
        {
            return z + faceZ;
        }

        /** The middle of the doorway, on the wall's face. */
        public double doorX()
        {
            return x + 0.5 + faceX * 0.5;
        }

        public double doorY()
        {
            return y + 1;
        }

        public double doorZ()
        {
            return z + 0.5 + faceZ * 0.5;
        }

        public Direction face()
        {
            return Direction.getNearest(faceX, 0, faceZ, Direction.NORTH);
        }
    }

    public static Terrain terrainOf(Level level)
    {
        var pos = new BlockPos.MutableBlockPos();
        return new Terrain()
        {
            @Override
            public boolean wall(int x, int y, int z)
            {
                var state = level.getBlockState(pos.set(x, y, z));
                return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(level, pos);
            }

            @Override
            public boolean open(int x, int y, int z)
            {
                var state = level.getBlockState(pos.set(x, y, z));
                return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
            }

            @Override
            public boolean floor(int x, int y, int z)
            {
                var state = level.getBlockState(pos.set(x, y, z));
                return state.getFluidState().isEmpty() && state.isFaceSturdy(level, pos, Direction.UP);
            }

            @Override
            public boolean dark(int x, int y, int z)
            {
                return level.isLoaded(pos.set(x, y, z)) && level.getMaxLocalRawBrightness(pos) <= CurseKind.DARK;
            }
        };
    }

    /**
     * A site seen from the given eye, looked for along headings in an order the seed shuffles.
     */
    public static @Nullable Site find(Terrain terrain, double eyeX, double feetY, double eyeZ, long seed)
    {
        var headings = new ArrayList<Integer>();
        for (int heading = 0; heading < HEADINGS; heading++)
            headings.add(heading);
        Collections.shuffle(headings, new Random(seed));
        int feet = (int) Math.floor(feetY + 1.0E-3);
        for (int heading : headings)
        {
            double angle = heading * Math.PI * 2 / HEADINGS;
            var site = along(terrain, eyeX, feet, eyeZ, Math.cos(angle), Math.sin(angle));
            if (site != null)
                return site;
        }
        return null;
    }

    /**
     * Walks out at head height until something stops the eye, and makes a doorway of it when it is a wall at the right distance.
     */
    private static @Nullable Site along(Terrain terrain, double eyeX, int feet, double eyeZ, double dx, double dz)
    {
        int head = feet + 1;
        int lastX = (int) Math.floor(eyeX);
        int lastZ = (int) Math.floor(eyeZ);
        for (double distance = STEP; distance <= FARTHEST + 1; distance += STEP)
        {
            int x = (int) Math.floor(eyeX + dx * distance);
            int z = (int) Math.floor(eyeZ + dz * distance);
            if (x == lastX && z == lastZ)
                continue;
            if (terrain.open(x, head, z))
            {
                // Corners cut diagonally would let the eye through walls it can't see past
                if (x != lastX && z != lastZ && !terrain.open(x, head, lastZ) && !terrain.open(lastX, head, z))
                    return null;
                lastX = x;
                lastZ = z;
                continue;
            }
            if (Math.abs(x - lastX) + Math.abs(z - lastZ) != 1 || distance < NEAREST || distance > FARTHEST)
                return null;
            int faceX = lastX - x;
            int faceZ = lastZ - z;
            for (int bottom : new int[] { feet, feet + 1, feet - 1 })
                if (doorway(terrain, x, bottom, z, lastX, lastZ))
                    return new Site(x, bottom, z, faceX, faceZ);
            return null;
        }
        return null;
    }

    private static boolean doorway(Terrain terrain, int x, int y, int z, int airX, int airZ)
    {
        return terrain.wall(x, y, z) && terrain.wall(x, y + 1, z)
                && terrain.open(airX, y, airZ) && terrain.open(airX, y + 1, airZ)
                && terrain.floor(airX, y - 1, airZ)
                && terrain.dark(airX, y, airZ) && terrain.dark(airX, y + 1, airZ);
    }
}
