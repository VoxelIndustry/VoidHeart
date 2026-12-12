package net.voxelindustry.voidheart.common.content.abomination.chime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.TwoHighBlock;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A wind chime: a dark wood post two blocks tall whose bronze crook hangs a ring of five tin-lead tubes out over its face. Guardians keep to the nearest
 * one. Its ring and tubes are drawn by its renderer, which also turns and sounds them; the post and crook are its block models.
 */
public class WindChimeBlock extends TwoHighBlock<DoubleBlockHalf>
{
    public static final EnumProperty<Direction>       FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF   = BlockStateProperties.DOUBLE_BLOCK_HALF;

    // Facing north: the post stands at the back, the crook reaches out over the front
    private static final VoxelShape LOWER_NORTH = Shapes.or(
            Block.box(6, 0, 11, 10, 16, 15),
            Block.box(5, 0, 10, 11, 2, 16));
    private static final VoxelShape UPPER_NORTH = Shapes.or(
            Block.box(6, 0, 11, 10, 11, 15),
            Block.box(7, 11, 3, 9, 13, 15),
            Block.box(7, 9, 3, 9, 11, 5));

    private static final Map<Direction, VoxelShape> LOWER         = Shapes.rotateHorizontal(LOWER_NORTH);
    private static final Map<Direction, VoxelShape> UPPER         = Shapes.rotateHorizontal(UPPER_NORTH);
    private static final Map<Direction, VoxelShape> LOWER_OUTLINE = Shapes.rotateHorizontal(Shapes.or(LOWER_NORTH, UPPER_NORTH.move(0, 1, 0)));
    private static final Map<Direction, VoxelShape> UPPER_OUTLINE = Shapes.rotateHorizontal(Shapes.or(UPPER_NORTH, LOWER_NORTH.move(0, -1, 0)));

    public WindChimeBlock(Properties properties)
    {
        super(properties, DoubleBlockHalf.LOWER, DoubleBlockHalf.UPPER);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected EnumProperty<DoubleBlockHalf> partProperty()
    {
        return HALF;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    protected VoxelShape halfShape(BlockState state, boolean upper)
    {
        return (upper ? UPPER : LOWER).get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape outline(BlockState state, boolean upper)
    {
        return (upper ? UPPER_OUTLINE : LOWER_OUTLINE).get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    /** Stands its crook out toward whoever sets it down, so the ring hangs before them. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected BlockEntity newLowerEntity(BlockPos pos, BlockState state)
    {
        return new WindChimeTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != AbominationContent.WIND_CHIME_TILE || !isLower(state) || !level.isClientSide())
            return null;
        return (tickLevel, pos, tickState, tile) -> ((WindChimeTile) tile).tickClient();
    }

    /** The lower half's position, where the chime's block entity lives. */
    public static BlockPos base(BlockPos pos, BlockState state)
    {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }
}
