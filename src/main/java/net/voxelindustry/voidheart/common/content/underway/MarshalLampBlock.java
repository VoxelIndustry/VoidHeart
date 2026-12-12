package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * The Marshal's trophy: its signal lamp on a voidstone foot, its lens behind three shutters. Given a redstone signal, its shutters clack open and shut
 * and it flashes amber while the signal lasts, as it signalled whom it marked.
 */
public class MarshalLampBlock extends Block
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** How long its shutters stand open, then shut, as it flashes. */
    public static final int OPEN_TICKS = 6;
    public static final int SHUT_TICKS = 6;
    public static final int LIGHT = 10;
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(7, 2, 7, 9, 5, 9),
            Block.box(4.5, 5, 4.5, 11.5, 12, 11.5));

    public MarshalLampBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, POWERED, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston)
    {
        if (!level.isClientSide() && !old.is(this))
            level.scheduleTick(pos, this, 1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston)
    {
        boolean powered = level.hasNeighborSignal(pos);
        if (level.isClientSide() || powered == state.getValue(POWERED))
            return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered)
            level.scheduleTick(pos, this, 1);
    }

    /** While powered it flashes, its shutters clacking open and shut; unpowered, it shuts and stays dark. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        boolean powered = level.hasNeighborSignal(pos);
        boolean lit = powered && !state.getValue(LIT);
        if (state.getValue(POWERED) != powered || state.getValue(LIT) != lit)
            level.setBlock(pos, state.setValue(POWERED, powered).setValue(LIT, lit), Block.UPDATE_CLIENTS);
        if (lit != state.getValue(LIT))
            level.playSound(null, pos, VoidHeartSounds.MARSHAL_TROPHY_FLASH, SoundSource.BLOCKS, 1.0F, lit ? 1.1F : 0.9F);
        if (powered)
            level.scheduleTick(pos, this, lit ? OPEN_TICKS : SHUT_TICKS);
    }
}
