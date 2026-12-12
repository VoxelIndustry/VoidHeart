package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jspecify.annotations.Nullable;

/**
 * Stone laid in running bond: every other block row is drawn half a stone over, picked from its height, so a wall's joints stagger whoever lays it.
 */
public class CoursedBlock extends Block
{
    public static final IntegerProperty COURSE = IntegerProperty.create("course", 0, 1);

    public CoursedBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(COURSE, 0));
    }

    /** The state for a block laid at a height. */
    public static BlockState at(BlockState state, int y)
    {
        return state.setValue(COURSE, y & 1);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var state = super.getStateForPlacement(context);
        return state == null ? null : at(state, context.getClickedPos().getY());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(COURSE);
    }
}
