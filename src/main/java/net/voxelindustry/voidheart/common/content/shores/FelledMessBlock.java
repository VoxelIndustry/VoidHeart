package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.shores.FelledMess;
import org.jspecify.annotations.Nullable;

/** A block of an automaton felled in the sealed throne's citadel: one draws the whole of it from its block entity, the rest only give it a body. */
public class FelledMessBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction>       FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<FelledMess.Pose> POSE   = EnumProperty.create("pose", FelledMess.Pose.class);
    public static final EnumProperty<FelledMess.Part> PART   = EnumProperty.create("part", FelledMess.Part.class);

    /** The ways of {@link net.voxelindustry.voidheart.common.world.daedalus.Compass} as directions. */
    static final Direction[] COMPASS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private static final VoxelShape LOW         = Block.box(0, 0, 0, 16, 10, 16);
    private static final VoxelShape FRONT_NORTH = Block.box(0, 0, 12, 16, 16, 16);
    private static final VoxelShape FRONT_EAST  = Block.box(0, 0, 0, 4, 16, 16);
    private static final VoxelShape FRONT_SOUTH = Block.box(0, 0, 0, 16, 16, 4);
    private static final VoxelShape FRONT_WEST  = Block.box(12, 0, 0, 16, 16, 16);

    /** @param pose how one set down by hand lies */
    public FelledMessBlock(Properties properties, FelledMess.Pose pose)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(POSE, pose).setValue(PART, FelledMess.Part.CORE));
    }

    public static BlockState of(FelledMess.Cell cell)
    {
        var mess = cell.of();
        return (mess.pose().hulk() ? ShoresContent.FELLED_HULK : ShoresContent.FELLED_MESS).defaultBlockState()
                .setValue(FACING, COMPASS[mess.facing()]).setValue(POSE, mess.pose()).setValue(PART, cell.part());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return switch (state.getValue(PART))
        {
            case CORE -> state.getValue(POSE).lying() ? LOW : net.minecraft.world.phys.shapes.Shapes.block();
            case LOW -> LOW;
            case FULL -> net.minecraft.world.phys.shapes.Shapes.block();
            case FRONT -> switch (state.getValue(FACING))
            {
                case EAST -> FRONT_EAST;
                case SOUTH -> FRONT_SOUTH;
                case WEST -> FRONT_WEST;
                default -> FRONT_NORTH;
            };
        };
    }

    /** It draws nothing of its own, so its full shape must not darken the stone round it. */
    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos)
    {
        return 1;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(PART) == FelledMess.Part.CORE ? new FelledMessTile(pos, state) : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, POSE, PART);
    }
}
