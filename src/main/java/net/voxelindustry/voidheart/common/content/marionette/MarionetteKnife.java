package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import org.jspecify.annotations.Nullable;

/**
 * A painted knife a Jester throws from high on its strings. It drops a little as it flies, tumbles end over end, and is gone once it strikes anything.
 */
public class MarionetteKnife extends Projectile
{
    private static final int MAX_TICKS = 60;
    private static final ItemParticleOption SHARDS = new ItemParticleOption(ParticleTypes.ITEM, Items.IRON_NUGGET);

    /** Whoever it was sent at, which it strikes even once its owner has turned to another. */
    private @Nullable LivingEntity target;

    public MarionetteKnife(EntityType<? extends MarionetteKnife> type, Level level)
    {
        super(type, level);
    }

    public MarionetteKnife(Level level, LivingEntity thrower, LivingEntity target, Vec3 from)
    {
        this(VoidHeartEntities.MARIONETTE_KNIFE, level);
        setOwner(thrower);
        this.target = target;
        setPos(from.x, from.y - getBbHeight() / 2, from.z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
    }

    @Override
    protected double getDefaultGravity()
    {
        return MarionetteBalance.KNIFE_GRAVITY;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
        {
            if (tickCount > MAX_TICKS)
            {
                discard();
                return;
            }
            var hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS)
            {
                hitTargetOrDeflectSelf(hit);
                if (isRemoved())
                    return;
            }
        }
        applyGravity();
        setPos(position().add(getDeltaMovement()));
        updateRotation();
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        return super.canHitEntity(entity) && (entity instanceof Player || entity == target);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit)
    {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity living)
            living.hurtServer(level, damageSources().thrown(this, getOwner()), MarionetteBalance.KNIFE_DAMAGE);
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (level() instanceof ServerLevel level)
        {
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.MARIONETTE_KNIFE_HIT, SoundSource.HOSTILE, 0.8F, 1);
            level.sendParticles(SHARDS, getX(), getY(), getZ(), 5, 0.05, 0.05, 0.05, 0.08);
            discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }
}
