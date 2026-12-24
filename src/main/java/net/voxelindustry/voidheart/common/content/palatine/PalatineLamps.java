package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.palatine.LampWake;

import java.util.function.Consumer;

/**
 * Finds a lampadarium's dark lamps hanging round a point in what is loaded. Only sections whose palette holds the halls' glass are looked through, and
 * of those one block in 27, the one of each lamp's cube lying on a grid as wide as it, so a wide reach costs little.
 */
public final class PalatineLamps
{
    private PalatineLamps()
    {
    }

    /** The middle block of every dark lamp within reach of a point, in loaded chunks. */
    public static void near(Level level, Vec3 centre, double reach, Consumer<BlockPos> found)
    {
        double reachSq = reach * reach;
        int minSection = Math.max(SectionPos.blockToSectionCoord(Math.floor(centre.y - reach)), level.getMinSectionY());
        int maxSection = Math.min(SectionPos.blockToSectionCoord(Math.floor(centre.y + reach)), level.getMaxSectionY());
        int lowX = SectionPos.blockToSectionCoord(Math.floor(centre.x - reach));
        int highX = SectionPos.blockToSectionCoord(Math.floor(centre.x + reach));
        int lowZ = SectionPos.blockToSectionCoord(Math.floor(centre.z - reach));
        int highZ = SectionPos.blockToSectionCoord(Math.floor(centre.z + reach));
        var looks = new Looks(level);
        for (int cx = lowX; cx <= highX; cx++)
        {
            for (int cz = lowZ; cz <= highZ; cz++)
            {
                var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null)
                    continue;
                for (int sy = minSection; sy <= maxSection; sy++)
                {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(PalatineContent.GLASS)))
                        continue;
                    int x0 = SectionPos.sectionToBlockCoord(cx);
                    int y0 = SectionPos.sectionToBlockCoord(sy);
                    int z0 = SectionPos.sectionToBlockCoord(cz);
                    for (int y = Math.floorMod(-y0, LampWake.BODY); y < 16; y += LampWake.BODY)
                    {
                        for (int z = Math.floorMod(-z0, LampWake.BODY); z < 16; z += LampWake.BODY)
                        {
                            for (int x = Math.floorMod(-x0, LampWake.BODY); x < 16; x += LampWake.BODY)
                            {
                                if (!section.getBlockState(x, y, z).is(PalatineContent.GLASS))
                                    continue;
                                int[] lamp = LampWake.lampOf(looks, x0 + x, y0 + y, z0 + z);
                                if (lamp != null && centre.distanceToSqr(lamp[0] + 0.5, lamp[1] + 0.5, lamp[2] + 0.5) <= reachSq)
                                    found.accept(new BlockPos(lamp[0], lamp[1], lamp[2]));
                            }
                        }
                    }
                }
            }
        }
    }

    /** Whether a dark lamp still hangs whole with its middle at a place. */
    public static boolean hangs(Level level, BlockPos middle)
    {
        int[] lamp = LampWake.lampOf(new Looks(level), middle.getX(), middle.getY(), middle.getZ());
        return lamp != null && lamp[0] == middle.getX() && lamp[1] == middle.getY() && lamp[2] == middle.getZ();
    }

    private static final class Looks implements LampWake.Looks
    {
        private final Level level;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        private Looks(Level level)
        {
            this.level = level;
        }

        @Override
        public boolean glass(int x, int y, int z)
        {
            return level.getBlockState(pos.set(x, y, z)).is(PalatineContent.GLASS);
        }

        @Override
        public boolean steel(int x, int y, int z)
        {
            return level.getBlockState(pos.set(x, y, z)).is(PalatineContent.METAL);
        }
    }
}
