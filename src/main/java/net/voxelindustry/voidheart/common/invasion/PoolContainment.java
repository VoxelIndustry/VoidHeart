package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import java.util.Collection;

/**
 * A breach's acid never touches water: no block of it has water beside it, under it or over it. A pool is dug only where its cells and theirs beside
 * them lie dry, and a pool found touching water, as one dug into the sea before breaches knew of it, is drained. Pure, so it is unit tested.
 */
public final class PoolContainment
{
    private static final int[][] AROUND = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 }, { 0, -1, 0 }, { 0, 1, 0 } };

    /**
     * Whether a block holds water, as the world or a plan has it.
     */
    @FunctionalInterface
    public interface WaterProbe
    {
        boolean water(int x, int y, int z);
    }

    private PoolContainment()
    {
    }

    /**
     * Whether a cell of a height grid may hold a pool: neither it nor any cell beside it is wet, so no acid in it stands against water.
     */
    public static boolean dry(boolean[] wet, int size, int cell)
    {
        if (wet[cell])
            return false;
        int x = cell % size, z = cell / size;
        return (x <= 0 || !wet[cell - 1]) && (x >= size - 1 || !wet[cell + 1]) && (z <= 0 || !wet[cell - size]) && (z >= size - 1 || !wet[cell + size]);
    }

    /**
     * Whether any block of acid has water beside it, under it or over it, other than more of the same acid.
     */
    public static boolean touchesWater(Collection<BlockPos> acid, WaterProbe probe)
    {
        var own = new LongOpenHashSet(acid.size());
        for (var pos : acid)
            own.add(pos.asLong());
        for (var pos : acid)
        {
            for (var side : AROUND)
            {
                int x = pos.getX() + side[0], y = pos.getY() + side[1], z = pos.getZ() + side[2];
                if (!own.contains(BlockPos.asLong(x, y, z)) && probe.water(x, y, z))
                    return true;
            }
        }
        return false;
    }
}
