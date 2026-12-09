package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;

/**
 * Old armor walking with nothing alive inside it, so nothing that works on flesh works on it. A gallery's arc overloads it, and it stands locked, sparking,
 * until the charge runs out of it.
 */
public abstract class Automaton extends VoidMonster
{
    private static final EntityDataAccessor<Boolean> DATA_OVERLOADED = SynchedEntityData.defineId(Automaton.class, EntityDataSerializers.BOOLEAN);

    private int overloadTicks;

    protected Automaton(EntityType<? extends Automaton> type, Level level)
    {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_OVERLOADED, false);
    }

    /** Locks it where it stands for this long, or longer if it already was. */
    public void overload(int ticks)
    {
        overloadTicks = Math.max(overloadTicks, ticks);
        entityData.set(DATA_OVERLOADED, true);
        getNavigation().stop();
    }

    public boolean isOverloaded()
    {
        return entityData.get(DATA_OVERLOADED);
    }

    /** Overloaded, it thinks and moves no more than a statue, and takes up its fight where it left it. */
    @Override
    protected boolean isImmobile()
    {
        return super.isImmobile() || isOverloaded();
    }

    @Override
    public void tick()
    {
        if (!level().isClientSide() && overloadTicks > 0 && --overloadTicks == 0)
            entityData.set(DATA_OVERLOADED, false);
        super.tick();
        if (level().isClientSide() && isOverloaded() && random.nextInt(2) == 0)
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.7), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.7),
                    (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.2);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return super.hurtServer(level, source, OilCoating.againstConstruct(source, damage));
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect)
    {
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.WITHER) && super.canBeAffected(effect);
    }
}
