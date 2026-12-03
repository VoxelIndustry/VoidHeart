package net.voxelindustry.voidheart.common.invasion;

import java.util.List;

/**
 * Where bile tentacles may rise in a pool: as many as its size allows, each in a block of acid with no other tentacle in any of the eight around it, so
 * no two ever stand side by side. Pure, so it is unit tested.
 */
public final class BileTentacleRoots
{
    private BileTentacleRoots()
    {
    }

    /**
     * How many tentacles a pool of this many blocks of acid holds.
     */
    public static int capFor(int volume)
    {
        if (volume <= 0)
            return 0;
        return Math.max(1, Math.min(InvasionBalance.BILE_TENTACLE_MAX, volume / InvasionBalance.BILE_TENTACLE_PER_VOLUME));
    }

    /**
     * Whether a tentacle may rise at a spot: none of the others stands in it or beside it, diagonals included.
     *
     * @param others the others' spots, as x, y, z
     */
    public static boolean apart(int x, int y, int z, List<int[]> others)
    {
        for (var other : others)
            if (Math.abs(other[0] - x) <= 1 && Math.abs(other[2] - z) <= 1 && Math.abs(other[1] - y) <= 1)
                return false;
        return true;
    }
}
