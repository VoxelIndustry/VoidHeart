package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/**
 * A ballerina whose skirt is a ring of blades. Quick and erratic, it swings wide on its strings from side to side as it closes, then whirls through its foe in a
 * pirouette that cuts everything around it. Its two strings are the easiest to reach.
 */
public class MarionetteDancer extends Marionette
{
    private static final EntityDataAccessor<Boolean> DATA_SPINNING = SynchedEntityData.defineId(MarionetteDancer.class, EntityDataSerializers.BOOLEAN);

    /** On the client, the tick its current pirouette was seen to start. */
    private int spinStartedAt;

    public MarionetteDancer(EntityType<? extends MarionetteDancer> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return marionetteAttributes(MarionetteBalance.DANCER_HEALTH, MarionetteBalance.DANCER_DAMAGE, MarionetteBalance.DANCER_SPEED);
    }

    @Override
    public MarionetteRig.Kind kind()
    {
        return MarionetteRig.Kind.DANCER;
    }

    public boolean isSpinning()
    {
        return entityData.get(DATA_SPINNING);
    }

    /** Ticks into its current pirouette, as the client saw it start. */
    public float spinTicks(float partialTicks)
    {
        return tickCount - spinStartedAt + partialTicks;
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(3, new DanceGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SPINNING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_SPINNING.equals(accessor) && isSpinning())
            spinStartedAt = tickCount;
    }

    private final class DanceGoal extends Goal
    {
        private int swingDelay;
        private int cooldown;
        private int spinTicks = -1;
        private Vec3 spinHeading = Vec3.ZERO;
        private final Set<Integer> struck = new HashSet<>();

        private DanceGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse()
        {
            return spinTicks >= 0 || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            setAggressive(true);
            swingDelay = nextSwing();
        }

        @Override
        public void stop()
        {
            setAggressive(false);
            endSpin();
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            if (cooldown > 0)
                cooldown--;
            if (spinTicks >= 0)
            {
                spin();
                return;
            }

            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            getNavigation().moveTo(target, 1);

            if (--swingDelay <= 0)
            {
                swingDelay = nextSwing();
                swingWide(target);
            }

            if (cooldown == 0 && distanceToSqr(target) < MarionetteBalance.PIROUETTE_RANGE * MarionetteBalance.PIROUETTE_RANGE && getSensing().hasLineOfSight(target))
                startSpin(target);
        }

        private int nextSwing()
        {
            return MarionetteBalance.DANCER_SWING_MIN + random.nextInt(MarionetteBalance.DANCER_SWING_SPREAD);
        }

        /** Thrown out to one side on its strings, as if the hand above lost its patience. */
        private void swingWide(LivingEntity target)
        {
            var toward = target.position().subtract(position()).multiply(1, 0, 1);
            if (toward.lengthSqr() < 1.0E-4)
                return;
            toward = toward.normalize();
            var across = new Vec3(-toward.z, 0, toward.x).scale(random.nextBoolean() ? 1 : -1);
            addDeltaMovement(across.scale(MarionetteBalance.DANCER_SWING_PUSH));
        }

        private void startSpin(LivingEntity target)
        {
            spinTicks = 0;
            struck.clear();
            getNavigation().stop();
            var toward = target.position().subtract(position()).multiply(1, 0, 1);
            double distance = toward.length();
            spinHeading = distance < 1.0E-3 ? Vec3.ZERO : toward.scale(1 / distance);
            entityData.set(DATA_SPINNING, true);
            playSound(VoidHeartSounds.MARIONETTE_PIROUETTE, 1, 0.9F + random.nextFloat() * 0.2F);
        }

        private void spin()
        {
            spinTicks++;
            var motion = getDeltaMovement();
            var glide = spinHeading.scale(MarionetteBalance.PIROUETTE_SPEED * stepPulse() * MarionetteRig.speedShare(kind(), cutMask()));
            setDeltaMovement(glide.x, motion.y, glide.z);
            setYRot(getYRot() + MarionetteBalance.PIROUETTE_DEGREES_PER_TICK);
            yBodyRot = getYRot();

            var level = (ServerLevel) level();
            double radius = MarionetteBalance.PIROUETTE_RADIUS;
            for (var victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 0, radius), MarionetteDancer.this::spinCanHit))
            {
                if (victim.distanceToSqr(MarionetteDancer.this) <= (radius + victim.getBbWidth() / 2) * (radius + victim.getBbWidth() / 2) && struck.add(victim.getId()))
                    doHurtTarget(level, victim);
            }

            if (spinTicks >= MarionetteBalance.PIROUETTE_TICKS)
                endSpin();
        }

        private void endSpin()
        {
            if (spinTicks < 0)
                return;
            spinTicks = -1;
            cooldown = MarionetteBalance.PIROUETTE_COOLDOWN;
            entityData.set(DATA_SPINNING, false);
        }
    }

    private boolean spinCanHit(LivingEntity victim)
    {
        if (victim == this || victim instanceof Marionette || !victim.isAlive())
            return false;
        if (victim instanceof Player player && (player.isCreative() || player.isSpectator()))
            return false;
        return canAttack(victim) || victim == getTarget();
    }
}
