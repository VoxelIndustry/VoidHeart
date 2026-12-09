package net.voxelindustry.voidheart.common.energy.spike;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.CollectorDraw;

/**
 * Contravoid, gathered by collectors attuned to it with an azurium shard from a spike bleeding a tainted node. Drawn like Suffering, through CollectorDraw.
 */
public final class ContravoidHarvest
{
    private ContravoidHarvest()
    {
    }

    /**
     * Fills the nearest Contravoid collectors in range first, what one has no room for goes to the next. What none takes is lost.
     *
     * @return amount the collectors took in
     */
    public static int emit(ServerLevel level, BlockPos source, int amount)
    {
        return CollectorDraw.emit(level, source, LeySpikeBalance.CONTRAVOID_RANGE, EssenceRegistry.CONTRAVOID, amount);
    }
}
