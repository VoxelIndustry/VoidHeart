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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.Map;

/**
 * What a runaway cart leaves where it crashed: the broken tub, and the ore it spilled, which gives a few Covetous Copper nuggets when broken.
 */
public class SaltPitsPropBlock extends HorizontalDirectionalBlock
{
    private static final VoxelShape WRECK = Shapes.or(
            Block.box(0, 0, 1, 16, 2, 7), Block.box(3, 2, 2, 13, 4, 6), Block.box(1, 0, 8, 15, 3, 15), Block.box(2, 3, 9, 4, 9, 14), Block.box(10, 3, 8, 14, 5, 12));
    private static final VoxelShape ORE = Shapes.or(Block.box(1, 0, 1, 15, 2, 15), Block.box(3, 2, 3, 13, 4, 12), Block.box(6, 4, 5, 10, 5, 9));

    private final Map<Direction, VoxelShape> shapes;

    private SaltPitsPropBlock(Properties properties, VoxelShape shape)
    {
        super(properties);
        shapes = Shapes.rotateHorizontal(shape);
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
        return shapes.get(state.getValue(FACING));
    }
}
