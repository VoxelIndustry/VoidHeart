package net.voxelindustry.voidheart.common.content.glassed;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Looks like the dunes around it, and holds whatever stands on it on a floor that sinks under it. Each creature keeps its own depth on both sides, so
 * the floor it meets is its own: a player and a mob in the same patch sink apart. Buried past the eyes, vanilla suffocation does the rest.
 * Crabs burrow through it and stand on it as on any sand.
 */
public class SinkingSandBlock extends Block
{
    public static final AttachmentType<Sunk> SUNK = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "sunk_in_sand"));

    private static final int MAX_PATCH_DEPTH = 6;
    private static final int SHAPE_STEPS = 32;
    private static final VoxelShape[] FLOORS = new VoxelShape[SHAPE_STEPS + 1];
    private static final double RISING = 0.1;
    private static final int PUFF_ONE_IN = 3;

    static
    {
        for (int step = 0; step <= SHAPE_STEPS; step++)
            FLOORS[step] = step == 0 ? Shapes.empty() : Shapes.box(0, 0, 0, 1, step / (double) SHAPE_STEPS, 1);
    }

    /** One creature's hold in the sand, on the side that moves it. */
    public static final class Sunk
    {
        double depth;
        long touched = Long.MIN_VALUE / 2;
        boolean wasRising;
    }

    public SinkingSandBlock(Properties properties)
    {
        super(properties);
    }

    public static boolean isImmune(Entity entity)
    {
        return !(entity instanceof LivingEntity) || entity instanceof CorruptedCrab || entity instanceof Sandclad || entity.isSpectator();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (!(context instanceof EntityCollisionContext entityContext))
            return Shapes.block();
        var entity = entityContext.getEntity();
        // A player's sinking is worked out by their own client, which moves them; the server replaying it would only fight it. Its check of
        // a player's move asks with a placement context, so this comes first, or it would snap them back up every tick
        if (entity instanceof Player && !isImmune(entity) && !entity.level().isClientSide())
            return Shapes.empty();
        if (context.isPlacement() || entity == null || isImmune(entity))
            return Shapes.block();

        var sunk = entity.getAttached(SUNK);
        if (sunk == null || !SinkingSand.isHeld(sunk.touched, entity.level().getGameTime()))
            return Shapes.block();

        double floor = SinkingSand.floorInBlock(surface(level, pos), sunk.depth, pos.getY(), entity.getY());
        return FLOORS[(int) Math.floor(floor * SHAPE_STEPS)];
    }

    /** What decides whether a creature is in the sand is the whole block, not the floor it stands on. */
    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity)
    {
        return Shapes.block();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        hold(level, pos, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise)
    {
        hold(level, pos, entity);
    }

    private void hold(Level level, BlockPos pos, Entity entity)
    {
        if (isImmune(entity) || entity instanceof Player && !level.isClientSide())
            return;

        long time = level.getGameTime();
        var sunk = entity.getAttachedOrCreate(SUNK, Sunk::new);
        if (sunk.touched == time)
            return;
        if (!SinkingSand.isHeld(sunk.touched, time))
        {
            sunk.depth = 0;
            sunk.wasRising = false;
        }
        sunk.touched = time;

        var motion = entity.getDeltaMovement();
        boolean rising = motion.y > RISING;
        if (rising && !sunk.wasRising)
        {
            sunk.depth = SinkingSand.jump(sunk.depth);
            if (motion.y > SinkingSand.JUMP_VELOCITY)
                motion = motion.with(net.minecraft.core.Direction.Axis.Y, SinkingSand.JUMP_VELOCITY);
        }
        else
            sunk.depth = SinkingSand.sink(sunk.depth, patchDepth(level, pos));
        sunk.wasRising = rising;
        entity.setDeltaMovement(motion.x * SinkingSand.DRAG, motion.y, motion.z * SinkingSand.DRAG);

        if ((motion.horizontalDistanceSqr() > 1.0E-4 || rising) && level.getRandom().nextInt(PUFF_ONE_IN) == 0)
            puff(level, entity, surface(level, pos));
    }

    private void puff(Level level, Entity entity, double surface)
    {
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, defaultBlockState());
        var random = level.getRandom();
        if (level instanceof ServerLevel server)
            server.sendParticles(particle, entity.getX(), surface, entity.getZ(), 2, 0.2, 0, 0.2, 0.05);
        else
        {
            for (int i = 0; i < 2; i++)
                level.addParticle(particle, entity.getX() + (random.nextDouble() - 0.5) * 0.6, surface, entity.getZ() + (random.nextDouble() - 0.5) * 0.6, 0, 0.05, 0);
        }
        if (random.nextInt(4) == 0)
            level.playLocalSound(entity.getX(), surface, entity.getZ(), SoundEvents.SAND_STEP, SoundSource.BLOCKS, 0.4F, 0.6F, false);
    }

    /** The top of the patch above this block. */
    private double surface(BlockGetter level, BlockPos pos)
    {
        var cursor = pos.mutable();
        for (int up = 0; up < MAX_PATCH_DEPTH && level.getBlockState(cursor.move(0, 1, 0)).is(this); up++)
        {
        }
        return cursor.getY();
    }

    /** How far down the sand goes from the top of the patch, which is as far as anything sinks. */
    private double patchDepth(BlockGetter level, BlockPos pos)
    {
        var cursor = pos.mutable();
        int below = 0;
        while (below < MAX_PATCH_DEPTH && level.getBlockState(cursor.move(0, -1, 0)).is(this))
            below++;
        return surface(level, pos) - (pos.getY() - below);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighborState, net.minecraft.core.Direction direction)
    {
        return neighborState.is(this) || super.skipRendering(state, neighborState, direction);
    }
}
