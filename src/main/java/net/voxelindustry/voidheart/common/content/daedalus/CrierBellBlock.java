package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * The Crier's trophy: its brass bell-mouth on a voidstone foot, turned to face whoever set it down. Given a redstone signal it moans low now and then,
 * breathing a little ash out of its mouth, harmlessly; it deafens no one.
 */
public class CrierBellBlock extends Block
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** The first moan comes soon after it is powered, the others at a slow, uneven pace. */
    private static final int   FIRST_MOAN  = 4;
    private static final int   MOAN_EVERY  = 70;
    private static final int   MOAN_SPREAD = 40;
    private static final float MOAN_VOLUME = 1.2F;
    private static final int   ASH         = 6;

    /** Shapes facing north, its mouth opening toward -z. */
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(7, 2, 7, 9, 6, 9),
            Block.box(5, 6, 5, 11, 11, 10),
            Block.box(3, 4, 2, 13, 14, 5),
            Block.box(2, 3, 1, 14, 15, 2));
    private static final VoxelShape SHAPE_SOUTH = rotate(SHAPE_NORTH, 2);
    private static final VoxelShape SHAPE_EAST  = rotate(SHAPE_NORTH, 1);
    private static final VoxelShape SHAPE_WEST  = rotate(SHAPE_NORTH, 3);

    public CrierBellBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    /** The shape turned a quarter round clockwise seen from above, the given number of times. */
    private static VoxelShape rotate(VoxelShape shape, int quarters)
    {
        var turned = shape;
        for (int quarter = 0; quarter < quarters; quarter++)
        {
            var result = new VoxelShape[] { Shapes.empty() };
            turned.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
                    result[0] = Shapes.or(result[0], Shapes.box(1 - maxZ, minY, minX, 1 - minZ, maxY, maxX)));
            turned = result[0];
        }
        return turned;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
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
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        if (state.getValue(POWERED) && !oldState.is(this))
            level.scheduleTick(pos, this, FIRST_MOAN);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston)
    {
        boolean powered = level.hasNeighborSignal(pos);
        if (level.isClientSide() || powered == state.getValue(POWERED))
            return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered)
            level.scheduleTick(pos, this, FIRST_MOAN);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(POWERED))
            return;
        var mouth = Vec3.atCenterOf(pos).relative(state.getValue(FACING), 0.45);
        level.playSound(null, mouth.x, mouth.y, mouth.z, VoidHeartSounds.CRIER_BELL_MOAN, SoundSource.BLOCKS, MOAN_VOLUME, 0.85F + random.nextFloat() * 0.15F);
        var facing = state.getValue(FACING);
        level.sendParticles(ParticleTypes.WHITE_ASH, mouth.x, mouth.y, mouth.z, ASH, 0.2, 0.2, 0.2, 0.02);
        level.sendParticles(ParticleTypes.SMALL_GUST, mouth.x + facing.getStepX() * 0.3, mouth.y, mouth.z + facing.getStepZ() * 0.3, 1, 0, 0, 0, 0);
        level.scheduleTick(pos, this, MOAN_EVERY + random.nextInt(MOAN_SPREAD));
    }
}
