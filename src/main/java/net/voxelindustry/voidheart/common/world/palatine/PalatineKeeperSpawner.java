package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;

/** Stands a chunk's share of the palatine halls' keepers at their posts, once, as the chunk first generates ({@link PalatinePosts}). */
final class PalatineKeeperSpawner
{
    private PalatineKeeperSpawner()
    {
    }

    static void spawn(WorldGenRegion region)
    {
        var chunk = region.getCenter();
        int middleX = chunk.getMiddleBlockX(), middleZ = chunk.getMiddleBlockZ();
        for (var post : PalatinePosts.of(Palatine.key(region.getSeed()), NodePos.containing(middleX, middleZ)))
        {
            if (post.x() >> 4 != chunk.x() || post.z() >> 4 != chunk.z())
                continue;
            var pos = new BlockPos(post.x(), post.y(), post.z());
            if (post.kind() == PalatinePosts.Kind.VERGER)
            {
                var verger = KeeperContent.VERGER.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                if (verger == null)
                    continue;
                verger.snapTo(post.x(), post.y(), post.z(), 0, 0);
                verger.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                region.addFreshEntity(verger);
                continue;
            }
            if (post.kind() == PalatinePosts.Kind.NIGHTJAR)
            {
                var nightjar = KeeperContent.NIGHTJAR.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                if (nightjar == null)
                    continue;
                nightjar.snapTo(post.x() + 0.5, post.y(), post.z() + 0.5, post.yaw(), 90);
                nightjar.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                region.addFreshEntity(nightjar);
                continue;
            }
            var bearer = KeeperContent.PALLBEARER.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
            if (bearer == null)
                continue;
            bearer.snapTo(post.x() + 0.5, post.y(), post.z() + 0.5, post.yaw(), 0);
            bearer.setYHeadRot(post.yaw());
            bearer.setYBodyRot(post.yaw());
            bearer.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            bearer.setHome(pos);
            region.addFreshEntity(bearer);
        }
    }
}
