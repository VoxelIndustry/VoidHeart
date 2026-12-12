package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/**
 * Raises a bile tentacle beside each standing rib's tether once every rib stands, under the raft, one to a tether, a few blocks down in the water beside
 * it. One cut down waits before growing back, as a pool's does.
 */
public final class TetherTentacles
{
    // How far out from a rib's root the water beside its tether lies, its trunk being a block wide each way
    private static final int BESIDE = 2;

    private TetherTentacles()
    {
    }

    /**
     * @param force whether to ignore the wait, for review
     * @return how many rose
     */
    static int tick(ServerLevel level, Breach breach, Int2LongOpenHashMap regrowAt, boolean force)
    {
        if (breach.ribs() < InvasionBalance.RIBS)
            return 0;
        var core = breach.core();
        int risen = 0;
        for (int rib = 0; rib < breach.ribs(); rib++)
        {
            if (breach.siege().isBroken(rib))
                continue;
            int pool = BileTentacle.tetherPool(rib);
            if (!force && level.getGameTime() < regrowAt.getOrDefault(pool, Long.MIN_VALUE))
                continue;
            var root = RibPlan.root(rib, breach.yaw(), breach.seed());
            var trunk = core.offset(root[0], -1 - InvasionBalance.TETHER_TENTACLE_DEPTH, root[1]);
            if (!level.isLoaded(trunk) || !level.getBlockState(trunk).is(InvasionContent.RIB_SINEW))
                continue;
            if (standing(level, breach, pool, trunk))
                continue;
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var spot = trunk.relative(side, BESIDE);
                if (level.isLoaded(spot) && BreachTethers.isWater(level.getBlockState(spot)) && level.getBlockState(spot.relative(side.getOpposite())).is(InvasionContent.RIB_SINEW))
                {
                    BileTentacle.riseAtTether(level, spot, breach, rib);
                    risen++;
                    break;
                }
            }
        }
        return risen;
    }

    private static boolean standing(ServerLevel level, Breach breach, int pool, BlockPos trunk)
    {
        return !level.getEntitiesOfClass(BileTentacle.class, new AABB(trunk).inflate(BESIDE + 2), found -> found.isAlive() && found.heldBy(breach)
                && found.pool() == pool && found.mood() != BileTentacle.Mood.SINKING).isEmpty();
    }
}
