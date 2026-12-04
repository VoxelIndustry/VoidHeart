package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A breach's flesh, which shows its part of a sheet drawn across several blocks ({@link SheetTiling}) so a stretch of it doesn't repeat every block.
 * Wherever it is put, it takes its place's {@link #PIECE}.
 */
public class BreachFleshBlock extends Block
{
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, SheetTiling.PIECES - 1);

    public BreachFleshBlock(Properties properties)
    {
        super(properties);
    }

    /**
     * A block as it stands at a spot: anything showing part of a sheet shows that spot's.
     */
    public static BlockState at(BlockState state, BlockPos pos)
    {
        return state.hasProperty(PIECE) ? state.setValue(PIECE, SheetTiling.piece(pos.getX(), pos.getY(), pos.getZ())) : state;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PIECE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return at(defaultBlockState(), context.getClickedPos());
    }
}
