package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import java.util.Map;

/**
 * A timber mine tub heaped with ore, chocked at the head of a line. It faces down the line, the way it will run once its tripwire is crossed.
 */
public class OreCartBlock extends HorizontalDirectionalBlock implements EntityBlock
{
    /** The wheels and the tub to its rim, and the heap's two upper tiers over it, so the outline reaches the top of the ore. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0, 0, 2, 2, 4, 14), Block.box(14, 0, 2, 16, 4, 14), Block.box(2, 2, 2, 14, 4, 14), Block.box(1, 3, 1, 15, 12, 15),
            Block.box(3, 12, 3, 13, 13, 13), Block.box(5, 13, 5, 11, 14, 10)));

    public OreCartBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new OreCartTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != SaltPitsContent.ORE_CART_TILE || !(level instanceof ServerLevel))
            return null;
        return (tickLevel, pos, tickState, tile) -> ((OreCartTile) tile).tickServer((ServerLevel) tickLevel, tickState);
    }
}
