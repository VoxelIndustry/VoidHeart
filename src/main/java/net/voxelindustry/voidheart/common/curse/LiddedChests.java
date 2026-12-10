package net.voxelindustry.voidheart.common.curse;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Chests with a hinged lid around a point, in chunks already loaded: plain, trapped, copper and ender chests, never barrels or shulker boxes.
 */
public final class LiddedChests
{
    private LiddedChests()
    {
    }

    public static boolean lidded(BlockEntity blockEntity)
    {
        return blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity;
    }

    public static List<BlockPos> near(Level level, Vec3 at, double reach)
    {
        var found = new ArrayList<BlockPos>();
        double reachSquared = reach * reach;
        int fromX = SectionPos.blockToSectionCoord(at.x - reach);
        int toX = SectionPos.blockToSectionCoord(at.x + reach);
        int fromZ = SectionPos.blockToSectionCoord(at.z - reach);
        int toZ = SectionPos.blockToSectionCoord(at.z + reach);
        for (int chunkX = fromX; chunkX <= toX; chunkX++)
            for (int chunkZ = fromZ; chunkZ <= toZ; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var blockEntity : chunk.getBlockEntities().values())
                    if (lidded(blockEntity) && Vec3.atCenterOf(blockEntity.getBlockPos()).distanceToSqr(at) <= reachSquared)
                        found.add(blockEntity.getBlockPos());
            }
        return found;
    }

    public static boolean any(Level level, Vec3 at, double reach)
    {
        return !near(level, at, reach).isEmpty();
    }
}
