package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Finds the halls' sockets standing round a point in what is loaded, passing over every section whose palette holds none, so a wide reach costs little.
 */
public final class PalatineSockets
{
    private PalatineSockets()
    {
    }

    /** Every socket whose middle lies within reach of a point, in loaded chunks. */
    public static void near(Level level, Vec3 centre, double reach, Consumer<BlockPos> found)
    {
        double reachSq = reach * reach;
        int minSection = SectionPos.blockToSectionCoord(Math.floor(centre.y - reach));
        int maxSection = SectionPos.blockToSectionCoord(Math.floor(centre.y + reach));
        int lowX = SectionPos.blockToSectionCoord(Math.floor(centre.x - reach));
        int highX = SectionPos.blockToSectionCoord(Math.floor(centre.x + reach));
        int lowZ = SectionPos.blockToSectionCoord(Math.floor(centre.z - reach));
        int highZ = SectionPos.blockToSectionCoord(Math.floor(centre.z + reach));
        var pos = new BlockPos.MutableBlockPos();
        for (int cx = lowX; cx <= highX; cx++)
        {
            for (int cz = lowZ; cz <= highZ; cz++)
            {
                var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null)
                    continue;
                for (int sy = Math.max(minSection, level.getMinSectionY()); sy <= Math.min(maxSection, level.getMaxSectionY()); sy++)
                {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(PalatineContent.SOCKET)))
                        continue;
                    for (int y = 0; y < 16; y++)
                    {
                        for (int z = 0; z < 16; z++)
                        {
                            for (int x = 0; x < 16; x++)
                            {
                                if (!section.getBlockState(x, y, z).is(PalatineContent.SOCKET))
                                    continue;
                                pos.set(SectionPos.sectionToBlockCoord(cx, x), SectionPos.sectionToBlockCoord(sy, y), SectionPos.sectionToBlockCoord(cz, z));
                                if (centre.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= reachSq)
                                    found.accept(pos.immutable());
                            }
                        }
                    }
                }
            }
        }
    }
}
