package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A length of a line's rail. It has two ends, straight across or round a corner, and never a third, so a line can't fork: set down, it joins up to two of what
 * lies beside it, turning the loose end of a rail toward itself.
 */
public class HookRailBlock extends Block
{
    public enum Run implements StringRepresentable
    {
        NORTH_SOUTH(Direction.NORTH, Direction.SOUTH),
        EAST_WEST(Direction.EAST, Direction.WEST),
        NORTH_EAST(Direction.NORTH, Direction.EAST),
        SOUTH_EAST(Direction.SOUTH, Direction.EAST),
        SOUTH_WEST(Direction.SOUTH, Direction.WEST),
        NORTH_WEST(Direction.NORTH, Direction.WEST);

        public final Direction one, other;

        Run(Direction one, Direction other)
        {
            this.one = one;
            this.other = other;
        }

        public static Run of(Direction one, Direction other)
        {
            for (var run : values())
                if (run.has(one) && run.has(other))
                    return run;
            throw new IllegalArgumentException("No rail runs from " + one + " to " + other);
        }

        public boolean has(Direction side)
        {
            return side == one || side == other;
        }

        public boolean isStraight()
        {
            return one.getOpposite() == other;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Run> RUN = EnumProperty.create("run", Run.class);

    private static final VoxelShape[] STRAIGHT = StationGeometry.shapes(StationGeometry.straight());
    private static final VoxelShape[] CORNER   = StationGeometry.shapes(StationGeometry.corner());

    public HookRailBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RUN, Run.EAST_WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(RUN);
    }

    /** Quarter turns clockwise from the way {@link StationGeometry} lays a rail. */
    public static int turns(Run run)
    {
        return switch (run)
        {
            case EAST_WEST, SOUTH_EAST -> 0;
            case NORTH_SOUTH, SOUTH_WEST -> 1;
            case NORTH_WEST -> 2;
            case NORTH_EAST -> 3;
        };
    }

    // Joining ---------------------------------------------------------------------------------------------------------

    /** Whether what lies here has an end of rail on that side. */
    public static boolean meets(BlockState state, Direction side)
    {
        if (state.getBlock() instanceof StationBlock station)
            return station.meets(state, side);
        return state.hasProperty(RUN) && state.getValue(RUN).has(side);
    }

    private static @Nullable Direction loose(BlockGetter level, BlockPos pos, Run run, Direction toward)
    {
        // The end across from whoever asks is the one to keep, so a rail goes on straight if it can
        for (var end : run.one == toward.getOpposite() ? List.of(run.other, run.one) : List.of(run.one, run.other))
            if (!meets(level.getBlockState(pos.relative(end)), end.getOpposite()))
                return end;
        return null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var ends = new ArrayList<Direction>();
        for (var side : Direction.Plane.HORIZONTAL)
            if (meets(level.getBlockState(pos.relative(side)), side.getOpposite()))
                ends.add(side);
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var beside = level.getBlockState(pos.relative(side));
            if (!ends.contains(side) && beside.is(this) && loose(level, pos.relative(side), beside.getValue(RUN), side.getOpposite()) != null)
                ends.add(side);
        }
        if (ends.isEmpty())
            ends.add(context.getHorizontalDirection());
        if (ends.size() == 1)
            ends.add(ends.getFirst().getOpposite());
        return defaultBlockState().setValue(RUN, Run.of(ends.get(0), ends.get(1)));
    }

    /** Turns the loose ends of the rails it reaches toward it. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide() || oldState.is(this))
            return;
        for (var end : List.of(state.getValue(RUN).one, state.getValue(RUN).other))
        {
            var at = pos.relative(end);
            var beside = level.getBlockState(at);
            if (!beside.is(this) || meets(beside, end.getOpposite()))
                continue;
            var run = beside.getValue(RUN);
            var loose = loose(level, at, run, end.getOpposite());
            if (loose != null)
                level.setBlockAndUpdate(at, beside.setValue(RUN, Run.of(end.getOpposite(), loose == run.one ? run.other : run.one)));
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        var run = state.getValue(RUN);
        return state.setValue(RUN, Run.of(rotation.rotate(run.one), rotation.rotate(run.other)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var run = state.getValue(RUN);
        return (run.isStraight() ? STRAIGHT : CORNER)[turns(run)];
    }
}
