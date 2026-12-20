package net.voxelindustry.voidheart.common.content.palatine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Stone carved with a raised band outlined by grooves, lit or dark. A band runs on into each carved neighbour, lit or dark, so a line of them draws one band across a wall, turning its corners, and the light may stop partway along it; each face shows the joins that lie in its own plane.
 */
public class CarvedBlock extends Block
{
    public static final Map<Direction, BooleanProperty> JOINS = PipeBlock.PROPERTY_BY_DIRECTION;

    public CarvedBlock(Properties properties)
    {
        super(properties);
        var state = getStateDefinition().any();
        for (var join : JOINS.values())
            state = state.setValue(join, false);
        registerDefaultState(state);
    }

    /** A state joined toward every side the test passes. */
    public static BlockState joined(BlockState state, Predicate<Direction> joins)
    {
        for (var direction : Direction.values())
            state = state.setValue(JOINS.get(direction), joins.test(direction));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        return joined(defaultBlockState(), direction -> level.getBlockState(pos.relative(direction)).getBlock() instanceof CarvedBlock);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random)
    {
        return state.setValue(JOINS.get(direction), neighbour.getBlock() instanceof CarvedBlock);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(JOINS.values().toArray(BooleanProperty[]::new));
    }
}
