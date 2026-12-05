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
import org.jspecify.annotations.Nullable;

/**
 * A rune's element glyph thrown as a Bolt: it flies straight, turning slowly, and lands on the first creature or block in its way, where it lies flat and
 * burns out. Still tempered, it flies slower; Deep, further. Its element and glyph are synced so it can be drawn as its own character.
 */
public class RuneBolt extends Projectile
{
    private static final float TRAIL_SIZE     = 0.07F;
    private static final int   TRAIL_LIFETIME = 6;

    private static final EntityDataAccessor<Integer> ELEMENT   = SynchedEntityData.defineId(RuneBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARACTER = SynchedEntityData.defineId(RuneBolt.class, EntityDataSerializers.INT);

    /** The rune it carries, its sin and tempers, known only on the server. */
    private @Nullable RuneAct act;
    private double        range = RuneBalance.BOLT_RANGE;
    private double        speed = RuneBalance.BOLT_SPEED;

    public RuneBolt(EntityType<? extends RuneBolt> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
    }

    public RuneBolt(ServerLevel level, RuneAct act, Vec3 from, Vec3 direction)
    {
        this(RuneContent.RUNE_BOLT, level);
        this.act = act;
        if (act.caster() != null)
            setOwner(act.caster());
        speed = RuneBalance.BOLT_SPEED * act.tempering().speed();
        range = act.tempering().reach(RuneBalance.BOLT_RANGE);
        entityData.set(ELEMENT, act.element().ordinal());
        entityData.set(CHARACTER, RuneCasting.character(act.element()));
        setPos(from.x, from.y - getBbHeight() / 2, from.z);
        setDeltaMovement(direction.normalize().scale(speed));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(ELEMENT, Glyph.FIERY.ordinal());
        builder.define(CHARACTER, 0);
    }

    public Glyph element()
    {
        var glyphs = Glyph.values();
        return glyphs[Math.floorMod(entityData.get(ELEMENT), glyphs.length)];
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
            if (act == null || tickCount * speed >= range)
            {
                discard();
                return;
            }
            // Flown into a field of its opposite, the two quench each other
            if (RuneWard.quenchAt((ServerLevel) level(), position(), element()))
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
            level().addParticle(new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), RuneCasting.rgb(element()), TRAIL_SIZE, TRAIL_LIFETIME,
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
        if (level() instanceof ServerLevel && act != null && hit.getEntity() instanceof LivingEntity living)
            RuneCasting.land(act, living, this, getDeltaMovement(), 0);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit)
    {
        super.onHitBlock(hit);
        if (level() instanceof ServerLevel level && act != null)
        {
            // A Void bolt folds what stands around where it struck toward it, wherever that is
            if (element() == Glyph.VOID)
                RuneCasting.foldAround(act, hit.getLocation(), null);
            RuneCasting.markFace(level, element(), hit);
        }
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
