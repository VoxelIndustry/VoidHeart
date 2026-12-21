package net.voxelindustry.voidheart.common.world.shores;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Util;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.voxelindustry.voidheart.common.world.EmptyChunkGenerator;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * The coast, written from {@link ShoresTerrain} at the terrain step. Every later step is empty, so a chunk costs no more than its columns.
 */
public final class ShoresChunkGenerator extends EmptyChunkGenerator
{
    public static final MapCodec<ShoresChunkGenerator> CODEC = ShoresBiomeSource.CODEC
            .xmap(ShoresChunkGenerator::new, generator -> (ShoresBiomeSource) generator.getBiomeSource())
            .stable();

    private static final int GEN_DEPTH = 256;

    private ShoresChunkGenerator(ShoresBiomeSource biomeSource)
    {
        super(biomeSource, GEN_DEPTH);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec()
    {
        return CODEC;
    }

    /** The seed orders the pilgrims along the coast, and with them the biomes, so chunks are filled knowing it. */
    @Override
    public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender, StructureManager structureManager, ChunkAccess chunk)
    {
        var resolver = ((ShoresBiomeSource) getBiomeSource()).resolver(randomState.seed());
        return CompletableFuture.supplyAsync(() ->
        {
            chunk.fillBiomesFromNoise(resolver);
            return chunk;
        }, Util.backgroundExecutor().forName("createBiomes"));
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk,
                                                       Blender blender,
                                                       RandomState randomState,
                                                       StructureManager structureManager,
                                                       BiomeManager biomeManager,
                                                       @Nullable WorldGenRegion carverBiomeRegion,
                                                       Set<Holder<Biome>> possibleBiomes)
    {
        ShoresChunkWriter.write(chunk, randomState.seed());
        return CompletableFuture.completedFuture(chunk);
    }

    /** The musters' armies stand at their posts, and the natives by the wrecks, as their chunks first generate. */
    @Override
    public void spawnOriginalMobs(WorldGenRegion region)
    {
        ShoresArmySpawner.spawn(region);
        ShoresArmySpawner.spawnHold(region);
        ShoresNativesSpawner.spawn(region);
        ShoresMooringsSpawner.spawn(region);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types heightmap, LevelHeightAccessor world, RandomState noiseConfig)
    {
        int top = ShoresTerrain.surface(ShoresPlan.of(noiseConfig.seed()), x, z);
        return top == ShoresTerrain.NONE ? world.getMinY() : top + 1;
    }
}
