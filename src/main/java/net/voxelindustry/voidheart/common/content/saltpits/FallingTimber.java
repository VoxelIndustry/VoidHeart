package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * A piece of rotten scaffolding that gave way. It drops, turning a little as it goes, and bursts into splinters where it lands, leaving nothing.
 */
public class FallingTimber extends Entity
{
    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(FallingTimber.class, EntityDataSerializers.BLOCK_STATE);

    private static final double GRAVITY = 0.05;
    private static final double DRAG = 0.98;
    private static final int MAX_TICKS = 100;
    private static final int SPLINTERS = 24;
    private static final double SPLINTER_SPREAD = 0.4;

    public FallingTimber(EntityType<? extends FallingTimber> type, Level level)
    {
        super(type, level);
    }

    static void drop(ServerLevel level, BlockPos pos, BlockState state)
    {
        var timber = new FallingTimber(SaltPitsContent.FALLING_TIMBER, level);
        timber.entityData.set(DATA_STATE, state);
        timber.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        level.addFreshEntity(timber);
    }

    public BlockState state()
    {
        return entityData.get(DATA_STATE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STATE, SaltPitsContent.ROTTEN_TIMBER.defaultBlockState());
    }

    @Override
    public void tick()
    {
        super.tick();
        var motion = getDeltaMovement();
        setDeltaMovement(motion.x * DRAG, (motion.y - GRAVITY) * DRAG, motion.z * DRAG);
        move(MoverType.SELF, getDeltaMovement());

        if (level() instanceof ServerLevel server && (onGround() || verticalCollisionBelow || tickCount > MAX_TICKS))
            splinter(server);
    }

    private void splinter(ServerLevel level)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state()), getX(), getY() + 0.3, getZ(), SPLINTERS, SPLINTER_SPREAD, 0.2, SPLINTER_SPREAD, 0.1);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ROTTEN_TIMBER_SPLINTER, SoundSource.BLOCKS, 1, 0.9F + random.nextFloat() * 0.2F);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
