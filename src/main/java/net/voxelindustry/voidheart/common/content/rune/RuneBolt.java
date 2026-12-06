package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

/**
 * A rune's element glyph thrown from a staff: it flies straight, turning slowly, and lands on the first creature or block in its way, where it lies flat and
 * burns out. Its glyph and cast are synced so it can be drawn as its own character.
 */
public class RuneBolt extends Projectile
{
    private static final float TRAIL_SIZE     = 0.07F;
    private static final int   TRAIL_LIFETIME = 6;

    private static final EntityDataAccessor<Integer> CAST      = SynchedEntityData.defineId(RuneBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARACTER = SynchedEntityData.defineId(RuneBolt.class, EntityDataSerializers.INT);

    private boolean answering;

    public RuneBolt(EntityType<? extends RuneBolt> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    public RuneBolt(Level level, LivingEntity owner, Vec3 from, Vec3 direction, RuneEffects.Cast cast, int character)
    {
        this(RuneContent.RUNE_BOLT, level);
        setOwner(owner);
        entityData.set(CAST, cast.ordinal());
        entityData.set(CHARACTER, character);
        setPos(from.x, from.y - getBbHeight() / 2, from.z);
        setDeltaMovement(direction.normalize().scale(RuneBalance.BOLT_SPEED));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(CAST, 0);
        builder.define(CHARACTER, 0);
    }

    /**
     * Marks the bolt as gear answering a hit, so what it lands on doesn't answer in turn and set two runed players trading bolts.
     */
    public RuneBolt answering()
    {
        answering = true;
        return this;
    }

    public RuneEffects.Cast cast()
    {
        var casts = RuneEffects.Cast.values();
        return casts[Math.floorMod(entityData.get(CAST), casts.length)];
    }

    public int character()
    {
        return entityData.get(CHARACTER);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
        {
            if (tickCount * RuneBalance.BOLT_SPEED >= RuneBalance.BOLT_RANGE)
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
        setPos(position().add(getDeltaMovement()));
        // Fragments of the script fall off behind it and fade
        if (level().isClientSide() && tickCount > 1)
            level().addParticle(new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), RuneCasting.rgb(cast().element()), TRAIL_SIZE, TRAIL_LIFETIME,
                    RuneGlyphParticleOptions.FACING_CAMERA), getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
    }

    @Override
    protected boolean canHitEntity(Entity entity)
    {
        return super.canHitEntity(entity) && entity instanceof LivingEntity;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit)
    {
        super.onHitEntity(hit);
        if (level() instanceof ServerLevel level && hit.getEntity() instanceof LivingEntity living)
        {
            if (answering)
                GearRunes.quietly(() -> RuneCasting.land(level, cast(), living, this, getOwner(), getDeltaMovement()));
            else
                RuneCasting.land(level, cast(), living, this, getOwner(), getDeltaMovement());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit)
    {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel level)
            RuneCasting.markFace(level, cast().element(), hit);
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (level() instanceof ServerLevel level)
        {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.8F, 1.3F);
            discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }
}
