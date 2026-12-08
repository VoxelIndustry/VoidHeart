package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A wall the flash bleached around someone standing before it, who kept the stone behind them dark: a figure two blocks tall on one face. Its halves are
 * blocks of their own, so a lower half set down takes a pose from where it stands, and one set on a lower half becomes its upper half.
 */
public class ShadowedSandstoneBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Walking, reaching, sitting, a pair, kneeling, arms raised. */
    public static final IntegerProperty POSE = IntegerProperty.create("pose", 0, 5);
    public static final int POSES = 6;

    public ShadowedSandstoneBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(POSE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, HALF, POSE);
    }

    /** A pose picked from a position, the same for every block of a wall that asks with its lower half's place. */
    public static int poseAt(BlockPos lower)
    {
        return Math.floorMod((int) (lower.asLong() * 0x9E3779B97F4A7C15L >>> 32), POSES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var pos = context.getClickedPos();
        var below = context.getLevel().getBlockState(pos.below());
        if (below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER)
            return below.setValue(HALF, DoubleBlockHalf.UPPER);
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(POSE, poseAt(pos));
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
}
