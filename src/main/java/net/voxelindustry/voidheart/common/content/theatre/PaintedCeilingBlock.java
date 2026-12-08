package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A tile of the auditorium's painted ceiling, one piece of a picture {@link #SPAN} blocks across. Placed in the dungeons, each tile shows the piece its
 * position calls for, so the picture runs on across a ceiling.
 */
public class PaintedCeilingBlock extends Block
{
    public static final int SPAN = 8;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, SPAN * SPAN - 1);

    public PaintedCeilingBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0));
    }

    /** The piece of the picture that falls at a position, x running east and z south over the ceiling seen from below. */
    public static int partAt(int x, int z)
    {
        return Math.floorMod(x, SPAN) + Math.floorMod(z, SPAN) * SPAN;
    }

    public static BlockState at(BlockState state, BlockPos pos)
    {
        return state.setValue(PART, partAt(pos.getX(), pos.getZ()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PART);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context)
    {
        return at(defaultBlockState(), context.getClickedPos());
    }
}
