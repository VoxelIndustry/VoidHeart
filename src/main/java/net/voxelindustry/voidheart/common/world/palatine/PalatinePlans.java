package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * Cell plans by key ({@link Palatine#key}) and node, kept while they're in use. The chunk writer and the knitting walls read the halls
 * through here; the horizon plans its cells itself, so as not to push out the cells the server is writing.
 */
public final class PalatinePlans
{
    private static final int CACHE_SIZE = 64;

    private record Key(long key, NodePos node)
    {
    }

    private static final Cache<Key, CellPlan> PLANS = CacheBuilder.newBuilder().maximumSize(CACHE_SIZE).build();

    private PalatinePlans()
    {
    }

    public static void clear()
    {
        PLANS.invalidateAll();
        PalatineReach.clear();
        HallInterior.clear();
    }

    public static CellPlan get(long key, NodePos node)
    {
        try
        {
            return PLANS.get(new Key(key, node), () -> VolumePlan.cell(key, node));
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException("Could not plan the cell at " + node, e.getCause());
        }
    }

    /** The plans of every cell within so far of a place along either axis, up to a cell's width, its own among them. */
    public static List<CellPlan> around(long key, int x, int z, int reach)
    {
        var plans = new ArrayList<CellPlan>();
        var low = NodePos.containing(x - reach, z - reach);
        var high = NodePos.containing(x + reach, z + reach);
        for (int nodeZ = low.j(); nodeZ <= high.j(); nodeZ++)
        {
            for (int nodeX = low.i(); nodeX <= high.i(); nodeX++)
                plans.add(get(key, new NodePos(nodeX, nodeZ)));
        }
        return plans;
    }

    /** Writes the chunk whose lowest corner is at blockX, blockZ into a buffer laid out by {@link CellPlan#index}. */
    public static void paintChunk(long key, int blockX, int blockZ, byte[] column)
    {
        get(key, NodePos.containing(blockX, blockZ)).paintChunk(blockX, blockZ, column);
    }

    public static PalatineMaterial materialAt(long key, int x, int y, int z)
    {
        if (y < Palatine.MIN_Y || y > Palatine.MAX_Y)
            return PalatineMaterial.AIR;
        return get(key, NodePos.containing(x, z)).materialAt(x, y, z);
    }
}
