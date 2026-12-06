package net.voxelindustry.voidheart.common.world.overworld;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.Optional;

/**
 * A single-piece ruin set on the land like a jigsaw start projected to the surface, that only stands where {@link RuinGround} finds the
 * land level and dry. Steep or flooded sites are passed over rather than cut into.
 */
public class LevelRuinStructure extends Structure
{
    public static final MapCodec<LevelRuinStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.startPool),
            Codec.intRange(0, 32).fieldOf("max_relief").forGetter(structure -> structure.maxRelief)
    ).apply(instance, LevelRuinStructure::new));

    public static StructureType<LevelRuinStructure> TYPE;

    private static final JigsawStructure.MaxDistance REACH = new JigsawStructure.MaxDistance(RuinGround.REACH + RuinGround.RIM + 4);

    private final Holder<StructureTemplatePool> startPool;
    private final int maxRelief;

    public LevelRuinStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool, int maxRelief)
    {
        super(settings);
        this.startPool = startPool;
        this.maxRelief = maxRelief;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context)
    {
        var chunk = context.chunkPos();
        var generator = context.chunkGenerator();
        var heights = context.heightAccessor();
        var random = context.randomState();
        boolean level = RuinGround.accepts(chunk.getMinBlockX(), chunk.getMinBlockZ(),
                (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random),
                (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random),
                maxRelief);
        if (!level)
            return Optional.empty();

        var start = new BlockPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ());
        return JigsawPlacement.addPieces(context, startPool, Optional.empty(), 1, start, false, Optional.of(Heightmap.Types.WORLD_SURFACE_WG),
                REACH, PoolAliasLookup.EMPTY, DimensionPadding.ZERO, LiquidSettings.APPLY_WATERLOGGING);
    }

    @Override
    public StructureType<?> type()
    {
        return TYPE;
    }
}
