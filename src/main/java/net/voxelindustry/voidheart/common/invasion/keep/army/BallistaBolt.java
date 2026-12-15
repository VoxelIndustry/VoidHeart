package net.voxelindustry.voidheart.common.invasion.keep.army;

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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A ballista's heavy bolt: flies straight and fast along the line its ballista held, strikes the first player or made creature in its way, throwing them on,
 * and otherwise stands in what it hit a few seconds before it is gone. It flies past the keep's own, leaves no item and is never saved.
 */
public class BallistaBolt extends Entity
{
    private static final EntityDataAccessor<Boolean> DATA_STUCK = SynchedEntityData.defineId(BallistaBolt.class, EntityDataSerializers.BOOLEAN);

    private static final int    MAX_FLIGHT = 40;
    private static final double MARGIN     = 0.3;

    private @Nullable KeepEngine shooter;
    private int                  stuckFor;

    public BallistaBolt(EntityType<? extends BallistaBolt> type, Level level)
    {
        super(type, level);
    }

    /** Looses a bolt from where its ballista holds it, along a heading. */
    public static void loose(ServerLevel level, KeepEngine shooter, Vec3 from, Vec3 heading)
    {
        var bolt = new BallistaBolt(VoidHeartEntities.BALLISTA_BOLT, level);
        bolt.shooter = shooter;
        bolt.setPos(from);
        var motion = heading.normalize().scale(KeepBalance.BOLT_SPEED);
        bolt.setDeltaMovement(motion);
        bolt.face(motion);
        level.addFreshEntity(bolt);
    }

    public boolean isStuck()
    {
        return entityData.get(DATA_STUCK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STUCK, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (isStuck())
        {
            setDeltaMovement(Vec3.ZERO);
            if (!level().isClientSide() && ++stuckFor > KeepBalance.BOLT_STUCK_TICKS)
                discard();
            return;
        }
        var from = position();
        var motion = getDeltaMovement();
        var to = from.add(motion);
        if (level() instanceof ServerLevel level)
        {
            if (tickCount > MAX_FLIGHT)
            {
                discard();
                return;
            }
            var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (wall.getType() != HitResult.Type.MISS)
                to = wall.getLocation();
            var struck = ProjectileUtil.getEntityHitResult(level, this, from, to, getBoundingBox().expandTowards(motion).inflate(1), this::strikes, (float) MARGIN);
            if (struck != null)
            {
                strike(level, (LivingEntity) struck.getEntity(), motion);
                return;
            }
            if (wall.getType() != HitResult.Type.MISS)
            {
                setPos(wall.getLocation().subtract(motion.normalize().scale(0.25)));
                stick(level, wall.getLocation(), motion);
                return;
            }
        }
        setPos(to);
        face(motion);
    }

    private boolean strikes(Entity entity)
    {
        return entity instanceof LivingEntity living && living.isAlive() && !(living instanceof KeepEngine) && !(living instanceof KeepTroop)
               && !living.isSpectator() && !(living instanceof net.minecraft.world.entity.player.Player player && player.isCreative());
    }

    private void strike(ServerLevel level, LivingEntity struck, Vec3 motion)
    {
        DamageSource source = level.damageSources().mobProjectile(this, shooter);
        if (struck.hurtServer(level, source, KeepBalance.BOLT_DAMAGE))
        {
            var push = motion.normalize();
            struck.knockback(KeepBalance.BOLT_THROW, -push.x, -push.z, source, KeepBalance.BOLT_DAMAGE);
        }
        level.playSound(null, struck.getX(), struck.getY(), struck.getZ(), VoidHeartSounds.BALLISTA_BOLT_STRIKE, SoundSource.HOSTILE, 1.4F, 0.8F + random.nextFloat() * 0.2F);
        discard();
    }

    private void stick(ServerLevel level, Vec3 at, Vec3 motion)
    {
        entityData.set(DATA_STUCK, true);
        setDeltaMovement(Vec3.ZERO);
        var block = level.getBlockState(net.minecraft.core.BlockPos.containing(at.add(motion.normalize().scale(0.1))));
        if (block.isAir())
            block = level.getBlockState(net.minecraft.core.BlockPos.containing(at));
        if (!block.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.1);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.BALLISTA_BOLT_THUD, SoundSource.HOSTILE, 1.4F, 0.8F + random.nextFloat() * 0.2F);
    }

    private void face(Vec3 motion)
    {
        if (motion.lengthSqr() < 1e-6)
            return;
        setYRot(EngineAim.yaw(motion));
        setXRot(EngineAim.pitch(motion));
        yRotO = getYRot();
        xRotO = getXRot();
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
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < 128 * 128;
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
