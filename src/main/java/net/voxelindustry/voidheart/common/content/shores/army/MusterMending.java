package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;

import java.util.HashSet;

/**
 * Puts a muster back as it generated, for review: its kilns' crucibles stand again, its pens hold their captives again and its wave is called back in.
 * Only what lies in loaded chunks is put back in the world; the muster's state is mended whole.
 */
public final class MusterMending
{
    /** How far round a pen's middle its captives are looked for. */
    private static final double PEN_SEARCH = 6;

    private MusterMending()
    {
    }

    /** @return how many crucibles and captives were put back, or -1 if the dominion has no muster */
    public static int mend(ServerLevel level, int dominion)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var muster = plan.muster(dominion);
        var army = plan.army(dominion);
        if (muster == null || army == null)
            return -1;
        MusterState.get(level.getServer()).mend(dominion);
        MusterWaves.recall(level, dominion);

        int placed = 0;
        for (int[] kiln : muster.kilns())
        {
            var pos = new BlockPos(kiln[0], kiln[1], kiln[2]);
            if (level.isLoaded(pos) && !level.getBlockState(pos).is(ShoresContent.KILN_CRUCIBLE))
            {
                level.setBlock(pos, ShoresContent.KILN_CRUCIBLE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                placed++;
            }
        }

        var pits = muster.pits();
        var captives = army.captives();
        for (int pit = 0; pit < pits.size(); pit++)
        {
            int[] middle = pits.get(pit);
            var pen = new BlockPos(middle[0], middle[1], middle[2]);
            var search = new AABB(pen).inflate(PEN_SEARCH);
            if (!level.isLoaded(pen) || !entitiesLoaded(level, search))
                continue;
            var present = new HashSet<Integer>();
            for (var captive : level.getEntitiesOfClass(Captive.class, search))
                present.add(captive.captive());
            for (int number = 0; number < captives.size(); number++)
            {
                var held = captives.get(number);
                if (held.pit() != pit || present.contains(number))
                    continue;
                var captive = VoidHeartEntities.CAPTIVE.create(level, EntitySpawnReason.COMMAND);
                if (captive == null)
                    continue;
                captive.snapTo(held.x() + 0.5, held.y(), held.z() + 0.5, held.yaw(), 0);
                captive.setPersistenceRequired();
                captive.setOrigin(held.origin());
                captive.hold(dominion, number, pen);
                level.addFreshEntity(captive);
                placed++;
            }
        }
        return placed;
    }

    /** Whether every chunk a box touches has its entities loaded, so none of the captives in it is missed. */
    private static boolean entitiesLoaded(ServerLevel level, AABB box)
    {
        for (int x = Mth.floor(box.minX) >> 4; x <= Mth.floor(box.maxX) >> 4; x++)
        {
            for (int z = Mth.floor(box.minZ) >> 4; z <= Mth.floor(box.maxZ) >> 4; z++)
            {
                if (!level.areEntitiesLoaded(ChunkPos.pack(x, z)))
                    return false;
            }
        }
        return true;
    }
}
