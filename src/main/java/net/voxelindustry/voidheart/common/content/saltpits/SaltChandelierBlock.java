package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A chandelier the miners carved out of salt crystal, hung from the ceiling on a short rod with candles round its ring.
 */
public class SaltChandelierBlock extends Block
{
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(7, 4, 7, 9, 16, 9), Block.box(4, 7, 7, 12, 8, 9), Block.box(7, 7, 4, 9, 8, 12),
            Block.box(2, 6, 2, 14, 7, 4), Block.box(2, 6, 12, 14, 7, 14), Block.box(2, 6, 4, 4, 7, 12), Block.box(12, 6, 4, 14, 7, 12),
            Block.box(2, 3, 2, 4, 6, 4), Block.box(12, 3, 2, 14, 6, 4), Block.box(2, 3, 12, 4, 6, 14), Block.box(12, 3, 12, 14, 6, 14),
            Block.box(7, 7, 2, 9, 10, 4), Block.box(7, 7, 12, 9, 10, 14), Block.box(2, 7, 7, 4, 10, 9), Block.box(12, 7, 7, 14, 10, 9));

    public SaltChandelierBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return Block.canSupportCenter(level, pos.above(), Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        return direction == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
}
