package net.voxelindustry.voidheart.common.world.overworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.LeyVeins;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;

/**
 * Lays the ley-veined stone of every node near a chunk that falls inside it, once per chunk, so clusters crossing a chunk border are laid in halves that
 * agree. It replaces only stone, so caves, water and ores keep their place, and runs once per chunk with no placement of its own.
 * <p>
 * It reads the ley lattice from worldgen threads, which {@link LeyLattice} allows. DejaVuThisChunk lays it in chunks made before it existed.
 */
public record LeyVeinFeature() implements Feature
{
    public static final MapCodec<LeyVeinFeature> CODEC = MapCodec.unit(LeyVeinFeature::new);

    @Override
    public MapCodec<LeyVeinFeature> codec()
    {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin)
    {
        ServerLevel server = level.getLevel();
        if (server.dimension() != Level.OVERWORLD)
            return false;
        var lattice = LeyLattice.get(server);
        if (lattice.isEmpty())
            return false;

        int chunkX = SectionPos.blockToSectionCoord(origin.getX()), chunkZ = SectionPos.blockToSectionCoord(origin.getZ());
        int minX = SectionPos.sectionToBlockCoord(chunkX), minZ = SectionPos.sectionToBlockCoord(chunkZ);
        int reach = 8 + LeyVeins.RADIUS + LeyVeins.SPREAD;
        List<LeyNode> nodes = lattice.get().nodesNear(minX + 8, minZ + 8, reach);
        if (nodes.isEmpty())
            return false;

        boolean placed = false;
        for (var node : nodes)
        {
            for (var vein : veinsOf(server, node))
            {
                if (vein.getX() < minX || vein.getX() >= minX + 16 || vein.getZ() < minZ || vein.getZ() >= minZ + 16 || level.isOutsideBuildHeight(vein))
                    continue;
                if (!level.getBlockState(vein).is(BlockTags.STONE_ORE_REPLACEABLES))
                    continue;
                level.setBlock(vein, VoidHeartBlocks.LEY_VEINED_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                placed = true;
            }
        }
        return placed;
    }

    /**
     * Where a node's veins were laid, mined or not. The ground is the generator's, not the world's, so it never changes as the land is dug.
     */
    public static List<BlockPos> veinsOf(ServerLevel level, LeyNode node)
    {
        var chunkSource = level.getChunkSource();
        var generator = chunkSource.getGenerator();
        var randomState = chunkSource.randomState();
        return LeyVeins.around(level.getSeed(), node, (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState));
    }
}
