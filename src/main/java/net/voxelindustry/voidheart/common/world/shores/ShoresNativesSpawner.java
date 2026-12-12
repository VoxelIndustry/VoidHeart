package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

/** Stands a chunk's share of its dominion's natives by and in their wrecks, once, as the chunk first generates ({@link ShoresNatives}). */
public final class ShoresNativesSpawner
{
    private ShoresNativesSpawner()
    {
    }

    static void spawn(WorldGenRegion region)
    {
        var chunk = region.getCenter();
        int dominion = VoidShores.dominionAt(chunk.getMiddleBlockX());
        if (dominion < 0)
            return;
        var plan = ShoresPlan.of(region.getSeed());
        for (var stand : plan.natives(dominion).inChunk(chunk.x(), chunk.z()))
        {
            if (stand.kind() == ShoresNatives.Kind.WRECKBOUND)
            {
                standBound(region, stand, plan.wrecks(dominion).wrecks().get(stand.wreck()));
                continue;
            }
            var gleaner = VoidHeartEntities.GLEANER.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
            if (gleaner == null)
                continue;
            var pos = new BlockPos(stand.x(), stand.y(), stand.z());
            gleaner.snapTo(stand.x() + 0.5, stand.y(), stand.z() + 0.5, stand.yaw(), 0);
            gleaner.setYHeadRot(stand.yaw());
            gleaner.setYBodyRot(stand.yaw());
            gleaner.setPersistenceRequired();
            gleaner.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            gleaner.setHome(pos);
            region.addFreshEntity(gleaner);
        }
    }

    private static void standBound(WorldGenRegion region, ShoresNatives.Stand stand, ShoresWreck wreck)
    {
        var bound = VoidHeartEntities.WRECKBOUND.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
        if (bound == null)
            return;
        var pos = new BlockPos(stand.x(), stand.y(), stand.z());
        bound.snapTo(stand.x() + 0.5, stand.y(), stand.z() + 0.5, stand.yaw(), 0);
        bound.setYHeadRot(stand.yaw());
        bound.setYBodyRot(stand.yaw());
        bound.setPersistenceRequired();
        bound.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        bound.bindTo(wreck, pos);
        region.addFreshEntity(bound);
    }
}
