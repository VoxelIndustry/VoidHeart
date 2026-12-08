package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteString;

import java.util.Locale;

/**
 * A trap in the stage, boards like the rest but for a thin seam. Stepped on, it creaks for a moment, then it and every trap joined to it swing down and
 * drop whatever stands there into the understage, and swing shut a few seconds later, so the way back up is the stage stairs. Mobs fall as players do.
 * <p>
 * The flap hangs from its {@code facing} edge while open.
 */
public class StageTrapBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);

    public static final int CREAK_TICKS = 5;
    public static final int OPEN_TICKS = 60;
    /** How many joined traps one step can spring, so a whole stage never opens at once. */
    public static final int MOST_JOINED = 12;
    private static final int RETRY_SHUT_TICKS = 10;
    private static final VoxelShape OPEN_SHAPE = Block.box(0, 0, 0, 16, 16, 2);

    public enum Phase implements StringRepresentable
    {
        CLOSED,
        CREAKING,
        OPEN;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public StageTrapBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PHASE, Phase.CLOSED));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PHASE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        if (level instanceof ServerLevel server && state.getValue(PHASE) == Phase.CLOSED && springs(entity))
            spring(server, pos);
        super.stepOn(level, pos, state, entity);
    }

    private static boolean springs(Entity entity)
    {
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator();
    }

    /**
     * Starts the trap at {@code pos} and every closed trap joined to it creaking.
     */
    public static void spring(ServerLevel level, BlockPos pos)
    {
        var joined = StageTraps.joined(pos, at -> isClosedTrap(level, at), MOST_JOINED);
        for (var trap : joined)
        {
            level.setBlock(trap, level.getBlockState(trap).setValue(PHASE, Phase.CREAKING), Block.UPDATE_CLIENTS);
            level.scheduleTick(trap, level.getBlockState(trap).getBlock(), CREAK_TICKS);
        }
        level.playSound(null, pos, TheatreSounds.TRAP_CREAK, SoundSource.BLOCKS, 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    private static boolean isClosedTrap(BlockGetter level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof StageTrapBlock && state.getValue(PHASE) == Phase.CLOSED;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        switch (state.getValue(PHASE))
        {
            case CREAKING ->
            {
                level.setBlock(pos, state.setValue(PHASE, Phase.OPEN), Block.UPDATE_ALL);
                level.scheduleTick(pos, this, OPEN_TICKS);
                if (random.nextInt(3) == 0)
                    level.playSound(null, pos, TheatreSounds.TRAP_OPEN, SoundSource.BLOCKS, 1, 0.8F + random.nextFloat() * 0.3F);
            }
            case OPEN ->
            {
                // Nothing is shut inside the boards: whatever hangs in the opening keeps it open a little longer
                if (!level.getEntitiesOfClass(Entity.class, new AABB(pos), entity -> !entity.isSpectator() && !(entity instanceof MarionetteString)).isEmpty())
                {
                    level.scheduleTick(pos, this, RETRY_SHUT_TICKS);
                    return;
                }
                level.setBlock(pos, state.setValue(PHASE, Phase.CLOSED), Block.UPDATE_ALL);
                if (random.nextInt(3) == 0)
                    level.playSound(null, pos, TheatreSounds.TRAP_SHUT, SoundSource.BLOCKS, 1, 0.9F + random.nextFloat() * 0.2F);
            }
            default ->
            {
            }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(PHASE) != Phase.CREAKING)
            return;
        // Dust shaken loose from under the boards, and the boards themselves trembling
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < 3; i++)
            level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0, -0.05, 0);
        level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() + 1.02, pos.getZ() + random.nextDouble(), 0, 0.02, 0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (state.getValue(PHASE) != Phase.OPEN)
            return Shapes.block();
        return switch (state.getValue(FACING))
        {
            case SOUTH -> Block.box(0, 0, 14, 16, 16, 16);
            case EAST -> Block.box(14, 0, 0, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, 2, 16, 16);
            default -> OPEN_SHAPE;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(PHASE) == Phase.OPEN ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return state.getValue(PHASE) == Phase.OPEN;
    }
}
