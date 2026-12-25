package net.voxelindustry.voidheart.common.world.palatine;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.LongPredicate;

/**
 * Writes a chunk of the halls straight into its sections from the painted plan, skipping every section of nothing but air, which is most of them.
 */
final class PalatineChunkWriter
{
    private static final int SECTION = 16;
    private static final int SECTION_VOLUME = SECTION * SECTION * SECTION;
    private static final byte AIR = (byte) PalatineMaterial.AIR.ordinal();
    private static final ThreadLocal<byte[]> COLUMN = ThreadLocal.withInitial(() -> new byte[SECTION * SECTION * Palatine.HEIGHT]);

    private PalatineChunkWriter()
    {
    }

    static void write(ChunkAccess chunk, long key)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var column = COLUMN.get();
        // One answer for the whole chunk, or a site mended as it is written would be left half in ruins
        var mended = MendedSites.snapshot();
        PalatinePlans.paintChunk(key, minX, minZ, column, mended);

        var sections = chunk.getSections();
        int sectionOffset = (Palatine.MIN_Y - chunk.getMinY()) / SECTION;
        var tops = new BlockState[SECTION * SECTION];
        var topY = new int[SECTION * SECTION];
        for (int index = 0; index < Palatine.HEIGHT / SECTION; index++)
        {
            int start = index * SECTION_VOLUME;
            if (isAir(column, start))
                continue;
            var section = sections[index + sectionOffset];
            int baseY = Palatine.MIN_Y + index * SECTION;
            section.acquire();
            try
            {
                for (int i = 0; i < SECTION_VOLUME; i++)
                {
                    byte material = column[start + i];
                    if (material == AIR)
                        continue;
                    int x = i & 15;
                    int z = (i >> 4) & 15;
                    int y = i >> 8;
                    var kind = PalatineMaterial.of(material);
                    var state = PalatineBlocks.joins(kind)
                            ? PalatineBlocks.state(kind, minX + x, baseY + y, minZ + z, (nx, ny, nz) -> neighbour(column, key, minX, minZ, nx, ny, nz, mended))
                            : PalatineBlocks.state(kind, minX + x, baseY + y, minZ + z);
                    section.setBlockState(x, y, z, state, false);
                    tops[i & 255] = state;
                    topY[i & 255] = baseY + y;
                }
            } finally
            {
                section.release();
            }
        }
        WreckBlocks.write(chunk, key, mended);
        primeHeightmaps(chunk, tops, topY);
    }

    /** What the plan holds at a place, read from the painted column when it lies in this chunk. */
    private static PalatineMaterial neighbour(byte[] column, long key, int minX, int minZ, int x, int y, int z, LongPredicate mended)
    {
        if (y < Palatine.MIN_Y || y > Palatine.MAX_Y)
            return PalatineMaterial.AIR;
        int localX = x - minX;
        int localZ = z - minZ;
        if (localX >= 0 && localX < SECTION && localZ >= 0 && localZ < SECTION)
            return PalatineMaterial.of(column[CellPlan.index(localX, y, localZ)]);
        return PalatinePlans.materialAt(key, x, y, z, mended);
    }

    private static boolean isAir(byte[] column, int start)
    {
        for (int i = start; i < start + SECTION_VOLUME; i++)
        {
            if (column[i] != AIR)
                return false;
        }
        return true;
    }

    /** Each column's highest block, found while writing, so nothing is scanned again. */
    private static void primeHeightmaps(ChunkAccess chunk, BlockState[] tops, int[] topY)
    {
        var oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for (int i = 0; i < tops.length; i++)
        {
            if (tops[i] == null)
                continue;
            oceanFloor.update(i & 15, topY[i], i >> 4, tops[i]);
            worldSurface.update(i & 15, topY[i], i >> 4, tops[i]);
        }
    }
}
