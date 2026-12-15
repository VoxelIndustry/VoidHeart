package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

/**
 * The keep's reach: a halberd held upright at its post and levelled once it fights. It strikes from further off than a sword, its cut sweeping whoever
 * stands beside its foe, and braced, it throws back whatever charges it, a mount and its rider parted. It holds the walls and the gate.
 */
public class FallenHallebardier extends KeepTroop
{
    private static final int EXPERIENCE = 10;
    /** How far past its own box its halberd reaches, against a sword's 0.83. */
    public static final double REACH = 1.9;
    /** How far its cut sweeps round its foe, the share of its blow those beside them take, and how wide the cut is as a dot product with its facing. */
    private static final double SWEEP_RANGE = 3.2;
    private static final float  SWEEP_SHARE = 0.6F;
    private static final double SWEEP_DOT   = 0.3;
    /** How fast something must come at it, in blocks a tick toward it, to count as a charge, how near it must be, and what the brace does to it. */
    public static final double CHARGE_SPEED = 0.2;
    private static final double BRACE_RANGE  = 3.2;
    private static final double BRACE_THROW  = 1.6;
    private static final float  BRACE_DAMAGE = 4;
    private static final int    BRACE_REST   = 30;

    private int braceRest;

    public FallenHallebardier(EntityType<? extends FallenHallebardier> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        getNavigation().setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(34, 8, 0.27)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        addTroopGoals();
    }

    @Override
    public boolean isWithinMeleeAttackRange(LivingEntity target)
    {
        return getAttackBoundingBox(REACH).intersects(target.getBoundingBox());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        setPose(GUARDING, getTarget() != null);
        if (braceRest > 0)
            braceRest--;
        else
            brace(level);
    }

    /** Throws back the first thing it finds charging at it, and parts a rider from their mount. */
    private void brace(ServerLevel level)
    {
        var area = getBoundingBox().inflate(BRACE_RANGE, 1, BRACE_RANGE);
        for (var other : level.getEntitiesOfClass(LivingEntity.class, area, EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            if (other == this || other instanceof Enemy && !other.isVehicle())
                continue;
            var toward = position().subtract(other.position()).multiply(1, 0, 1);
            if (toward.lengthSqr() < 1.0E-4)
                continue;
            if (charging(other).dot(toward.normalize()) < CHARGE_SPEED)
                continue;
            throwBack(level, other, toward.normalize());
            braceRest = BRACE_REST;
            return;
        }
    }

    /** How fast something moves over the ground, players by what their client last told the server. */
    private static Vec3 charging(LivingEntity other)
    {
        var moving = other.getVehicle() instanceof LivingEntity mount ? mount.getKnownMovement() : other.getKnownMovement();
        return moving.multiply(1, 0, 1);
    }

    private void throwBack(ServerLevel level, LivingEntity other, Vec3 toward)
    {
        lookAt(other, 180, 180);
        swingForAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
        playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.7F);
        var hit = other.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.CRIT, hit.x, hit.y, hit.z, 10, 0.3, 0.4, 0.3, 0.2);

        var mount = other.getVehicle() instanceof LivingEntity vehicle ? vehicle : other;
        other.hurtServer(level, damageSources().mobAttack(this), BRACE_DAMAGE);
        if (mount != other || other.isVehicle())
            mount.ejectPassengers();
        mount.knockback(BRACE_THROW, toward.x, toward.z, damageSources().mobAttack(this), BRACE_DAMAGE);
        if (mount != other)
            other.knockback(BRACE_THROW * 0.6, toward.x, toward.z, damageSources().mobAttack(this), BRACE_DAMAGE);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        boolean hit = super.doHurtTarget(level, target);
        if (hit)
            sweep(level, target);
        return hit;
    }

    /** The cut carries on through whoever stands beside its foe, in front of it. */
    private void sweep(ServerLevel level, Entity struck)
    {
        var facing = Vec3.directionFromRotation(0, getYRot());
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * SWEEP_SHARE;
        var area = new AABB(position(), position()).inflate(SWEEP_RANGE, getBbHeight(), SWEEP_RANGE);
        boolean swept = false;
        for (var other : level.getEntitiesOfClass(LivingEntity.class, area, EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            if (other == this || other == struck || other instanceof Enemy)
                continue;
            var toward = other.position().subtract(position()).multiply(1, 0, 1);
            if (toward.length() > SWEEP_RANGE || toward.normalize().dot(facing) < SWEEP_DOT)
                continue;
            other.hurtServer(level, damageSources().mobAttack(this), damage);
            swept = true;
        }
        var at = position().add(facing.scale(1.8)).add(0, getBbHeight() * 0.55, 0);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        if (swept)
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.8F);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FALLEN_HALLEBARDIER;
    }
}
