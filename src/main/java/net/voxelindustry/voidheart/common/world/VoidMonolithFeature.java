package net.voxelindustry.voidheart.common.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * A broken monolith standing at the origin its placed feature chose, which also decides how rare it is.
 */
public record VoidMonolithFeature(int minHeight, int maxHeight) implements Feature
{
    public static final MapCodec<VoidMonolithFeature> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("minimum_height").forGetter(VoidMonolithFeature::minHeight),
            Codec.INT.fieldOf("maximum_height").forGetter(VoidMonolithFeature::maxHeight)
    ).apply(instance, VoidMonolithFeature::new));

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

        int height = random.nextInt(maxHeight - minHeight) + minHeight;
        for (int y = 0; y < height; y++)
        {
            if (!isOpen(level.getBlockState(origin.above(y))))
                return false;
        }

        for (int y = 0; y < height; y++)
        {
            setBlock(level, origin.above(y),
                    VoidHeartBlocks.VOID_MONOLITH.defaultBlockState()
                            .setValue(StateProperties.UP, y != height - 1)
                            .setValue(StateProperties.DOWN, y != 0)
                            .setValue(StateProperties.BROKEN, true));
        }
        return true;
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

    private static boolean isOpen(BlockState state)
    {
        return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }
}
