package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * A gem eye flung from the Peacock's fanned train. It flies straight, cuts whatever it strikes but another Peacock, shatters resonant crystal it
 * meets, and breaks apart into nothing: the volley's crystal is spent.
 */
public class PeacockGem extends Projectile
{
    private static final EntityDataAccessor<Boolean> DATA_RUBRUM = SynchedEntityData.defineId(PeacockGem.class, EntityDataSerializers.BOOLEAN);

    public PeacockGem(EntityType<? extends PeacockGem> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    public PeacockGem(Level level, LivingEntity owner, Vec3 from, Vec3 direction, GeodeCrystal crystal)
    {
        this(VoidHeartEntities.PEACOCK_GEM, level);
        setOwner(owner);
        entityData.set(DATA_RUBRUM, crystal == GeodeCrystal.RUBRUM);
        setPos(from.x, from.y - getBbHeight() / 2, from.z);
        setDeltaMovement(direction.scale(PeacockTrain.GEM_SPEED));
    }

    public GeodeCrystal crystal()
    {
        return entityData.get(DATA_RUBRUM) ? GeodeCrystal.RUBRUM : GeodeCrystal.AZURIUM;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_RUBRUM, false);
    }

    @Override
    public void tick()
    {
        super.tick();

        if (!level().isClientSide())
        {
            if (tickCount * PeacockTrain.GEM_SPEED >= PeacockTrain.GEM_RANGE)
            {
                breakApart((ServerLevel) level());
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

        setPos(position().add(getDeltaMovement()));
        if (level().isClientSide() && tickCount % 2 == 0)
            level().addParticle(GeodeContent.sparkleParticle(crystal()), getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        return super.canHitEntity(entity) && entity instanceof LivingEntity && !(entity instanceof Peacock);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit)
    {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity living)
        {
            // A volley lands together, so a hit's hurt cooldown would swallow every gem after the first
            living.damageCooldownTime = 0;
            living.hurtServer(level, damageSources().mobProjectile(this, getOwner() instanceof LivingEntity owner ? owner : null), PeacockTrain.GEM_DAMAGE);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit)
    {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel level)
        {
            var state = level.getBlockState(hit.getBlockPos());
            if (GeodeHazards.isResonant(state))
                GeodeHazards.shatter(level, hit.getBlockPos(), state);
        }
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (level() instanceof ServerLevel level)
            breakApart(level);
    }

    private void breakApart(ServerLevel level)
    {
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.PEACOCK_GEM_HIT, SoundSource.HOSTILE, 0.8F, 0.9F + random.nextFloat() * 0.3F);
        level.sendParticles(GeodeContent.shardParticle(crystal()), getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.12);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }
}
