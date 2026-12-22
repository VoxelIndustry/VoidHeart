package net.voxelindustry.voidheart.common.world.palatine;

import java.util.function.Predicate;

/**
 * A figure of living metal standing upright in a sleepers' court's alcove or beside a sealed door's wicket: a robe three wide, two deep and six high
 * under a head one wide and two high. Pure.
 *
 * @param x  the middle of its front, the layer nearest whoever stands before it
 * @param dx which way it faces, one of {@code dx} and {@code dz} 1 or -1 and the other 0
 * @param door whether it stands by a sealed door, rather than in an alcove
 */
public record Sleeper(int x, int y, int z, int dx, int dz, boolean door)
{
    /** Its height, its robe's height, and how far its robe reaches to either side of its middle. */
    public static final int HEIGHT = 8;
    public static final int ROBE = 6;
    public static final int ASIDE = 1;
    public static final int DEEP = 2;

    @FunctionalInterface
    public interface Cell
    {
        void at(int x, int y, int z);
    }

    /** Every block of it. */
    public void cells(Cell cell)
    {
        for (int up = 0; up < HEIGHT; up++)
        {
            int aside = up < ROBE ? ASIDE : 0;
            for (int a = -aside; a <= aside; a++)
            {
                for (int back = 0; back < DEEP; back++)
                    cell.at(x - dz * a - dx * back, y + up, z + dx * a - dz * back);
            }
        }
    }

    public boolean holds(int blockX, int blockY, int blockZ)
    {
        int up = blockY - y;
        int back = -((blockX - x) * dx + (blockZ - z) * dz);
        int aside = Math.abs((blockX - x) * dz - (blockZ - z) * dx);
        return up >= 0 && up < HEIGHT && back >= 0 && back < DEEP && aside <= (up < ROBE ? ASIDE : 0);
    }

    /** Whether every block of it is so. */
    public boolean all(Predicate<int[]> so)
    {
        boolean[] every = { true };
        cells((cx, cy, cz) -> every[0] = every[0] && so.test(new int[] { cx, cy, cz }));
        return every[0];
    }

    /** The middle of its foot, between its two layers. */
    public double middleX()
    {
        return x + 0.5 - dx * 0.5;
    }

    public double middleZ()
    {
        return z + 0.5 - dz * 0.5;
    }

    /** The way it faces, in degrees as an entity's. */
    public float yaw()
    {
        return dz > 0 ? 0 : dx < 0 ? 90 : dz < 0 ? 180 : -90;
    }

    /** How far a point lies from the middle of its foot. */
    public double distance(double atX, double atY, double atZ)
    {
        double ex = atX - middleX(), ey = atY - y, ez = atZ - middleZ();
        return Math.sqrt(ex * ex + ey * ey + ez * ez);
    }
}
