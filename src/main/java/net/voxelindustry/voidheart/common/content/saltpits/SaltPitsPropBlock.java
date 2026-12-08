package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a runaway cart leaves where it crashed: the broken tub, and the ore it spilled, which gives a few Covetous Copper nuggets when broken.
 */
public class SaltPitsPropBlock extends HorizontalDirectionalBlock
{
    private static final VoxelShape WRECK = Block.box(0, 0, 0, 16, 9, 16);
    private static final VoxelShape ORE = Block.box(1, 0, 1, 15, 5, 15);

    private final VoxelShape shape;

    private SaltPitsPropBlock(Properties properties, VoxelShape shape)
    {
        super(properties);
        this.shape = shape;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public static SaltPitsPropBlock wreck(Properties properties)
    {
        return new SaltPitsPropBlock(properties, WRECK);
    }

    public static SaltPitsPropBlock ore(Properties properties)
    {
        return new SaltPitsPropBlock(properties, ORE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return shape;
    }
}
