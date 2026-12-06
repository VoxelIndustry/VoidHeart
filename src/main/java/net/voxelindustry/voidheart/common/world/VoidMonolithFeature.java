package net.voxelindustry.voidheart.common.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBiomeTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.overworld.MonolithRuin;
import net.voxelindustry.voidheart.common.world.overworld.MonolithRuin.Climate;

/**
 * A broken monolith at the origin its placed feature chose, which also decides how rare it is. It still stands, sank into the ground or
 * broke and fell ({@link MonolithRuin}), with loose voidstone set into the ground around it, sand drifted against it in deserts and moss
 * and vines over it where it is wet.
 */
public record VoidMonolithFeature(int minHeight, int maxHeight) implements Feature
{
    public static final MapCodec<VoidMonolithFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("minimum_height").forGetter(VoidMonolithFeature::minHeight),
            Codec.INT.fieldOf("maximum_height").forGetter(VoidMonolithFeature::maxHeight)
    ).apply(instance, VoidMonolithFeature::new));

    private static final float VINE_CHANCE = 0.35F;
    private static final float MOSS_CHANCE = 0.4F;
    private static final float DRIFT_CHANCE = 0.6F;

    @Override
    public MapCodec<VoidMonolithFeature> codec()
    {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin)
    {
        if (!isGround(level, origin.below()))
            return false;

        var climate = climateAt(level, origin);
        var ruin = MonolithRuin.plan(climate, random, minHeight, maxHeight);
        for (int y = 0; y < ruin.shown(); y++)
        {
            if (!isOpen(level.getBlockState(origin.above(y))))
                return false;
        }
        for (int y = 1; y <= ruin.sunk(); y++)
        {
            if (!isNatural(level.getBlockState(origin.below(y))))
                return false;
        }

        var foot = origin.below(ruin.sunk());
        int height = ruin.sunk() + ruin.shown();
        for (int y = 0; y < height; y++)
            setBlock(level, foot.above(y), monolith(y != 0, y != height - 1));

        if (ruin.kind() == MonolithRuin.Kind.TOPPLED)
            layFallen(level, origin, ruin);
        scatterRubble(level, random, origin, ruin.rubble());

        switch (climate)
        {
            case SANDY -> drift(level, random, origin, Blocks.SAND.defaultBlockState());
            case RED_SANDY -> drift(level, random, origin, Blocks.RED_SAND.defaultBlockState());
            case WET -> overgrow(level, random, origin, ruin.shown());
            default ->
            {
            }
        }
        return true;
    }

    private static BlockState monolith(boolean down, boolean up)
    {
        return VoidHeartBlocks.VOID_MONOLITH.defaultBlockState()
                .setValue(StateProperties.UP, up)
                .setValue(StateProperties.DOWN, down)
                .setValue(StateProperties.BROKEN, true);
    }

    private static Climate climateAt(WorldGenLevel level, BlockPos pos)
    {
        var biome = level.getBiome(pos);
        if (biome.is(ConventionalBiomeTags.IS_BADLANDS))
            return Climate.RED_SANDY;
        if (biome.is(ConventionalBiomeTags.IS_DESERT))
            return Climate.SANDY;
        if (biome.is(ConventionalBiomeTags.IS_JUNGLE) || biome.is(ConventionalBiomeTags.IS_SWAMP) || biome.is(ConventionalBiomeTags.IS_LUSH))
            return Climate.WET;
        return Climate.TEMPERATE;
    }

    /**
     * The broken top lies on its side beyond the stump, a piece at a time while the ground stays within a block of the foot's.
     */
    private void layFallen(WorldGenLevel level, BlockPos origin, MonolithRuin ruin)
    {
        var piece = VoidHeartBlocks.VOIDSTONE_WEATHERED_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, ruin.fall().getAxis());
        for (int i = 0; i < ruin.fallen(); i++)
        {
            var column = origin.relative(ruin.fall(), 1 + ruin.fallGap() + i);
            var pos = surface(level, column.getX(), column.getZ());
            if (Math.abs(pos.getY() - origin.getY()) > 1 || !isGround(level, pos.below()) || !isOpen(level.getBlockState(pos)))
                return;
            setBlock(level, pos, piece);
        }
    }

    /**
     * Loose voidstone set flush into the ground, as if the rest of the column broke away long ago.
     */
    private void scatterRubble(WorldGenLevel level, RandomSource random, BlockPos origin, int count)
    {
        for (int i = 0; i < count; i++)
        {
            int dx = random.nextIntBetweenInclusive(-MonolithRuin.RUBBLE_RADIUS, MonolithRuin.RUBBLE_RADIUS);
            int dz = random.nextIntBetweenInclusive(-MonolithRuin.RUBBLE_RADIUS, MonolithRuin.RUBBLE_RADIUS);
            if (dx == 0 && dz == 0)
                continue;
            var ground = surface(level, origin.getX() + dx, origin.getZ() + dz).below();
            if (Math.abs(ground.getY() - origin.getY() + 1) > 1 || !isNatural(level.getBlockState(ground)))
                continue;
            var stone = random.nextBoolean() ? VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED : VoidHeartBlocks.VOIDSTONE;
            setBlock(level, ground, stone.defaultBlockState());
            clearPlant(level, ground.above());
        }
    }

    private void drift(WorldGenLevel level, RandomSource random, BlockPos origin, BlockState sand)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var pos = origin.relative(side);
            if (random.nextFloat() < DRIFT_CHANCE && isOpen(level.getBlockState(pos)) && isGround(level, pos.below()))
                setBlock(level, pos, sand);
        }
    }

    private void overgrow(WorldGenLevel level, RandomSource random, BlockPos origin, int shown)
    {
        for (int y = 0; y < shown; y++)
        {
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var pos = origin.above(y).relative(side);
                if (random.nextFloat() < VINE_CHANCE && level.getBlockState(pos).isAir())
                    setBlock(level, pos, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side.getOpposite()), true));
            }
        }
        for (int dx = -MonolithRuin.RUBBLE_RADIUS; dx <= MonolithRuin.RUBBLE_RADIUS; dx++)
        {
            for (int dz = -MonolithRuin.RUBBLE_RADIUS; dz <= MonolithRuin.RUBBLE_RADIUS; dz++)
            {
                var pos = surface(level, origin.getX() + dx, origin.getZ() + dz);
                if (random.nextFloat() < MOSS_CHANCE && Math.abs(pos.getY() - origin.getY()) <= 1
                    && level.getBlockState(pos).isAir() && isGround(level, pos.below()))
                    setBlock(level, pos, Blocks.MOSS_CARPET.defaultBlockState());
            }
        }
    }

    private static BlockPos surface(WorldGenLevel level, int x, int z)
    {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private void clearPlant(WorldGenLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.isAir() && state.canBeReplaced() && state.getFluidState().isEmpty())
            setBlock(level, pos, Blocks.AIR.defaultBlockState());
    }

    /**
     * Solid ground, not water nor a tree a neighbouring chunk already grew over the spot.
     */
    private static boolean isGround(WorldGenLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getFluidState().isEmpty()
               && !state.is(BlockTags.LEAVES)
               && !state.is(BlockTags.LOGS)
               && state.isFaceSturdy(level, pos, Direction.UP);
    }

    /**
     * Ground the world made, never what a structure or another feature built.
     */
    private static boolean isNatural(BlockState state)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
               || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY);
    }

    private static boolean isOpen(BlockState state)
    {
        return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }
}
