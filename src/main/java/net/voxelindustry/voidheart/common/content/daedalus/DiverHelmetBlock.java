package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The Diver's trophy: its brass helmet set down on its collar, the front porthole turned to whoever set it down. Under water, bubbles still rise from its
 * valve now and then, with a quiet wheeze of the pump that is no longer there.
 */
public class DiverHelmetBlock extends Block implements SimpleWaterloggedBlock
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    /** One tick in so many a waterlogged helmet lets bubbles out, and one in so many of those it wheezes. */
    private static final int   BUBBLE_ODDS   = 6;
    private static final int   WHEEZE_ODDS   = 8;
    private static final float WHEEZE_VOLUME = 0.35F;
    /** The valve atop the dome, in blocks. */
    private static final double VALVE_TOP = 14 / 16.0;

    /** The collar, the dome and its valve, the portholes standing out of the dome's front and sides; the same each way round but for the front's. */
    private static final VoxelShape DOME = Shapes.or(
            Block.box(2, 0, 2, 14, 2, 14),
            Block.box(3, 2, 3, 13, 12, 13),
            Block.box(7, 12, 7, 9, 14, 9),
            Block.box(2, 4, 5, 14, 10, 11));
    private static final VoxelShape SHAPE_NORTH = Shapes.or(DOME, Block.box(5, 4, 2, 11, 10, 3));
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(DOME, Block.box(5, 4, 13, 11, 10, 14));
    private static final VoxelShape SHAPE_EAST  = Shapes.or(DOME, Block.box(13, 4, 5, 14, 10, 11));
    private static final VoxelShape SHAPE_WEST  = Shapes.or(DOME, Block.box(2, 4, 5, 3, 10, 11));

    public DiverHelmetBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, WATERLOGGED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return switch (state.getValue(FACING))
        {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
            BlockState neighbour, RandomSource random)
    {
        if (state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbour, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state)
    {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(WATERLOGGED) || random.nextInt(BUBBLE_ODDS) != 0)
            return;
        double x = pos.getX() + 0.5, y = pos.getY() + VALVE_TOP, z = pos.getZ() + 0.5;
        for (int bubble = 0; bubble < 2 + random.nextInt(3); bubble++)
            level.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x + (random.nextDouble() - 0.5) * 0.1, y, z + (random.nextDouble() - 0.5) * 0.1, 0, 0.04, 0);
        if (random.nextInt(WHEEZE_ODDS) == 0)
            level.playLocalSound(x, y, z, VoidHeartSounds.DIVER_HELMET_WHEEZE, SoundSource.BLOCKS, WHEEZE_VOLUME, 0.8F + random.nextFloat() * 0.2F, false);
    }
}
