package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Bellows;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A Hungry strain's fruit thrown, lying split open as bait: it draws the monsters near it that a creature's bellows would, those hunting its thrower's side
 * or idle in sight of it, until they have eaten it or it withers. It drops nothing and is never saved, and its death feeds no Carrion strain.
 */
public class GapingBait extends Mob implements OwnableEntity
{
    private static final int   MORSELS      = 14;
    private static final float MORSEL_SPEED = 0.08F;

    private @Nullable EntityReference<LivingEntity> thrower;

    public GapingBait(EntityType<? extends GapingBait> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, GlebeBalance.BAIT_HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0);
    }

    static @Nullable GapingBait lay(ServerLevel level, Vec3 at, @Nullable UUID thrower)
    {
        var bait = VoidHeartEntities.GAPING_BAIT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (bait == null)
            return null;
        if (thrower != null)
            bait.thrower = EntityReference.of(thrower);
        float turned = level.getRandom().nextFloat() * 360;
        bait.snapTo(at.x, at.y, at.z, turned, 0);
        bait.setYBodyRot(turned);
        bait.setYHeadRot(turned);
        level.addFreshEntity(bait);
        return bait;
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference()
    {
        return thrower;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive())
            return;
        if (tickCount >= GlebeBalance.BAIT_TICKS)
        {
            crumble(level);
            discard();
        }
        else if (thrower != null && tickCount % GlebeBalance.BAIT_EVERY == 1)
        {
            for (var mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(GlebeBalance.BAIT_REACH),
                    mob -> Bellows.drawn(this, level, mob, thrower.getUUID(), GlebeBalance.BAIT_REACH)))
                mob.setTarget(this);
        }
    }

    private void crumble(ServerLevel level)
    {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(GlebeFruitItem.tasting(FruitTaste.GAPING))),
                getX(), getY(0.4), getZ(), MORSELS, 0.15, 0.1, 0.15, MORSEL_SPEED);
    }

    /** Its thrower's side can't strike it, nor can what only presses on it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
        {
            if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypeTags.IS_FALL))
                return false;
            if (thrower != null && source.getEntity() instanceof LivingEntity striker
                && (RuneAllies.allied(level, thrower.getUUID(), striker) || striker instanceof Player player && !RuneAllies.mayHarm(level, thrower.getUUID(), player)))
                return false;
        }
        return super.hurtServer(level, source, amount);
    }

    /** Eaten up, it is gone at once rather than falling over. */
    @Override
    protected void tickDeath()
    {
        if (!(level() instanceof ServerLevel level) || isRemoved())
            return;
        crumble(level);
        remove(RemovalReason.KILLED);
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return null;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return SoundEvents.GENERIC_EAT.value();
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return SoundEvents.PLAYER_BURP;
    }

    @Override
    public float getVoicePitch()
    {
        return 0.6F;
    }
}
