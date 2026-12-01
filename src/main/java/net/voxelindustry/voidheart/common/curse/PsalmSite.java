package net.voxelindustry.voidheart.common.curse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * Where the psalm lays its plot: a strip of level ground a few blocks from the player with room above it, running away from them so its headstone stands at
 * the far end. The server only asks whether one exists; the client picks one out of the player's view.
 */
public final class PsalmSite
{
    public static final int MIN_DISTANCE = 5;
    public static final int MAX_DISTANCE = 9;
    // Two cells of mound, then the headstone's
    public static final int LENGTH       = 3;

    private static final int    HIGHER         = 2;
    private static final int    LOWER          = 3;
    private static final int    DIRECTIONS     = 24;
    private static final double OUT_OF_VIEW    = Math.toRadians(80);

    public interface Terrain
    {
        boolean standsOn(int x, int y, int z);

        boolean open(int x, int y, int z);
    }

    /**
     * @param x the cell nearest the player, at the height of the air above the ground; the plot runs from it along {@code stepX, stepZ}
     */
    public record Plot(int x, int y, int z, int stepX, int stepZ)
    {
        public double centerX()
        {
            return x + 0.5 + stepX * (LENGTH - 1) / 2.0;
        }

        public double centerZ()
        {
            return z + 0.5 + stepZ * (LENGTH - 1) / 2.0;
        }

        public BlockPos headstone()
        {
            return new BlockPos(x + stepX * (LENGTH - 1), y, z + stepZ * (LENGTH - 1));
        }
    }

    private PsalmSite()
    {
    }

    public static Terrain terrainOf(BlockGetter level)
    {
        var pos = new BlockPos.MutableBlockPos();
        return new Terrain()
        {
            @Override
            public boolean standsOn(int x, int y, int z)
            {
                var state = level.getBlockState(pos.set(x, y, z));
                return state.getFluidState().isEmpty() && state.isFaceSturdy(level, pos, Direction.UP);
            }

            @Override
            public boolean open(int x, int y, int z)
            {
                var state = level.getBlockState(pos.set(x, y, z));
                return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
            }
        };
    }

    /**
     * A plot around the player at the given feet position, looked for in an order the seed shuffles. With {@code outOfView}, only behind or beside the way
     * they look.
     */
    public static @Nullable Plot find(Terrain terrain, double feetX, double feetY, double feetZ, float yaw, boolean outOfView, long seed)
    {
        var candidates = new ArrayList<int[]>();
        double lookX = -Mth.sin(yaw * Mth.DEG_TO_RAD);
        double lookZ = Mth.cos(yaw * Mth.DEG_TO_RAD);
        for (int distance = MIN_DISTANCE; distance <= MAX_DISTANCE; distance++)
            for (int i = 0; i < DIRECTIONS; i++)
            {
                double angle = Math.PI * 2 * i / DIRECTIONS;
                double dirX = Math.cos(angle);
                double dirZ = Math.sin(angle);
                if (outOfView && Math.acos(Mth.clamp(dirX * lookX + dirZ * lookZ, -1, 1)) < OUT_OF_VIEW)
                    continue;
                candidates.add(new int[] {Mth.floor(feetX + dirX * distance), Mth.floor(feetZ + dirZ * distance)});
            }

        var random = RandomSource.create(seed);
        for (int i = candidates.size() - 1; i > 0; i--)
        {
            int j = random.nextInt(i + 1);
            var swap = candidates.get(i);
            candidates.set(i, candidates.get(j));
            candidates.set(j, swap);
        }

        int feet = Mth.floor(feetY);
        for (var cell : candidates)
        {
            double awayX = cell[0] + 0.5 - feetX;
            double awayZ = cell[1] + 0.5 - feetZ;
            int stepX = Math.abs(awayX) >= Math.abs(awayZ) ? (int) Math.signum(awayX) : 0;
            int stepZ = stepX == 0 ? (int) Math.signum(awayZ) : 0;
            var plot = highestFitting(terrain, cell[0], feet, cell[1], stepX, stepZ);
            if (plot != null)
                return plot;
        }
        return null;
    }

    static @Nullable Plot highestFitting(Terrain terrain, int x, int feet, int z, int stepX, int stepZ)
    {
        for (int y = feet + HIGHER; y >= feet - LOWER; y--)
        {
            boolean fits = true;
            for (int i = 0; i < LENGTH && fits; i++)
                fits = stands(terrain, x + stepX * i, y, z + stepZ * i);
            if (fits)
                return new Plot(x, y, z, stepX, stepZ);
        }
        return null;
    }

    // The air just above the ground in this column near the player's feet, or Integer.MIN_VALUE
    public static int ground(Terrain terrain, int x, int feet, int z)
    {
        for (int y = feet + HIGHER; y >= feet - LOWER; y--)
        {
            if (stands(terrain, x, y, z))
                return y;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean stands(Terrain terrain, int x, int y, int z)
    {
        return terrain.standsOn(x, y - 1, z) && terrain.open(x, y, z) && terrain.open(x, y + 1, z);
    }
}
