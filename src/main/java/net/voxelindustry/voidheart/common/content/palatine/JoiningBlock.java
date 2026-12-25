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

/** A block of the halls that runs on into its neighbours of a kind, each face showing the joins that lie in its own plane. */
public abstract class JoiningBlock extends Block
{
    public static final Map<Direction, BooleanProperty> JOINS = PipeBlock.PROPERTY_BY_DIRECTION;

    protected JoiningBlock(Properties properties)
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

    /** Whether this block runs on into a neighbour. */
    protected abstract boolean joinsTo(BlockState neighbour);

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        return joined(defaultBlockState(), direction -> joinsTo(level.getBlockState(pos.relative(direction))));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random)
    {
        return state.setValue(JOINS.get(direction), joinsTo(neighbour));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(JOINS.values().toArray(BooleanProperty[]::new));
    }
}
