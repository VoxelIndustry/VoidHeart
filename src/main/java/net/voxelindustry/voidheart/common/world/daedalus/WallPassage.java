package net.voxelindustry.voidheart.common.world.daedalus;

/**
 * The way a roused mob parts the stone toward its quarry, a block at a time: along the longer of the two level ways, rising or sinking a block
 * with each step while the quarry is higher or lower, so the passage it leaves is a stair it can climb rather than a shaft. Each step opens the
 * column it steps into, from its new feet to the top of its body, and when it rises the block over its head too, to jump through.
 */
public final class WallPassage
{
    private WallPassage()
    {
    }

    /** A step: one block along x or z, and a block up, down or level. */
    public record Step(int dx, int dy, int dz)
    {
    }

    /**
     * @param x y z   the block the mob stands in, at its feet
     * @param tx ty tz the block its quarry stands in
     * @return the next step toward the quarry, or null once level with it in the same block
     */
    public static Step next(int x, int y, int z, int tx, int ty, int tz)
    {
        int ox = tx - x;
        int oy = ty - y;
        int oz = tz - z;
        int dy = Integer.signum(oy);
        if (ox == 0 && oz == 0 && dy == 0)
            return null;
        if (Math.abs(ox) <= 1 && Math.abs(oz) <= 1 && (Math.abs(oy) > 1 || ox == 0 && oz == 0))
        {
            // Over or under it: a stair needs a way to climb along, so it winds round the square of four columns from the quarry's to the south
            // east, turning a quarter with each block of height; each column comes round again only four blocks higher or lower
            if (x < tx)
                return new Step(1, dy, 0);
            if (z < tz)
                return new Step(0, dy, 1);
            boolean east = x > tx;
            boolean south = z > tz;
            int way = dy > 0
                      ? !east && !south ? Compass.EAST : east && !south ? Compass.SOUTH : east ? Compass.WEST : Compass.NORTH
                      : !east && !south ? Compass.SOUTH : !east ? Compass.EAST : south ? Compass.NORTH : Compass.WEST;
            return new Step(Compass.dx(way), dy, Compass.dz(way));
        }
        if (Math.abs(ox) >= Math.abs(oz))
            return new Step(Integer.signum(ox), dy, 0);
        return new Step(0, dy, Integer.signum(oz));
    }

    /**
     * The heights to open in the column stepped into, relative to the mob's feet before the step: from its new feet up through its body. Sinking,
     * it walks in at its old height before it drops, so the column opens up to the top of its body as it stands now too.
     *
     * @param height how many blocks tall the mob is, rounded up
     * @return the lowest and highest heights to open, inclusive
     */
    public static int[] opened(Step step, int height)
    {
        return new int[] { step.dy(), Math.max(step.dy(), 0) + height - 1 };
    }

    /**
     * @return whether the block over the mob's head, where it stands now, must open too: when it rises, to jump through
     */
    public static boolean opensHeadroom(Step step)
    {
        return step.dy() > 0;
    }
}
