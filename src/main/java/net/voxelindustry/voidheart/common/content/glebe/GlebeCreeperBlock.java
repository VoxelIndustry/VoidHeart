package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import java.util.List;
import java.util.Map;

/**
 * A creeper cell: a mat hung on the walls and ceiling round it, one face for each sturdy side it clings to, or climbing the stalks beside it. It lets go
 * once none is left. Floors are the carpet's.
 */
public class GlebeCreeperBlock extends GlebeCellBlock
{
    /** The sides a creeper clings to. */
    public static final List<Direction> CLINGS = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP);

    public static final Map<Direction, BooleanProperty> FACES = Map.of(
            Direction.NORTH, PipeBlock.NORTH, Direction.EAST, PipeBlock.EAST, Direction.SOUTH, PipeBlock.SOUTH, Direction.WEST, PipeBlock.WEST,
            Direction.UP, PipeBlock.UP);

    private static final Map<Direction, VoxelShape> FACE_SHAPES = Map.of(
            Direction.NORTH, Block.box(0, 0, 0, 16, 16, 1),
            Direction.SOUTH, Block.box(0, 0, 15, 16, 16, 16),
            Direction.WEST, Block.box(0, 0, 0, 1, 16, 16),
            Direction.EAST, Block.box(15, 0, 0, 16, 16, 16),
            Direction.UP, Block.box(0, 15, 0, 16, 16, 16));

    public GlebeCreeperBlock(Properties properties)
    {
        super(properties);
        var state = defaultBlockState().setValue(UNDERGROWN, false);
        for (var face : CLINGS)
            state = state.setValue(FACES.get(face), false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(UNDERGROWN);
        for (var face : CLINGS)
            builder.add(FACES.get(face));
    }

    /** The state clinging to every sturdy side round the spot and every stalk beside it, or null when there is none. */
    public static @org.jspecify.annotations.Nullable BlockState clinging(BlockState state, BlockGetter level, BlockPos pos)
    {
        boolean any = false;
        for (var face : CLINGS)
        {
            boolean clings = clingsTo(level, pos, face);
            state = state.setValue(FACES.get(face), clings);
            any |= clings;
        }
        return any ? state : null;
    }

    static boolean clingsTo(BlockGetter level, BlockPos pos, Direction face)
    {
        var neighbor = pos.relative(face);
        var state = level.getBlockState(neighbor);
        return face.getAxis().isHorizontal() && state.getBlock() instanceof GlebeStalkBlock || state.isFaceSturdy(level, neighbor, face.getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var shape = Shapes.empty();
        for (var face : CLINGS)
        {
            if (state.getValue(FACES.get(face)))
                shape = Shapes.or(shape, FACE_SHAPES.get(face));
        }
        return shape.isEmpty() ? FACE_SHAPES.get(Direction.UP) : shape;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return clinging(state, level, pos) != null;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random)
    {
        var clinging = clinging(state, level, pos);
        if (clinging == null)
            return Blocks.AIR.defaultBlockState();
        if (level instanceof ServerLevel server)
            GlebeState.get(server).wake(pos);
        return withUndergrowth(clinging, level, pos);
    }
}
