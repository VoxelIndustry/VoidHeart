package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Three bronze-bound pipes side by side, a block of an organ's rank. Stacked, they read as one tall pipe: only the lowest opens its mouth. The row runs
 * across whoever placed it, so a rank set down facing the console lines up on its own.
 */
public class OrganPipeBlock extends Block
{
    public static final EnumProperty<Direction.Axis> AXIS  = BlockStateProperties.HORIZONTAL_AXIS;
    /** Whether it shows the mouth: the foot of its column, or behind a console the one block of it standing clear of the rank before. */
    public static final BooleanProperty              MOUTH = BooleanProperty.create("mouth");
    /** How much flesh has spilled over it from the ranks behind, set by the console it stands behind. */
    public static final IntegerProperty              CREEP = IntegerProperty.create("creep", 0, OrganLayout.MAX_CREEP);

    private static final VoxelShape ALONG_X = Shapes.or(
            Block.box(1, 0, 6, 5, 16, 10),
            Block.box(6, 0, 6, 10, 16, 10),
            Block.box(11, 0, 6, 15, 16, 10));
    private static final VoxelShape ALONG_Z = Shapes.or(
            Block.box(6, 0, 1, 10, 16, 5),
            Block.box(6, 0, 6, 10, 16, 10),
            Block.box(6, 0, 11, 10, 16, 15));

    /** The grade a pipe answers a rank with; the costlier ranks' pipes come later. */
    private final int grade;

    public OrganPipeBlock(Properties properties, int grade)
    {
        super(properties);
        this.grade = grade;
        registerDefaultState(getStateDefinition().any().setValue(AXIS, Direction.Axis.X).setValue(MOUTH, true).setValue(CREEP, 0));
    }

    public int grade()
    {
        return grade;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(AXIS, MOUTH, CREEP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var below = context.getLevel().getBlockState(context.getClickedPos().below());
        return defaultBlockState()
                .setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis())
                .setValue(MOUTH, !(below.getBlock() instanceof OrganPipeBlock));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighborState, RandomSource random)
    {
        if (direction == Direction.DOWN)
            return state.setValue(MOUTH, !(neighborState.getBlock() instanceof OrganPipeBlock));
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return switch (rotation)
        {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return true;
    }
}
