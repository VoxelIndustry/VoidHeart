package net.voxelindustry.voidheart.common.world.overworld.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * A whole rune ruin, kept as what it is planned from. Its box starts just over its floor, which is where the land round it is levelled to.
 */
public class RuneRuinPiece extends StructurePiece
{
    public static StructurePieceType TYPE;

    private final RuneRuinPlan.Kind kind;
    private final Rotation          turn;
    private final long              seed;

    /** @param corner the ruin's least corner, at its floor */
    public RuneRuinPiece(RuneRuinPlan.Kind kind, Rotation turn, long seed, BlockPos corner)
    {
        super(TYPE, 0, new BoundingBox(corner.getX(), corner.getY() + 1, corner.getZ(),
                corner.getX() + kind.width(turn) - 1, corner.getY() + RuneRuinPlan.HEIGHT, corner.getZ() + kind.depth(turn) - 1));
        this.kind = kind;
        this.turn = turn;
        this.seed = seed;
    }

    public RuneRuinPiece(CompoundTag tag)
    {
        super(TYPE, tag);
        this.kind = tag.read("kind", RuneRuinPlan.Kind.CODEC).orElse(RuneRuinPlan.Kind.PLOT);
        this.turn = tag.read("turn", Rotation.CODEC).orElse(Rotation.NONE);
        this.seed = tag.getLongOr("seed", 0);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag)
    {
        tag.store("kind", RuneRuinPlan.Kind.CODEC, kind);
        tag.store("turn", Rotation.CODEC, turn);
        tag.putLong("seed", seed);
    }

    public RuneRuinPlan plan()
    {
        return RuneRuinPlan.of(kind, seed).turned(turn);
    }

    public BlockPos corner()
    {
        return new BlockPos(boundingBox.minX(), boundingBox.minY() - 1, boundingBox.minZ());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunk, ChunkPos at,
                            BlockPos reference)
    {
        RuneRuinBlocks.write(level, plan(), corner(), random, chunk::isInside);
    }
}
