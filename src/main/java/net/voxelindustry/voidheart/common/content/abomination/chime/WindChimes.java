package net.voxelindustry.voidheart.common.content.abomination.chime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Finds wind chimes among the loaded chunks, without loading any.
 */
public final class WindChimes
{
    private WindChimes()
    {
    }

    /** The chime whose ring hangs nearest, within the range, or null. */
    public static @Nullable WindChimeTile nearest(ServerLevel level, Vec3 from, double range)
    {
        WindChimeTile best = null;
        double bestDistance = range * range;
        int minX = SectionPos.blockToSectionCoord(from.x - range);
        int maxX = SectionPos.blockToSectionCoord(from.x + range);
        int minZ = SectionPos.blockToSectionCoord(from.z - range);
        int maxZ = SectionPos.blockToSectionCoord(from.z + range);
        for (int chunkX = minX; chunkX <= maxX; chunkX++)
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++)
            {
                var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null)
                    continue;
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (!(entity instanceof WindChimeTile chime) || chime.isRemoved())
                        continue;
                    double distance = chime.ringCenter().distanceToSqr(from);
                    if (distance <= bestDistance)
                    {
                        bestDistance = distance;
                        best = chime;
                    }
                }
            }
        return best;
    }

    /** The chime standing at this base, null if it is gone, or if its chunk isn't loaded, which {@link #gone} tells apart. */
    public static @Nullable WindChimeTile at(Level level, BlockPos base)
    {
        if (!level.isLoaded(base))
            return null;
        return level.getBlockEntity(base) instanceof WindChimeTile chime ? chime : null;
    }

    /** Whether the chime once at this base is surely gone: its chunk is loaded and it no longer stands there. */
    public static boolean gone(Level level, BlockPos base)
    {
        return level.isLoaded(base) && !(level.getBlockEntity(base) instanceof WindChimeTile);
    }
}
