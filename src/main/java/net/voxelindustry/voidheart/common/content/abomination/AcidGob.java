package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

/**
 * A gob of acid a creature, or a player with its gland, spits at a foe. It hurts what it strikes and eats at its armour for a while; a block it strikes only takes the splash.
 */
public class AcidGob extends Projectile
{
    private static final int    MAX_TICKS = 60;
    private static final double GRAVITY   = 0.04;
    private static final double DRAG      = 0.99;

    private float damage;
    private int   grade;

    public AcidGob(EntityType<? extends AcidGob> type, Level level)
    {
        super(type, level);
    }

    public AcidGob(Level level, LivingEntity owner, Vec3 from, float damage, int grade)
    {
        this(AbominationContent.ACID_GOB, level);
        setOwner(owner);
        setPos(from);
        this.damage = damage;
        this.grade = grade;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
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
        var motion = getDeltaMovement();
        setPos(position().add(motion));
        setDeltaMovement(motion.scale(DRAG).subtract(0, GRAVITY, 0));
        if (level().isClientSide() && random.nextBoolean())
            level().addParticle(ParticleTypes.ITEM_SLIME, getX(), getY(), getZ(), 0, 0, 0);
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        if (!(entity instanceof LivingEntity living) || !super.canHitEntity(entity))
            return false;
        if (getOwner() instanceof Player player)
            return !(level() instanceof ServerLevel level) || RuneAllies.mayStrike(level, player, living);
        return !(getOwner() instanceof Abomination owner) || owner.wantsToAttack(living);
    }

    @Override
    protected void onHitEntity(EntityHitResult result)
    {
        super.onHitEntity(result);
        if (level() instanceof ServerLevel level && result.getEntity() instanceof LivingEntity target)
        {
            var owner = getOwner() instanceof LivingEntity living ? living : null;
            if (target.hurtServer(level, damageSources().spit(this, owner), damage))
                target.addEffect(new MobEffectInstance(VoidHeartEffects.CORRODED, AbominationBalance.CORRODE_TICKS, grade), owner);
            splash(level, target.position().add(0, target.getBbHeight() / 2, 0));
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result)
    {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel level)
            splash(level, result.getLocation());
    }

    private void splash(ServerLevel level, Vec3 at)
    {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8F, 1.3F + random.nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.ITEM_SLIME, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.05);
        discard();
    }
}
