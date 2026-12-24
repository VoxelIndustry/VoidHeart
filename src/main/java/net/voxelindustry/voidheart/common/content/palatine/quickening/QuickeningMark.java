package net.voxelindustry.voidheart.common.content.palatine.quickening;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningBalance.*;
import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms.*;

/** A place on the floor where a splinter of its crystal is about to come down, or one of its hands up. Never saved. */
public class QuickeningMark extends Entity
{
    private static final EntityDataAccessor<Boolean> DATA_HAND = SynchedEntityData.defineId(QuickeningMark.class, EntityDataSerializers.BOOLEAN);

    /** How long what came stays, and how long it takes to go. */
    public static final int STAYS_TICKS = 16, GOES_TICKS = 8;

    private @Nullable Quickening owner;
    private float damage;

    public QuickeningMark(EntityType<? extends QuickeningMark> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void at(ServerLevel level, Quickening owner, Vec3 at, boolean hand, float damage)
    {
        var mark = new QuickeningMark(QuickeningContent.MARK, level);
        mark.owner = owner;
        mark.damage = damage;
        mark.entityData.set(DATA_HAND, hand);
        mark.setPos(at);
        mark.setYRot(level.getRandom().nextFloat() * 360);
        level.addFreshEntity(mark);
    }

    /** Whether a hand comes up there rather than a splinter down. */
    public boolean isHand()
    {
        return entityData.get(DATA_HAND);
    }

    public double radius()
    {
        return isHand() ? HAND_RADIUS : SPLINTER_RADIUS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_HAND, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        // Nothing more comes of it once it has fallen
        if (owner == null || !owner.isAlive() || tickCount > MARK_TICKS + STAYS_TICKS + GOES_TICKS)
        {
            discard();
            return;
        }
        if (tickCount == MARK_TICKS)
            land(level, owner);
    }

    private void land(ServerLevel level, Quickening owner)
    {
        boolean hand = isHand();
        level.playSound(null, getX(), getY(), getZ(), hand ? VoidHeartSounds.QUICKENING_HAND : VoidHeartSounds.QUICKENING_SPLINTER, SoundSource.HOSTILE, 1.4F, 0.9F + random.nextFloat() * 0.2F);
        if (hand)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.2, getZ(), 6, 0.4, 0.1, 0.4, 0.04);
        else
        {
            owner.clearAt(level, position(), 1);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.SHARD.defaultBlockState()), getX(), getY() + 0.2, getZ(), 16, 0.6, 0.2, 0.6, 0.1);
        }
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius() + 1, 2, radius() + 1), owner::isFoe))
        {
            if (Math.hypot(foe.getX() - getX(), foe.getZ() - getZ()) > radius() + foe.getBbWidth() / 2 || foe.getY() > getY() + 2.6 || foe.getY() < getY() - 1.5
                    || !foe.hurtServer(level, owner.damageSources().mobAttack(owner), damage))
                continue;
            if (hand)
                foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, HAND_HOLD, 4, false, false, true), owner);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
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
