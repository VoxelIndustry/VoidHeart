package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenSeat;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;

import java.util.LinkedHashSet;

/** Stands a chunk's share of the palatine halls' keepers and their foot soldiers at their posts, once, as the chunk first generates ({@link PalatinePosts}). */
final class PalatineKeeperSpawner
{
    /** How far from its post one may be set down: a Gisant in the middle of its figure, a Handmaiden's body behind its stain. */
    private static final int OFF_POST = 4;

    private PalatineKeeperSpawner()
    {
    }

    static void spawn(WorldGenRegion region)
    {
        var chunk = region.getCenter();
        long key = Palatine.key(region.getSeed());
        var nodes = new LinkedHashSet<NodePos>();
        for (int x : new int[] { chunk.getMinBlockX() - OFF_POST, chunk.getMaxBlockX() + OFF_POST })
        {
            for (int z : new int[] { chunk.getMinBlockZ() - OFF_POST, chunk.getMaxBlockZ() + OFF_POST })
                nodes.add(NodePos.containing(x, z));
        }
        for (var node : nodes)
            spawn(region, key, node);
    }

    private static void spawn(WorldGenRegion region, long key, NodePos node)
    {
        var chunk = region.getCenter();
        if (PalatineReserve.holds(node))
            return;
        for (var site : PalatinePlans.get(key, node).sites)
        {
            var walker = site.walker();
            // A site lies in every cell its fields reach, and its walker in one of them
            if (walker == null || !NodePos.containing(walker.x(), walker.z()).equals(node) || walker.x() >> 4 != chunk.x() || walker.z() >> 4 != chunk.z() || MendedSites.MENDED.test(site.id()))
                continue;
            var dragoon = VoidHeartEntities.KERNACIAN_DRAGOON.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
            if (dragoon == null)
                continue;
            var at = new BlockPos(walker.x(), walker.y(), walker.z());
            var pylon = site.pylons().getFirst();
            // Its back to the pylon it guards
            float yaw = (float) Math.toDegrees(Math.atan2(pylon.x() - walker.x(), walker.z() - pylon.z()));
            dragoon.snapTo(walker.x() + 0.5, walker.y(), walker.z() + 0.5, yaw, 0);
            dragoon.finalizeSpawn(region, region.getCurrentDifficultyAt(at), EntitySpawnReason.STRUCTURE, null);
            dragoon.guard(at, yaw);
            dragoon.setPersistenceRequired();
            region.addFreshEntity(dragoon);
        }
        long pair = 0;
        for (var post : PalatinePosts.of(key, node))
        {
            // The second of two Gisants follows the first, wherever each stands
            if (post.kind() == PalatinePosts.Kind.GISANT && post.run() > 0)
                pair = BlockPos.asLong(post.x(), post.y(), post.z());
            // Set down off its post it may lie in the next chunk, and one laid in a chunk already written would be lost
            boolean offPost = post.kind() == PalatinePosts.Kind.GISANT || post.kind() == PalatinePosts.Kind.HANDMAIDEN;
            if (!near(chunk, post.x(), post.z(), offPost ? OFF_POST : 0))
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
            if (post.kind() == PalatinePosts.Kind.GISANT)
            {
                var gisant = KeeperContent.GISANT.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                var sleeper = PalatinePlans.get(key, node).sleepers.stream().filter(figure -> figure.x() == post.x() && figure.y() == post.y() && figure.z() == post.z()).findFirst().orElse(null);
                if (gisant == null || sleeper == null)
                    continue;
                gisant.standFor(sleeper, pair);
                if (!near(chunk, gisant.getBlockX(), gisant.getBlockZ(), 0))
                    continue;
                gisant.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                region.addFreshEntity(gisant);
                continue;
            }
            if (post.kind() == PalatinePosts.Kind.HANDMAIDEN)
            {
                var handmaiden = KeeperContent.HANDMAIDEN.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                if (handmaiden == null)
                    continue;
                handmaiden.standIn(HandmaidenSeat.inWall(pos, Direction.fromYRot(post.yaw())));
                if (!near(chunk, handmaiden.getBlockX(), handmaiden.getBlockZ(), 0))
                    continue;
                handmaiden.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                region.addFreshEntity(handmaiden);
                continue;
            }
            if (post.kind() == PalatinePosts.Kind.FOOTMAN)
            {
                var footman = FootmanContent.FOOTMAN.create(region.getLevel(), EntitySpawnReason.STRUCTURE);
                if (footman == null)
                    continue;
                footman.snapTo(post.x() + 0.5, post.y(), post.z() + 0.5, post.yaw(), 0);
                footman.setYHeadRot(post.yaw());
                footman.setYBodyRot(post.yaw());
                footman.finalizeSpawn(region, region.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
                footman.setPost(pos, post.yaw());
                region.addFreshEntity(footman);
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

    private static boolean near(ChunkPos chunk, int x, int z, int reach)
    {
        return x >= chunk.getMinBlockX() - reach && x <= chunk.getMaxBlockX() + reach && z >= chunk.getMinBlockZ() - reach && z <= chunk.getMaxBlockZ() + reach;
    }
}
