package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.PlayerPull;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/**
 * A bolt of the forge master's repeater. Through whoever it strikes it goes into the floor under them and ties them there by a thread, which lets them no
 * further than its length and which one blow on the bolt cuts. Reeled in, it draws them to itself and bursts. Never saved.
 */
public class ForgeBolt extends Projectile
{
    private static final EntityDataAccessor<Integer> DATA_HELD   = SynchedEntityData.defineId(ForgeBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_STUCK  = SynchedEntityData.defineId(ForgeBolt.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_REELED = SynchedEntityData.defineId(ForgeBolt.class, EntityDataSerializers.BOOLEAN);
    private static final double FLOOR_DOWN = 40;

    private int since;

    public ForgeBolt(EntityType<? extends ForgeBolt> type, Level level)
    {
        super(type, level);
    }

    ForgeBolt(Level level, ForgeMaster owner, Vec3 from, Vec3 motion)
    {
        this(ForgeContent.BOLT, level);
        setOwner(owner);
        setPos(from);
        setDeltaMovement(motion);
        ProjectileUtil.rotateTowardsMovement(this, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HELD, -1);
        builder.define(DATA_STUCK, false);
        builder.define(DATA_REELED, false);
    }

    /** Whom it ties down, or null. */
    public @Nullable Entity held()
    {
        int id = entityData.get(DATA_HELD);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean isStuck()
    {
        return entityData.get(DATA_STUCK);
    }

    public boolean isReeled()
    {
        return entityData.get(DATA_REELED);
    }

    /** Draws in whomever it holds, to burst under them. */
    void reel()
    {
        if (held() == null || isReeled() || !(level() instanceof ServerLevel level))
            return;
        entityData.set(DATA_REELED, true);
        since = 0;
        WraithStain.under(level, position(), (float) CINCH_RADIUS, REEL_TICKS, 6);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
        {
            if (!isStuck())
                setPos(position().add(getDeltaMovement()));
            return;
        }
        since++;
        if (!(getOwner() instanceof ForgeMaster master) || !master.isAlive())
        {
            snap(level);
            return;
        }
        if (isStuck())
        {
            tie(level);
            return;
        }
        if (since > BOLT_FLIES)
        {
            discard();
            return;
        }
        var hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS)
        {
            hitTargetOrDeflectSelf(hit);
            if (isRemoved() || isStuck())
                return;
        }
        setPos(position().add(getDeltaMovement()));
        ProjectileUtil.rotateTowardsMovement(this, 1);
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        return super.canHitEntity(entity) && entity instanceof LivingEntity living && getOwner() instanceof ForgeMaster master && master.preysOn(living);
    }

    @Override
    protected void onHitEntity(EntityHitResult result)
    {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel level) || !(result.getEntity() instanceof LivingEntity target))
            return;
        if (!target.hurtServer(level, damageSources().mobProjectile(this, getOwner() instanceof LivingEntity owner ? owner : null), BOLT_DAMAGE))
        {
            snap(level);
            return;
        }
        var from = target.position().add(0, 0.2, 0);
        var floor = level.clip(new ClipContext(from, from.subtract(0, FLOOR_DOWN, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        if (floor.getType() == HitResult.Type.MISS || !target.isAlive())
        {
            snap(level);
            return;
        }
        stick(floor.getLocation());
        entityData.set(DATA_HELD, target.getId());
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.FORGE_MASTER_TIE, SoundSource.HOSTILE, 2, 1);
    }

    @Override
    protected void onHitBlock(BlockHitResult result)
    {
        super.onHitBlock(result);
        stick(result.getLocation());
    }

    private void stick(Vec3 at)
    {
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_STUCK, true);
        since = 0;
    }

    private void tie(ServerLevel level)
    {
        if (entityData.get(DATA_HELD) < 0)
        {
            if (since > BOLT_STICKS)
                discard();
            return;
        }
        if (!(held() instanceof LivingEntity target) || !target.isAlive() || target.isSpectator() || target.distanceTo(this) > FLOOR_DOWN + TIE || !isReeled() && since > TIE_TICKS)
        {
            snap(level);
            return;
        }
        double length = isReeled() ? Math.max(CINCHED, TIE - (TIE - CINCHED) * since / (REEL_TICKS * 0.6)) : TIE;
        double over = target.position().distanceTo(position()) - length;
        if (over > 0)
        {
            double strength = Math.min(0.45, 0.06 + over * 0.12);
            if (target instanceof ServerPlayer player)
                PlayerPull.toward(player, position(), strength);
            else
                target.push(position().subtract(target.position()).normalize().scale(strength));
        }
        if (isReeled() && since >= REEL_TICKS)
            burst(level);
    }

    private void burst(ServerLevel level)
    {
        var source = damageSources().mobProjectile(this, getOwner() instanceof LivingEntity owner ? owner : null);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CINCH_RADIUS), living -> getOwner() instanceof ForgeMaster master && master.preysOn(living)))
        {
            if (Math.hypot(foe.getX() - getX(), foe.getZ() - getZ()) > CINCH_RADIUS || !foe.hurtServer(level, source, CINCH_DAMAGE))
                continue;
            foe.push(0, 0.6, 0);
            foe.syncVelocity = true;
        }
        level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.5, getZ(), 60, 1.2, 0.6, 1.2, 0.15);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.FORGE_MASTER_BREAK, SoundSource.HOSTILE, 2, 1.2F);
        discard();
    }

    /** Comes undone, letting go of whomever it ties down. */
    void snap(ServerLevel level)
    {
        level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.3, getZ(), 8, 0.1, 0.3, 0.1, 0.03);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.FORGE_MASTER_SNAP, SoundSource.HOSTILE, 1.5F, 1);
        discard();
    }

    @Override
    public boolean isPickable()
    {
        return isStuck() && entityData.get(DATA_HELD) >= 0;
    }

    @Override
    public float getPickRadius()
    {
        return 0.3F;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (!isPickable() || isRemoved() || !(source.getEntity() instanceof Player))
            return false;
        snap(level);
        return true;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }
}
