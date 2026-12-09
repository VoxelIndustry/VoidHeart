package net.voxelindustry.voidheart.common.world.shores;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.voxelindustry.voidheart.common.world.EmptyChunkGenerator;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A stand-in for the coast until it is built: the strand alone, a band of pale ground along the sea of nothing the whole length of the eight dominions,
 * with nothing under it, nothing inland and nothing to the south.
 */
public final class ShoresChunkGenerator extends EmptyChunkGenerator
{
    public static final ResourceKey<Biome> STRAND = ResourceKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(MODID, "shores_strand"));

    public static final MapCodec<ShoresChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(RegistryOps.retrieveElement(STRAND))
            .apply(instance, instance.stable(ShoresChunkGenerator::new)));

    private static final int GEN_DEPTH = 256;
    /** How far the strand runs inland from the surf at z 0. */
    static final int STRAND_DEPTH = 96;
    /** How deep the strand's ground goes under what is walked on. */
    private static final int GROUND = 6;

    public ShoresChunkGenerator(Holder.Reference<Biome> strand)
    {
        super(new FixedBiomeSource(strand), GEN_DEPTH);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec()
    {
        return CODEC;
    }

    /** Whether the strand covers a column. */
    static boolean isStrand(int x, int z)
    {
        return z < 0 && z >= -STRAND_DEPTH && x >= VoidShores.dominionWest(0) && x < VoidShores.dominionWest(VoidShores.DOMINIONS);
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
        var pos = new BlockPos.MutableBlockPos();
        var ground = Blocks.CALCITE.defaultBlockState();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (int dx = 0; dx < 16; dx++)
        {
            for (int dz = 0; dz < 16; dz++)
            {
                if (!isStrand(minX + dx, minZ + dz))
                    continue;
                for (int y = VoidShores.STRAND_Y - GROUND; y < VoidShores.STRAND_Y; y++)
                    chunk.setBlockState(pos.set(minX + dx, y, minZ + dz), ground);
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types heightmap, LevelHeightAccessor world, RandomState noiseConfig)
    {
        return isStrand(x, z) ? VoidShores.STRAND_Y : 0;
    }
}
