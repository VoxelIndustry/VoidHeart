package net.voxelindustry.voidheart.common.world.overworld.ruin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.voxelindustry.voidheart.common.world.overworld.RuinGround;

import java.util.Optional;

/** A {@link RuneRuinPlan} on level, dry land, wholly inside the chunk it starts in so its complex is laid at once. */
public class RuneRuinStructure extends Structure
{
    public static final MapCodec<RuneRuinStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            Codec.intRange(0, 32).fieldOf("max_relief").forGetter(structure -> structure.maxRelief)
    ).apply(instance, RuneRuinStructure::new));

    public static StructureType<RuneRuinStructure> TYPE;

    private final int maxRelief;

    public RuneRuinStructure(StructureSettings settings, int maxRelief)
    {
        super(settings);
        this.maxRelief = maxRelief;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context)
    {
        var chunk = context.chunkPos();
        var generator = context.chunkGenerator();
        var heights = context.heightAccessor();
        var random = context.randomState();
        int middleX = chunk.getMiddleBlockX();
        int middleZ = chunk.getMiddleBlockZ();
        boolean level = RuinGround.accepts(middleX, middleZ, RuneRuinPlan.MOST / 2,
                (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, random),
                (x, z) -> generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random),
                maxRelief);
        if (!level)
            return Optional.empty();

        var kind = Util.getRandom(RuneRuinPlan.Kind.values(), context.random());
        var turn = Rotation.getRandom(context.random());
        long seed = context.random().nextLong();
        int floor = generator.getBaseHeight(middleX, middleZ, Heightmap.Types.WORLD_SURFACE_WG, heights, random) - 1;
        var corner = new BlockPos(middleX - kind.width(turn) / 2, floor, middleZ - kind.depth(turn) / 2);
        return Optional.of(new GenerationStub(new BlockPos(middleX, floor, middleZ), pieces -> pieces.addPiece(new RuneRuinPiece(kind, turn, seed, corner))));
    }

    @Override
    public StructureType<?> type()
    {
        return TYPE;
    }
}
