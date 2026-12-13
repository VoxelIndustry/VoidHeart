package net.voxelindustry.voidheart.common.world.belly;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.worm.WormContent;

/**
 * Writes the part of a worm's belly falling in one chunk, and posts its heart once, as that chunk generates. A heart posted after its worm died
 * outside bursts as it first ticks, opening the way out while the worm's portals stand.
 */
public final class BellyPlacer
{
    private static BlockState[] states;

    private BellyPlacer()
    {
    }

    /** @return whether the chunk lies in a belly's cell, so the dungeons have nothing to write there */
    public static boolean place(WorldGenLevel level, ChunkAccess chunk)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int index = BellyAddress.at(minX, minZ);
        if (index < 0)
            return false;

        var origin = BellyAddress.origin(index);
        int x0 = Math.max(0, minX - origin.getX()), x1 = Math.min(BellyPlan.WIDTH, minX + 16 - origin.getX());
        int z0 = Math.max(0, minZ - origin.getZ()), z1 = Math.min(BellyPlan.LENGTH, minZ + 16 - origin.getZ());
        if (x0 >= x1 || z0 >= z1)
            return true;

        var plan = BellyPlan.get();
        var states = states();
        var pos = new BlockPos.MutableBlockPos();
        for (int y = 0; y < BellyPlan.HEIGHT; y++)
            for (int z = z0; z < z1; z++)
                for (int x = x0; x < x1; x++)
                {
                    var material = plan.material(x, y, z);
                    if (material == BellyMaterial.AIR)
                        continue;
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    chunk.setBlockState(pos, states[material.ordinal()], 0);
                }
        if (BellyPlan.HEART_X >= x0 && BellyPlan.HEART_X < x1 && BellyPlan.HEART_Z >= z0 && BellyPlan.HEART_Z < z1)
            postHeart(level, origin);
        return true;
    }

    private static void postHeart(WorldGenLevel level, BlockPos origin)
    {
        var heart = WormContent.HEART.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (heart == null)
            return;
        var pos = origin.offset(BellyPlan.HEART_X, BellyPlan.HEART_Y, BellyPlan.HEART_Z);
        heart.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        heart.setPersistenceRequired();
        heart.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        level.addFreshEntity(heart);
    }

    private static synchronized BlockState[] states()
    {
        if (states != null)
            return states;
        var built = new BlockState[BellyMaterial.values().length];
        built[BellyMaterial.AIR.ordinal()] = Blocks.AIR.defaultBlockState();
        built[BellyMaterial.BILE.ordinal()] = Blocks.WATER.defaultBlockState();
        built[BellyMaterial.FLESH.ordinal()] = InvasionContent.BREACH_FLESH.defaultBlockState();
        built[BellyMaterial.GRISTLE.ordinal()] = InvasionContent.BREACH_GRISTLE.defaultBlockState();
        built[BellyMaterial.BONE.ordinal()] = InvasionContent.BREACH_BONE.defaultBlockState();
        built[BellyMaterial.GLAND.ordinal()] = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        built[BellyMaterial.LINING.ordinal()] = WormContent.BELLY_LINING.defaultBlockState();
        states = built;
        return states;
    }
}
