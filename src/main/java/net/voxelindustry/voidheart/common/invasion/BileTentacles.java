package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;

/**
 * Raises bile tentacles in a breach's pools once all its ribs stand: one at a time a pool, every so often, up to as many as its size allows, each where
 * none other stands beside it ({@link BileTentacleRoots}). A pool whose tentacle was cut down waits before growing another.
 */
public final class BileTentacles
{
    private BileTentacles()
    {
    }

    /**
     * @param regrowAt when each pool, by its tentacle's index, may grow again after one was cut down
     * @param force    whether to ignore the wait and raise all a pool holds at once, for review
     * @return how many rose
     */
    static int tick(ServerLevel level, Breach breach, Int2LongOpenHashMap regrowAt, boolean force)
    {
        if (breach.ribs() < InvasionBalance.RIBS)
            return 0;
        int risen = 0;
        var pools = breach.tentacles();
        for (int pool = 0; pool < pools.size(); pool++)
        {
            var tentacle = pools.get(pool);
            if (tentacle.stage() != Tentacle.Stage.DONE || tentacle.fill().isEmpty())
                continue;
            if (!force && level.getGameTime() < regrowAt.getOrDefault(pool, Long.MIN_VALUE))
                continue;
            int cap = BileTentacleRoots.capFor(tentacle.fill().size());
            do
            {
                var existing = standing(level, breach, pool, tentacle);
                if (existing.size() >= cap)
                    break;
                var spot = spot(level, tentacle, existing);
                if (spot == null)
                    break;
                BileTentacle.rise(level, spot, breach.node(), pool);
                risen++;
            }
            while (force);
        }
        return risen;
    }

    private static ArrayList<int[]> standing(ServerLevel level, Breach breach, int pool, Tentacle tentacle)
    {
        var roots = new ArrayList<int[]>();
        for (var other : level.getEntitiesOfClass(BileTentacle.class, bounds(tentacle).inflate(2),
                found -> found.isAlive() && found.node() == breach.node() && found.pool() == pool && found.mood() != BileTentacle.Mood.SINKING))
        {
            var at = other.blockPosition();
            roots.add(new int[] { at.getX(), at.getY(), at.getZ() });
        }
        return roots;
    }

    private static BlockPos spot(ServerLevel level, Tentacle tentacle, ArrayList<int[]> existing)
    {
        var cells = new ArrayList<>(tentacle.fill());
        net.minecraft.util.Util.shuffle(cells, level.getRandom());
        for (var cell : cells)
        {
            if (!level.isLoaded(cell))
                continue;
            var state = level.getBlockState(cell);
            if (!state.is(InvasionContent.BREACH_ACID) || !state.getFluidState().isSource())
                continue;
            // A tentacle rises from the surface, so only where open air stands over it, not more acid nor a block laid over the pool
            var above = level.getBlockState(cell.above());
            if (above.is(InvasionContent.BREACH_ACID) || !above.getCollisionShape(level, cell.above()).isEmpty())
                continue;
            if (BileTentacleRoots.apart(cell.getX(), cell.getY(), cell.getZ(), existing))
                return cell;
        }
        return null;
    }

    private static AABB bounds(Tentacle tentacle)
    {
        var first = tentacle.fill().getFirst();
        int minX = first.getX(), minY = first.getY(), minZ = first.getZ(), maxX = minX, maxY = minY, maxZ = minZ;
        for (var cell : tentacle.fill())
        {
            minX = Math.min(minX, cell.getX());
            minY = Math.min(minY, cell.getY());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxY = Math.max(maxY, cell.getY());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 2, maxZ + 1);
    }
}
