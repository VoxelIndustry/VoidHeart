package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

/**
 * Stands a chunk's share of its muster's army at its posts and its captives in its pens, once, as the chunk first generates ({@link ShoresArmy}).
 */
public final class ShoresArmySpawner
{
    private ShoresArmySpawner()
    {
    }

    static void spawn(WorldGenRegion region)
    {
        var chunk = region.getCenter();
        int dominion = VoidShores.dominionAt(chunk.getMiddleBlockX());
        if (dominion < 0)
            return;
        var army = ShoresPlan.of(region.getSeed()).army(dominion);
        if (army == null)
            return;
        for (var post : army.inChunk(chunk.x(), chunk.z()))
        {
            var taken = VoidHeartEntities.TAKEN.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
            if (taken == null)
                continue;
            var pos = new BlockPos(post.x(), post.y(), post.z());
            taken.snapTo(post.x() + 0.5, post.y(), post.z() + 0.5, post.yaw(), 0);
            taken.setYHeadRot(post.yaw());
            taken.setYBodyRot(post.yaw());
            taken.setPersistenceRequired();
            taken.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            taken.setOrigin(post.origin(), post.secondWeapon());
            taken.setPost(pos, post.yaw());
            region.addFreshEntity(taken);
        }

        var captives = army.captives();
        for (int number = 0; number < captives.size(); number++)
        {
            var held = captives.get(number);
            if (!held.inChunk(chunk.x(), chunk.z()))
                continue;
            var captive = VoidHeartEntities.CAPTIVE.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
            if (captive == null)
                continue;
            int[] pen = muster(region, dominion).pits().get(held.pit());
            captive.snapTo(held.x() + 0.5, held.y(), held.z() + 0.5, held.yaw(), 0);
            captive.setYHeadRot(held.yaw());
            captive.setYBodyRot(held.yaw());
            captive.setPersistenceRequired();
            captive.setOrigin(held.origin());
            captive.hold(dominion, number, new BlockPos(pen[0], pen[1], pen[2]));
            region.addFreshEntity(captive);
        }
    }

    private static ShoresMuster muster(WorldGenRegion region, int dominion)
    {
        return ShoresPlan.of(region.getSeed()).muster(dominion);
    }
}
