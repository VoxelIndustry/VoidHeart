package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A rune a Novice lays on the ground under whoever it fights: a green circle brightening for {@link #FUSE} ticks, then erupting in black blood that hurts
 * and slows every creature standing in it but the army. Whoever steps out of it in time is spared.
 */
public class NoviceRune extends Entity
{
    public static final int    FUSE     = 30;
    public static final double RADIUS   = 1.5;
    public static final float  DAMAGE   = 8;
    public static final int    SLOWED   = 3 * 20;
    private static final int   SLOWNESS = 1;

    private static final int BLOOD        = 0x1A0E10;
    private static final int RUNE_GREEN   = 0x5FD889;
    private static final int BURST        = 24;

    private @Nullable LivingEntity caster;

    public NoviceRune(EntityType<? extends NoviceRune> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Lays a rune on the floor under a place. */
    public static void lay(ServerLevel level, @Nullable LivingEntity caster, Vec3 at)
    {
        var rune = new NoviceRune(VoidHeartEntities.NOVICE_RUNE, level);
        rune.caster = caster;
        var floor = BilePool.floorUnder(level, at);
        rune.setPos(floor != null ? floor : at);
        level.addFreshEntity(rune);
    }

    /** How far its fuse has burnt, 0 to 1. */
    public static float lit(float age)
    {
        return Math.min(1, age / FUSE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level) || tickCount < FUSE)
            return;
        erupt(level);
        discard();
    }

    private void erupt(ServerLevel level)
    {
        var box = new AABB(getX() - RADIUS, getY() - 0.2, getZ() - RADIUS, getX() + RADIUS, getY() + 2, getZ() + RADIUS);
        DamageSource source = level.damageSources().indirectMagic(this, caster);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, living -> living.isAlive() && !(living instanceof ArmyMob)))
        {
            double dx = living.getX() - getX(), dz = living.getZ() - getZ();
            if (dx * dx + dz * dz > RADIUS * RADIUS || living.isSpectator() || living instanceof Player player && player.isCreative())
                continue;
            living.hurtServer(level, source, DAMAGE);
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED, SLOWNESS), caster);
        }
        level.sendParticles(new DustParticleOptions(BLOOD, 1.6F), getX(), getY() + 0.4, getZ(), BURST, RADIUS * 0.5, 0.4, RADIUS * 0.5, 0.05);
        level.sendParticles(new DustParticleOptions(RUNE_GREEN, 1), getX(), getY() + 0.1, getZ(), BURST / 2, RADIUS * 0.6, 0.05, RADIUS * 0.6, 0);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.NOVICE_RUNE_ERUPT, SoundSource.HOSTILE, 1, 1);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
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
