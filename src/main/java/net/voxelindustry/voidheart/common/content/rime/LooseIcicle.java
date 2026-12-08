package net.voxelindustry.voidheart.common.content.rime;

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
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * An icicle shaken out of its ceiling. It hangs where it was for a moment, shaking and shedding a trickle of ice down to the spot it will strike, then falls,
 * hurts whatever it passes through, and shatters on the floor. It leaves nothing, so a hall it fell in stays safe.
 */
public class LooseIcicle extends Entity
{
    public static final int HOLD_TICKS = 15;
    public static final float DAMAGE = 6;
    public static final float LONG_DAMAGE = 8;

    private static final EntityDataAccessor<Integer> DATA_LENGTH = SynchedEntityData.defineId(LooseIcicle.class, EntityDataSerializers.INT);

    private static final double GRAVITY = 0.06;
    private static final double DRAG = 0.98;
    private static final double MAX_FALL_SPEED = 1.6;
    private static final int MAX_FALL_TICKS = 80;
    private static final float WIDTH = 0.5F;
    private static final int SHARDS_PER_BLOCK = 14;
    private static final double SHARD_SPREAD = 0.35;
    private static final double SHARD_SPEED = 0.12;
    private static final float SHATTER_PITCH = 0.8F;
    private static final float RELEASE_PITCH = 1.4F;

    private final Set<UUID> struck = new HashSet<>();

    public LooseIcicle(EntityType<? extends LooseIcicle> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    static LooseIcicle hang(ServerLevel level, BlockPos tip, int length)
    {
        var icicle = new LooseIcicle(RimeContent.LOOSE_ICICLE, level);
        icicle.entityData.set(DATA_LENGTH, length);
        icicle.refreshDimensions();
        icicle.setPos(tip.getX() + 0.5, tip.getY(), tip.getZ() + 0.5);
        level.addFreshEntity(icicle);
        return icicle;
    }

    public int length()
    {
        return entityData.get(DATA_LENGTH);
    }

    public boolean isHanging()
    {
        return tickCount < HOLD_TICKS;
    }

    /**
     * The block drawn at each height of the column, from its tip up.
     */
    public BlockState segment(int fromTip)
    {
        return RimeContent.ICICLE.defaultBlockState().setValue(RimeIcicleBlock.SEGMENT, RimeIcicleBlock.segmentAt(fromTip, length()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_LENGTH, 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_LENGTH.equals(accessor))
            refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        return EntityDimensions.fixed(WIDTH, length());
    }

    @Override
    public void tick()
    {
        super.tick();
        if (isHanging())
        {
            setDeltaMovement(Vec3.ZERO);
            if (level().isClientSide())
                RimeEffects.icicleShaking(this);
            return;
        }

        if (tickCount == HOLD_TICKS && level() instanceof ServerLevel server)
            server.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ICICLE_FALL, SoundSource.BLOCKS, 1, RELEASE_PITCH);

        var motion = getDeltaMovement();
        setDeltaMovement(0, Math.max(-MAX_FALL_SPEED, (motion.y - GRAVITY) * DRAG), 0);
        move(MoverType.SELF, getDeltaMovement());

        if (level() instanceof ServerLevel server)
        {
            strike(server);
            if (onGround() || verticalCollisionBelow || tickCount > HOLD_TICKS + MAX_FALL_TICKS)
                shatter(server);
        }
    }

    private void strike(ServerLevel level)
    {
        List<LivingEntity> under = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), entity -> entity.isAlive() && !struck.contains(entity.getUUID()));
        if (under.isEmpty())
            return;

        DamageSource source = level.damageSources().fallingStalactite(this);
        float damage = length() >= RimeIcicleBlock.MAX_LENGTH ? LONG_DAMAGE : DAMAGE;
        for (var entity : under)
        {
            struck.add(entity.getUUID());
            entity.hurtServer(level, source, damage);
        }
    }

    private void shatter(ServerLevel level)
    {
        var shard = new BlockParticleOption(ParticleTypes.BLOCK, segment(0));
        int count = SHARDS_PER_BLOCK * length();
        level.sendParticles(shard, getX(), getY() + 0.2, getZ(), count, SHARD_SPREAD, 0.15, SHARD_SPREAD, SHARD_SPEED);
        level.sendParticles(RimeContent.FLAKE_PARTICLE, getX(), getY() + 0.3, getZ(), count / 2, SHARD_SPREAD, 0.2, SHARD_SPREAD, SHARD_SPEED);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ICICLE_SHATTER, SoundSource.BLOCKS, 1, SHATTER_PITCH);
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
