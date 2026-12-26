package net.voxelindustry.voidheart.common.world.dungeon;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumAddress;
import net.voxelindustry.voidheart.common.world.mausoleum.MausoleumPlan;
import net.voxelindustry.voidheart.common.world.sanctum.SanctumAddress;
import net.voxelindustry.voidheart.common.world.sanctum.SanctumPlan;

/**
 * Closes the mausoleums and sanctums generated before their outermost layer was pocket wall, as their chunks load.
 */
public final class VaultBounds
{
    private interface Bounds
    {
        boolean contains(int x, int y, int z);
    }

    private VaultBounds()
    {
    }

    public static void register()
    {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
        {
            if (!generated && level.dimension() == VoidDungeons.WORLD_KEY)
                seal(level, chunk);
        });
    }

    private static void seal(ServerLevel level, LevelChunk chunk)
    {
        int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
        int mausoleum = MausoleumAddress.at(x, z);
        if (mausoleum >= 0)
            seal(level, chunk, MausoleumAddress.origin(mausoleum), MausoleumPlan.HEIGHT, MausoleumPlan::bounds);
        int sanctum = SanctumAddress.at(x, z);
        if (sanctum >= 0)
            seal(level, chunk, SanctumAddress.origin(sanctum), SanctumPlan.HEIGHT, SanctumPlan::bounds);
    }

    /** Writes to the sections themselves, since setting a block through the level would reach into chunks still loading. */
    private static void seal(ServerLevel level, LevelChunk chunk, BlockPos origin, int height, Bounds bounds)
    {
        var wall = VoidHeartBlocks.POCKET_WALL.defaultBlockState();
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        boolean changed = false;
        for (int y = 0; y < height; y++)
        {
            int worldY = origin.getY() + y;
            var section = chunk.getSection(level.getSectionIndex(worldY));
            for (int z = 0; z < 16; z++)
            {
                for (int x = 0; x < 16; x++)
                {
                    if (!bounds.contains(minX + x - origin.getX(), y, minZ + z - origin.getZ()))
                        continue;
                    var state = section.getBlockState(x, worldY & 15, z);
                    // Whatever a player keeps in a hole they dug stays theirs
                    if (state == wall || state.hasBlockEntity())
                        continue;
                    section.setBlockState(x, worldY & 15, z, wall);
                    changed = true;
                }
            }
        }
        if (changed)
            chunk.markUnsaved();
    }
}
