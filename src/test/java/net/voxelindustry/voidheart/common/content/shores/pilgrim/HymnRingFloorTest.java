package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HymnRingFloorTest
{
    private static final int FLOOR = 64;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static BlockGetter standing(BlockState under)
    {
        return new BlockGetter()
        {
            @Override
            public BlockEntity getBlockEntity(BlockPos pos)
            {
                return null;
            }

            @Override
            public BlockState getBlockState(BlockPos pos)
            {
                if (pos.getX() != 0 || pos.getZ() != 0 || pos.getY() > FLOOR)
                    return Blocks.AIR.defaultBlockState();
                return pos.getY() == FLOOR ? under : Blocks.STONE.defaultBlockState();
            }

            @Override
            public FluidState getFluidState(BlockPos pos)
            {
                return getBlockState(pos).getFluidState();
            }

            @Override
            public int getHeight()
            {
                return 384;
            }

            @Override
            public int getMinY()
            {
                return -64;
            }
        };
    }

    @Test
    void aStairsLowerTreadIsAsLowAsItLooks()
    {
        var stair = Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, Half.BOTTOM);
        var level = standing(stair);

        assertThat(HymnRing.floorTop(level, 0.5, FLOOR + 1.25, 0.25)).isEqualTo(FLOOR + 1.0);
        assertThat(HymnRing.floorTop(level, 0.5, FLOOR + 1.25, 0.75)).isEqualTo(FLOOR + 0.5);
        assertThat(HymnRing.floorTop(level, 0.5, FLOOR + 0.75, 0.75)).isEqualTo(FLOOR + 0.5);
    }

    @Test
    void fullBlocksAndSlabsKeepTheirTop()
    {
        assertThat(HymnRing.floorTop(standing(Blocks.STONE.defaultBlockState()), 0.3, FLOOR + 2, 0.8)).isEqualTo(FLOOR + 1.0);
        var slab = Blocks.STONE_SLAB.defaultBlockState();
        assertThat(slab.getValue(SlabBlock.TYPE).getSerializedName()).isEqualTo("bottom");
        assertThat(HymnRing.floorTop(standing(slab), 0.9, FLOOR + 2, 0.1)).isEqualTo(FLOOR + 0.5);
    }

    @Test
    void aColumnLeftOpenIsLookedThrough()
    {
        var level = standing(Blocks.OAK_FENCE.defaultBlockState());

        assertThat(HymnRing.floorTop(level, 0.5, FLOOR + 2, 0.5)).isEqualTo(FLOOR + 1.5);
        assertThat(HymnRing.floorTop(level, 0.05, FLOOR + 2, 0.05)).isEqualTo(FLOOR);
    }
}
