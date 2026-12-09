package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.NONE;

/**
 * Writes the coast's land straight into a chunk's sections at the terrain step, column by column from {@link ShoresTerrain}: its ground over its rock down to
 * its underside. A column's neighbours are worked out too, a block round the chunk, so bare rock shows where the land climbs steeply.
 */
final class ShoresChunkWriter
{
    private static final int SECTION = 16;
    private static final int SPAN = SECTION + 2;
    private static final int[][] NEIGHBOURS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    /** Under glass the strand's sand runs on this far before the rock. */
    private static final int SAND_UNDER_GLASS = 3;

    private ShoresChunkWriter()
    {
    }

    static void write(ChunkAccess chunk, long seed)
    {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        var tops = new int[SPAN * SPAN];
        boolean any = false;
        for (int dz = -1; dz <= SECTION; dz++)
        {
            for (int dx = -1; dx <= SECTION; dx++)
            {
                int top = ShoresTerrain.top(seed, minX + dx, minZ + dz);
                tops[(dz + 1) * SPAN + dx + 1] = top;
                any |= top != NONE && dx >= 0 && dx < SECTION && dz >= 0 && dz < SECTION;
            }
        }
        if (!any)
            return;

        var sand = ShoresContent.BONE_SAND.defaultBlockState();
        var glass = ShoresContent.BLACK_GLASS.defaultBlockState();
        var ash = ShoresContent.ASH_SOIL.defaultBlockState();
        var rock = ShoresContent.SHORE_ROCK.defaultBlockState();
        var sections = chunk.getSections();
        int minY = chunk.getMinY();
        int maxY = chunk.getMaxY();
        for (int dz = 0; dz < SECTION; dz++)
        {
            for (int dx = 0; dx < SECTION; dx++)
            {
                int top = tops[(dz + 1) * SPAN + dx + 1];
                if (top == NONE)
                    continue;
                int steep = 0;
                for (var offset : NEIGHBOURS)
                {
                    int other = tops[(dz + 1 + offset[1]) * SPAN + dx + 1 + offset[0]];
                    if (other != NONE)
                        steep = Math.max(steep, Math.abs(other - top));
                }
                int x = minX + dx;
                int z = minZ + dz;
                var ground = ShoresTerrain.ground(seed, x, z, steep);
                BlockState surface = switch (ground)
                {
                    case BONE_SAND -> sand;
                    case BLACK_GLASS -> glass;
                    case ASH -> ash;
                    case ROCK -> rock;
                };
                int bottom = Math.max(minY, ShoresTerrain.bottom(seed, x, z, top));
                for (int y = bottom; y <= Math.min(top, maxY); y++)
                {
                    int depth = top - y;
                    var state = depth < ground.depth ? surface
                                : ground == ShoresTerrain.Ground.BLACK_GLASS && depth < ground.depth + SAND_UNDER_GLASS ? sand
                                : rock;
                    sections[chunk.getSectionIndex(y)].setBlockState(dx, y & (SECTION - 1), dz, state, false);
                }
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
    }
}
