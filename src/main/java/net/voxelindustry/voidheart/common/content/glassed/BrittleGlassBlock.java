package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Glass the flash left thin. Anything that walks onto it sets it cracking, three pings a quarter second apart, then it shatters and its whole
 * neighbours give way after it, so a patch opens outward from the first step. A broken cell mends from the rim in, as a plate at floor level whose
 * hole closes over three minutes, and never over whatever stands in it. Glass broken this way drops nothing.
 */
public class BrittleGlassBlock extends FusedGlassBlock
{
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, BrittleGlassStage.values().length - 1);
    /** The dim amber of a fresh mending edge. */
    public static final int MEND_LIGHT = 3;
    private static final VoxelShape PLATE = Block.box(0, 14, 0, 16, 16, 16);
    private static final float[] PING_PITCH = { 1.2F, 1.5F, 1.8F };

    public BrittleGlassBlock(Properties properties)
    {
        super(properties.lightLevel(state -> stage(state).isMending() ? MEND_LIGHT : 0));
        registerDefaultState(getStateDefinition().any().setValue(STAGE, BrittleGlassStage.WHOLE.ordinal()));
    }

    public static BrittleGlassStage stage(BlockState state)
    {
        return BrittleGlassStage.of(state.getValue(STAGE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        var stage = stage(state);
        if (stage.bearsWeight())
            return Shapes.block();
        return stage.isMending() ? PLATE : Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return stage(state).bearsWeight() ? Shapes.block() : Shapes.empty();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        super.stepOn(level, pos, state, entity);
        if (!(level instanceof ServerLevel server))
            return;
        // The Sandclad's weight goes straight through while clad; bare, its glass is too light to crack it
        if (entity instanceof Sandclad sandclad)
        {
            if (sandclad.breaksGlass())
                breakUnder(server, pos, state);
            return;
        }
        if (stage(state) == BrittleGlassStage.WHOLE && entity instanceof LivingEntity && !entity.isSpectator())
            crack(server, pos, state);
    }

    /** Breaks a cell that still bears weight at once, without its warning, and sets its neighbours giving way as a step would. */
    public void breakUnder(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!stage(state).bearsWeight())
            return;
        level.setBlock(pos, state.setValue(STAGE, BrittleGlassStage.BROKEN.ordinal()), Block.UPDATE_ALL);
        shatter(level, pos, state);
        level.scheduleTick(pos, this, BrittleGlassStage.BROKEN.delay());
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        var stage = stage(state);
        // A whole cell only ticks when a neighbour broke beside it
        if (stage == BrittleGlassStage.WHOLE)
        {
            crack(level, pos, state);
            return;
        }
        var next = stage.next(besideWhole(level, pos), isOccupied(level, pos));

        if (next != stage)
            level.setBlock(pos, state.setValue(STAGE, next.ordinal()), Block.UPDATE_ALL);
        if (next.isCracking())
            ping(level, pos, next);
        else if (next == BrittleGlassStage.BROKEN && stage.isCracking())
            shatter(level, pos, state);

        if (next != BrittleGlassStage.WHOLE)
            level.scheduleTick(pos, this, next.delay());
    }

    private void crack(ServerLevel level, BlockPos pos, BlockState state)
    {
        level.setBlock(pos, state.setValue(STAGE, BrittleGlassStage.CRACKED_1.ordinal()), Block.UPDATE_ALL);
        ping(level, pos, BrittleGlassStage.CRACKED_1);
        level.scheduleTick(pos, this, BrittleGlassStage.CRACK_STEP_TICKS);
    }

    private void ping(ServerLevel level, BlockPos pos, BrittleGlassStage stage)
    {
        float pitch = PING_PITCH[stage.ordinal() - BrittleGlassStage.CRACKED_1.ordinal()];
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, pitch);
    }

    private void shatter(ServerLevel level, BlockPos pos, BlockState whole)
    {
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, pos, Block.getId(whole.setValue(STAGE, BrittleGlassStage.WHOLE.ordinal())));
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            var side = pos.relative(direction);
            var neighbour = level.getBlockState(side);
            if (neighbour.is(this) && stage(neighbour) == BrittleGlassStage.WHOLE && !level.getBlockTicks().hasScheduledTick(side, this))
                level.scheduleTick(side, this, BrittleGlassStage.SPREAD_TICKS);
        }
    }

    /** Whole glass or other solid ground on a side, which a broken cell mends out from. */
    private boolean besideWhole(Level level, BlockPos pos)
    {
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            var side = pos.relative(direction);
            var neighbour = level.getBlockState(side);
            if (neighbour.is(this) ? stage(neighbour) == BrittleGlassStage.WHOLE : neighbour.isFaceSturdy(level, side, direction.getOpposite()))
                return true;
        }
        return false;
    }

    private static boolean isOccupied(Level level, BlockPos pos)
    {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).deflate(0.01), entity -> !entity.isSpectator()).isEmpty();
    }
}
