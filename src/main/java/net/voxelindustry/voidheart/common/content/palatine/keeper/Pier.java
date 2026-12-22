package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import org.jspecify.annotations.Nullable;

/**
 * One of the halls' piers under a hung floor, standing clear enough all round for a Verger to coil on it. Pure and unit tested.
 *
 * @param x    the middle of the pier, on the grid the halls lay them on
 * @param base the feet's height on the floor it stands on, or the lowest a Verger would go on one that has none
 * @param top  the height of the deck over it, or as far up as a Verger would go
 */
public record Pier(int x, int z, int base, int top)
{
    /** The ways to the piers beside it on their grid. */
    static final int[][] SIDES = { { 1, 0 }, { 0, 1 }, { -1, 0 }, { 0, -1 } };

    private static final int HALF = 3;
    /** What must be clear round it, from its own faces out past the body coiled there. */
    private static final double[] CLEAR = { 4.6, 6.4, 8.2 };
    private static final int TURNS = 12;
    private static final int TALLEST = 34;
    private static final int SHORTEST = 24;
    /** How far under the height asked for it goes where no floor ends it. */
    private static final int UNDER = 14;
    /** How much higher or lower the foot of the next pier may be for it to go over there. */
    private static final int LEVEL = 4;

    public PierTrack track()
    {
        return new PierTrack(x, z, base + VergerBalance.THICK / 2 + 0.5, top - VergerBalance.THICK / 2 - 0.5);
    }

    public double distance(double atX, double atZ)
    {
        return Math.hypot(atX - x, atZ - z);
    }

    /** The grid line nearest a coordinate. */
    public static int gridNear(double coordinate)
    {
        return (int) Math.round(coordinate / Palatine.DECK_PIER_GRID) * Palatine.DECK_PIER_GRID;
    }

    /**
     * The stretch of the pier on this point of the grid round a height, from the floor it stands on there or, where it goes on down into the abyss, from
     * a little under that height, or null if none stands there clear.
     */
    public static @Nullable Pier at(HallGround ground, int x, int z, double y)
    {
        int from = (int) Math.floor(y) + 5;
        if (!holds(ground, x, from, z))
            return null;
        int base = from;
        while (base > from - 5 - UNDER && holds(ground, x, base - 1, z))
            base--;
        int top = from + 1;
        while (top < base + TALLEST && holds(ground, x, top, z))
            top++;
        return top - base < SHORTEST ? null : new Pier(x, z, base, top);
    }

    /** Whether the foot of another is near enough the height of this one's for a Verger to lie along the floor between them. */
    public boolean levelWith(Pier to)
    {
        return Math.abs(to.base - base) <= LEVEL;
    }

    /** Whether it stands on a floor somebody could walk up to it on. */
    public boolean onFloor(HallGround ground)
    {
        for (int side = 0; side < 4; side++)
        {
            if (Double.isNaN(ground.groundNear(x + 0.5 + (side == 0 ? 7 : side == 1 ? -7 : 0), base, z + 0.5 + (side == 2 ? 7 : side == 3 ? -7 : 0), 1)))
                return false;
        }
        return true;
    }

    private static boolean holds(HallGround ground, int x, int y, int z)
    {
        return stands(ground, x, y, z) && clear(ground, x, y, z);
    }

    private static boolean stands(HallGround ground, int x, int y, int z)
    {
        return ground.solid(x, y, z) && ground.solid(x - HALF, y, z - HALF) && ground.solid(x + HALF - 1, y, z - HALF)
                && ground.solid(x - HALF, y, z + HALF - 1) && ground.solid(x + HALF - 1, y, z + HALF - 1);
    }

    private static boolean clear(HallGround ground, int x, int y, int z)
    {
        for (double out : CLEAR)
        {
            for (int turn = 0; turn < TURNS; turn++)
            {
                double angle = turn * Math.PI * 2 / TURNS;
                if (ground.solid((int) Math.floor(x + Math.cos(angle) * out), y, (int) Math.floor(z + Math.sin(angle) * out)))
                    return false;
            }
        }
        return true;
    }
}
