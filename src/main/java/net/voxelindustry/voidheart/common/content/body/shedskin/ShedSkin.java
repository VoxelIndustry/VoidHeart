package net.voxelindustry.voidheart.common.content.body.shedskin;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.body.Hunts;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * The skin a player has stepped out of, standing empty where they did. Whatever hunts them near it goes for it instead, all but bosses and what they strike
 * while out of it, and it bears as much as they would. It is never saved, and falls in on itself once torn apart or no longer theirs.
 */
public class ShedSkin extends LivingEntity implements OwnableEntity
{
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> DATA_OWNER =
            SynchedEntityData.defineId(ShedSkin.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

    public static final int    FALLS       = 14;
    public static final double DRAWS_FROM  = 24;
    private static final int   DRAWS_EVERY = 5;
    private static final int   SCRAPS      = 24;
    private static final float EASE        = 0.25F;

    /** Set by the client, whose own player looks and strikes past the skin that is theirs. */
    public static Predicate<ShedSkin> lookedPast = skin -> false;

    private final IntSet drawn  = new IntOpenHashSet();
    private final IntSet roused = new IntOpenHashSet();

    private float torn, tornBefore;

    public ShedSkin(EntityType<? extends ShedSkin> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return LivingEntity.createLivingAttributes().add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    static ShedSkin stand(ServerLevel level, Player owner)
    {
        var skin = new ShedSkin(VoidHeartEntities.SHED_SKIN, level);
        skin.entityData.set(DATA_OWNER, Optional.of(EntityReference.of(owner)));
        skin.snapTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), 0);
        skin.setYHeadRot(owner.getYRot());
        skin.setYBodyRot(owner.getYRot());
        skin.copy(owner, Attributes.SCALE);
        skin.copy(owner, Attributes.MAX_HEALTH);
        skin.copy(owner, Attributes.ARMOR);
        skin.copy(owner, Attributes.ARMOR_TOUGHNESS);
        skin.setHealth(skin.getMaxHealth());
        level.addFreshEntity(skin);
        skin.draw(level, owner);
        return skin;
    }

    private void copy(Player owner, Holder<Attribute> attribute)
    {
        getAttribute(attribute).setBaseValue(owner.getAttributeValue(attribute));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_OWNER, Optional.empty());
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference()
    {
        return entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isOf(Player player)
    {
        var owner = getOwnerReference();
        return owner != null && owner.matches(player);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
        {
            tornBefore = torn;
            torn += (1 - getHealth() / getMaxHealth() - torn) * EASE;
            return;
        }
        if (!isAlive())
            return;
        if (!(getOwner() instanceof Player owner) || !Shedding.isOutOf(owner, this))
            fallIn();
        else if (tickCount % DRAWS_EVERY == 0)
            draw(level, owner);
    }

    /** How much of it is gone, 0 to 1, as its clients show it. */
    public float torn(float partialTicks)
    {
        return Mth.lerp(partialTicks, tornBefore, torn);
    }

    /** Has it crumple with nobody to blame, its time over. */
    void fallIn()
    {
        setHealth(0);
    }

    private void draw(ServerLevel level, Player owner)
    {
        for (var mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DRAWS_FROM), mob -> isDrawn(mob, owner)))
        {
            drawn.add(mob.getId());
            Hunts.turn(mob, this);
        }
    }

    private boolean isDrawn(Mob mob, Player owner)
    {
        if (!mob.isAlive() || mob.isNoAi() || RuneAct.boss(mob) || roused.contains(mob.getId()))
            return false;
        return Hunts.isAfter(mob, owner) || mob.getTarget() == null && drawn.contains(mob.getId());
    }

    /** A creature its owner struck knows now which of the two is them. */
    void rouse(Mob mob, Player owner)
    {
        roused.add(mob.getId());
        if (Hunts.isAfter(mob, this))
            Hunts.turn(mob, owner);
    }

    /** Gives its foes back to whoever they came for, who stands in its place now. */
    void handBack(ServerLevel level, Player owner)
    {
        for (var mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DRAWS_FROM * 2), mob -> Hunts.isAfter(mob, this)))
            Hunts.turn(mob, owner);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypes.IN_WALL) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isOfItsSide(level, source))
            return false;
        return super.hurtServer(level, source, amount);
    }

    private boolean isOfItsSide(ServerLevel level, DamageSource source)
    {
        var owner = getOwnerReference();
        return owner != null && source.getEntity() instanceof LivingEntity striker && RuneAllies.allied(level, owner.getUUID(), striker);
    }

    /** Warded as its owner is, whose armour stayed on them. */
    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float damage)
    {
        if (!(level() instanceof ServerLevel level) || !(getOwner() instanceof Player owner) || source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS))
            return damage;
        return CombatRules.getDamageAfterMagicAbsorb(damage, EnchantmentHelper.getDamageProtection(level, owner, source));
    }

    @Override
    public void die(DamageSource source)
    {
        boolean first = !dead;
        super.die(source);
        if (first && level() instanceof ServerLevel && getOwner() instanceof Player owner)
            Shedding.torn(owner, this);
    }

    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (deathTime < FALLS || isRemoved() || !(level() instanceof ServerLevel level))
            return;
        scraps(level, SCRAPS, 0.2);
        discard();
    }

    void scraps(ServerLevel level, int count, double height)
    {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, BodyContent.SHED_SKIN), getX(), getY() + height, getZ(),
                count, 0.25, height * 0.6, 0.25, 0.05);
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.SHED_SKIN_STRUCK;
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return VoidHeartSounds.SHED_SKIN_TORN;
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && !(level().isClientSide() && lookedPast.test(this));
    }

    @Override
    public HumanoidArm getMainArm()
    {
        return HumanoidArm.RIGHT;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void pushEntities()
    {
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return true;
    }

    @Override
    public boolean canFreeze()
    {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect)
    {
        return false;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source)
    {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }
}
