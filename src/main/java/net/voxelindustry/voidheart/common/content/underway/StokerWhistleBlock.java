package net.voxelindustry.voidheart.common.content.underway;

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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * The Stoker's trophy: its whistle on a voidstone foot, over the valve and lever that blew it. Given a redstone signal, it shrills once with a jet of steam,
 * and breathes steam from its mouth while the signal lasts.
 */
public class StokerWhistleBlock extends Block
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** The height of its bell's mouth, where its steam leaves it. */
    private static final double MOUTH = 10.5 / 16;
    private static final int JET = 10;
    private static final float BREATH_CHANCE = 0.6F;
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(6, 2, 6, 10, 8, 10),
            Block.box(5, 8, 5, 11, 16, 11));

    public StokerWhistleBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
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
        return SHAPE;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston)
    {
        boolean powered = level.hasNeighborSignal(pos);
        if (level.isClientSide() || powered == state.getValue(POWERED))
            return;
        level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        if (powered && level instanceof ServerLevel server)
        {
            // It shrills as the signal comes, and only then
            level.playSound(null, pos, VoidHeartSounds.STOKER_TROPHY_WHISTLE, SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
            server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + MOUTH, pos.getZ() + 0.5, JET, 0.2, 0.05, 0.2, 0.06);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(POWERED) || random.nextFloat() > BREATH_CHANCE)
            return;
        double angle = random.nextDouble() * Math.PI * 2;
        level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5 + Math.cos(angle) * 0.32, pos.getY() + MOUTH, pos.getZ() + 0.5 + Math.sin(angle) * 0.32,
                Math.cos(angle) * 0.03, 0.03, Math.sin(angle) * 0.03);
    }
}
