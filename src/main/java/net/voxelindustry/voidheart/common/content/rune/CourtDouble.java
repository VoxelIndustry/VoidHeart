package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * One of the Apostle's Court's false doubles: its caster as they stand, in their own skin and gear, walking off on its own way. Every foe near it hunting
 * its caster, or idle, turns on it instead, until it is struck and puffs into cloth and ash, or its time runs out. It harms nothing and is never saved.
 */
public class CourtDouble extends PathfinderMob
{
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> DATA_CASTER =
            SynchedEntityData.defineId(CourtDouble.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

    /** How long it walks before it falls apart on its own, and how often it draws the aim of the foes near it, and from how far. */
    public static final int    LASTS      = 160;
    public static final int    DRAWS_EVERY = 5;
    public static final double DRAWS_FROM = 16;
    /** How far it walks off at first, and each leg it wanders after. */
    public static final double WALKS_OFF  = 7;
    public static final double WANDERS    = 4;
    private static final int   WALK_TRIES = 4;

    private @Nullable Vec3 walkTo;
    private double heading;

    public CourtDouble(EntityType<? extends CourtDouble> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 16);
    }

    /**
     * Throws one double of the caster out beside them, wearing what they wear, to walk off at this heading, in degrees of yaw.
     */
    public static CourtDouble throwOut(ServerLevel level, Player caster, float yaw)
    {
        var double_ = new CourtDouble(VoidHeartEntities.COURT_DOUBLE, level);
        double_.entityData.set(DATA_CASTER, Optional.of(EntityReference.of(caster)));
        double_.heading = yaw;
        var step = Vec3.directionFromRotation(0, yaw).scale(0.4);
        double_.snapTo(caster.getX() + step.x, caster.getY(), caster.getZ() + step.z, yaw, 0);
        double_.setYHeadRot(yaw);
        double_.setYBodyRot(yaw);
        for (var slot : EquipmentSlot.VALUES)
        {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || slot.getType() == EquipmentSlot.Type.HAND)
            {
                double_.setItemSlot(slot, caster.getItemBySlot(slot).copy());
                double_.setDropChance(slot, 0);
            }
        }
        double_.setLeftHanded(caster.getMainArm() == HumanoidArm.LEFT);
        level.addFreshEntity(double_);
        return double_;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CASTER, Optional.empty());
    }

    /** Whose double it is, for the client to dress it in their skin. */
    public @Nullable EntityReference<LivingEntity> caster()
    {
        return entityData.get(DATA_CASTER).orElse(null);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        var caster = caster() == null ? null : EntityReference.getLivingEntity(caster(), level);
        if (tickCount >= LASTS || caster == null || !caster.isAlive() || caster.level() != level)
        {
            puff(level, false);
            return;
        }
        if (getNavigation().isDone())
            walkOn(level);
        if (tickCount % DRAWS_EVERY == 0)
            drawAim(level, caster);
    }

    /** Sets off on its first way, or wanders a little further on from where it stopped. */
    private void walkOn(ServerLevel level)
    {
        boolean first = walkTo == null;
        for (int i = 0; i < WALK_TRIES; i++)
        {
            double turn = first ? 0 : (random.nextDouble() - 0.5) * 100;
            double far = (first ? WALKS_OFF : WANDERS) * (1 - i * 0.2);
            var way = Vec3.directionFromRotation(0, (float) (heading + turn)).scale(far);
            var to = position().add(way);
            var path = getNavigation().createPath(to.x, to.y, to.z, 1);
            if (path != null && path.canReach())
            {
                heading += turn;
                walkTo = to;
                getNavigation().moveTo(path, 1);
                return;
            }
        }
        // Nowhere to go: it stands, looking out the way it meant to walk
        walkTo = position();
        setYRot(Mth.wrapDegrees((float) heading));
    }

    /** Turns the foes near it from its caster, and the idle ones, onto itself. */
    private void drawAim(ServerLevel level, LivingEntity caster)
    {
        var near = getBoundingBox().inflate(DRAWS_FROM);
        for (var mob : level.getEntitiesOfClass(Mob.class, near, mob -> drawn(mob, caster)))
            mob.setTarget(this);
    }

    private boolean drawn(Mob mob, LivingEntity caster)
    {
        if (mob instanceof CourtDouble || !mob.isAlive() || RuneAct.boss(mob) || mob.isNoAi())
            return false;
        var target = mob.getTarget();
        if (target instanceof CourtDouble)
            return false;
        return target == caster || target == null && mob instanceof Enemy && mob.hasLineOfSight(this);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (isRemoved())
            return false;
        puff(level, true);
        // Struck it comes apart, and takes no blow, so nothing it copied, Thorns included, answers it
        return false;
    }

    /** Falls apart into cloth and ash, louder struck than when its time runs out. */
    public void puff(ServerLevel level, boolean struck)
    {
        var center = getBoundingBox().getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WOOL.lightGray().defaultBlockState()), center.x, center.y, center.z,
                struck ? 40 : 20, 0.3, 0.6, 0.3, 0.1);
        level.sendParticles(ParticleTypes.WHITE_ASH, center.x, center.y, center.z, struck ? 60 : 30, 0.4, 0.7, 0.4, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, struck ? 4 : 2, 0.25, 0.5, 0.25, 0.02);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, struck ? 1 : 0.5F, 1.2F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1, 0.8F);
        // The foes it drew are left looking for whom to hunt
        for (var mob : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(DRAWS_FROM * 2), mob -> mob.getTarget() == this))
            mob.setTarget(null);
        discard();
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level)
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }
}
