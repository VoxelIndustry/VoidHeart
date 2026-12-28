package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * What roe lets out: a broad, flat ray of flesh, its toothed mouth underneath and a barbed tail behind. It swims fast at whoever woke the roe and bites,
 * wheeling off and coming round again; at someone on the raft or the shore within a few blocks of the water it bursts out in an arc and lands on them. It
 * can't hunt far from the water: stranded, it slaps at whoever stands near with its tail and flops back toward the water, drying out meanwhile. It never
 * upsets a boat, though it bites a rider in reach as any mob would.
 */
public class Skate extends VoidMonster
{
    private static final EntityDataAccessor<Boolean> DATA_LEAPING = SynchedEntityData.defineId(Skate.class, EntityDataSerializers.BOOLEAN);

    private static final MobSounds SOUNDS = new MobSounds(SoundEvents.GUARDIAN_AMBIENT, SoundEvents.SALMON_HURT, SoundEvents.SLIME_DEATH,
            SoundEvents.SLIME_SQUISH_SMALL);

    private static final double CHASE_SPEED   = 1.6;
    private static final double CIRCLE_SPEED  = 1.3;
    private static final double BITE_REACH    = 1.7;
    private static final int    BITE_TICKS    = 20;
    private static final int    CIRCLE_TICKS  = 25;
    private static final double CIRCLE_RADIUS = 3.5;
    private static final int    HUNT_RANGE    = 16;
    private static final int    WATER_SEARCH  = 8;

    private int bite;
    private int leapRest;
    private int slap;
    private int circling;
    private int circleSide = 1;
    // Ticks since it last leapt, so the water it leaps out of doesn't end the leap before it is clear
    private int leapTicks;

    public Skate(EntityType<? extends Skate> type, Level level)
    {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
        moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, 0.12F, 0.5F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(InvasionBalance.SKATE_HEALTH, InvasionBalance.SKATE_DAMAGE, InvasionBalance.SKATE_SPEED).add(Attributes.FOLLOW_RANGE, HUNT_RANGE);
    }

    /**
     * Lets one out of roe, as strong as the roe was grown, turned on whoever woke it if they are near.
     */
    static @Nullable Skate hatch(ServerLevel level, BreachCocoon roe, float share, @Nullable Player waker)
    {
        var skate = InvasionContent.SKATE.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (skate == null)
            return null;
        skate.snapTo(roe.getX(), roe.getY(), roe.getZ(), roe.getYRot(), 0);
        skate.finalizeSpawn(level, level.getCurrentDifficultyAt(roe.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        skate.setHealth(Math.max(1, skate.getMaxHealth() * share));
        if (waker != null && waker.isAlive() && !waker.isSpectator() && waker.distanceToSqr(roe) < 48 * 48)
        {
            skate.setTarget(waker);
            var toward = waker.position().subtract(roe.position());
            if (toward.lengthSqr() > 1.0E-4)
                skate.setDeltaMovement(toward.normalize().scale(0.6));
        }
        level.addFreshEntity(skate);
        return skate;
    }

    @Override
    protected MobSounds sounds()
    {
        return SOUNDS;
    }

    @Override
    protected PathNavigation createNavigation(Level level)
    {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new StrandedGoal());
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(6, new RandomSwimmingGoal(this, 1.0, 30));

    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_LEAPING, false);
    }

    /**
     * Whether it is out of the water in a leap.
     */
    public boolean isLeaping()
    {
        return entityData.get(DATA_LEAPING);
    }

    /**
     * Someone in the water, or close enough to it to leap at.
     */
    private boolean nearWater(LivingEntity target)
    {
        return target.isInWater() || distanceToSqr(target) <= InvasionBalance.SKATE_LEAP_RANGE * InvasionBalance.SKATE_LEAP_RANGE * 2;
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level)
    {
        return level.getFluidState(pos).is(FluidTags.WATER) ? 10 : -10;
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return true;
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    public void baseTick()
    {
        int air = getAirSupply();
        super.baseTick();
        if (level() instanceof ServerLevel server && isAlive())
        {
            if (!isInWater())
            {
                setAirSupply(air - 1);
                if (shouldTakeDrowningDamage())
                {
                    setAirSupply(0);
                    hurtServer(server, damageSources().drown(), 2);
                }
            }
            else
                setAirSupply(getMaxAirSupply());
        }
    }

    @Override
    protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY)
    {
        moveRelative(getSpeed(), input);
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (bite > 0)
            bite--;
        if (leapRest > 0)
            leapRest--;
        if (slap > 0)
            slap--;
        // It keeps to whoever it hunts, a player who hatched it, struck it or came near the water, until they are gone, out of reach or no longer fair
        // game; and looks for the nearest such now and then
        var hunted = getTarget();
        if (hunted != null && (!hunted.isAlive() || distanceToSqr(hunted) > HUNT_RANGE * HUNT_RANGE * 2 || !canAttack(hunted)
                || hunted instanceof Player player && (player.isCreative() || player.isSpectator())))
            setTarget(null);
        // Mid-leap it keeps to whom it leapt at, so its landing never strikes another
        if ((getTarget() == null || huntsPetForWantOfPlayer()) && !isLeaping() && (tickCount + getId()) % 10 == 0)
        {
            var nearest = level.getNearestPlayer(getX(), getY(), getZ(), HUNT_RANGE, found -> found instanceof Player player && !player.isCreative()
                    && !player.isSpectator() && nearWater(player));
            if (nearest != null)
                setTarget(nearest);
            // With no player near the water, a pet there will do
            else if (getTarget() == null)
                level.getEntitiesOfClass(Animal.class, getBoundingBox().inflate(HUNT_RANGE), pet -> isPet(pet) && canAttack(pet) && nearWater(pet)).stream()
                        .min(Comparator.comparingDouble(this::distanceToSqr)).ifPresent(this::setTarget);
        }
        // Back in the water, or down on the ground, its leap is over; landing on whoever it leapt at, it strikes them
        if (isLeaping())
        {
            var target = getTarget();
            if (target != null && target.isAlive() && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox()))
            {
                target.hurtServer(level, damageSources().mobAttack(this), InvasionBalance.SKATE_LEAP_DAMAGE);
                playSound(SoundEvents.SLIME_ATTACK, 1.4F, 0.5F);
                entityData.set(DATA_LEAPING, false);
            }
            else if (++leapTicks > 3 && (isInWater() || onGround()))
                entityData.set(DATA_LEAPING, false);
        }
    }

    /**
     * Swims straight at a point where no path reaches it: turned to face it and pushed along.
     */
    private void swimToward(Vec3 target, double speed)
    {
        if (!isInWater())
            return;
        var toward = target.subtract(position());
        if (toward.lengthSqr() < 1.0E-4)
            return;
        float yaw = (float) (Math.atan2(toward.z, toward.x) * 180 / Math.PI) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        addDeltaMovement(toward.normalize().scale(0.035 * speed * getAttributeValue(Attributes.MOVEMENT_SPEED)));
    }

    private void moveToward(Vec3 target, double speed)
    {
        if (!getNavigation().moveTo(target.x, target.y, target.z, speed))
            swimToward(target, speed);
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("LeapRest", leapRest);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        leapRest = Math.max(0, input.getIntOr("LeapRest", 0));
    }

    /**
     * In the water, it swims at its target and bites, wheeling off after each bite and coming round again; at one out of the water within its leap's
     * reach, it bursts out in an arc at them; at one farther off, it swims as near as the water lets it.
     */
    private class HuntGoal extends Goal
    {
        private int repath;

        HuntGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && isInWater() && canAttack(target);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null || !(level() instanceof ServerLevel server))
                return;
            getLookControl().setLookAt(target, 30, 30);
            var at = target.position().add(0, target.getBbHeight() * 0.4, 0);

            if (!target.isInWater())
            {
                double dx = target.getX() - getX(), dz = target.getZ() - getZ();
                double across = Math.sqrt(dx * dx + dz * dz);
                if (leapRest <= 0 && across <= InvasionBalance.SKATE_LEAP_RANGE && target.getY() - getY() < 4)
                {
                    leap(server, target, dx, dz, across);
                    return;
                }
                if (--repath <= 0)
                {
                    repath = 10;
                    moveToward(new Vec3(target.getX(), getY(), target.getZ()), CHASE_SPEED);
                }
                return;
            }

            if (circling > 0)
            {
                circling--;
                var away = position().subtract(target.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
                var side = new Vec3(-away.z * circleSide, 0, away.x * circleSide);
                swimToward(target.position().add(away.add(side).normalize().scale(CIRCLE_RADIUS)), CIRCLE_SPEED);
                return;
            }
            if (distanceToSqr(at) <= BITE_REACH * BITE_REACH + target.getBbWidth())
            {
                if (bite <= 0)
                {
                    swingForAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
                    doHurtTarget(server, target);
                    playSound(SoundEvents.SLIME_ATTACK, 1, 0.6F);
                    bite = BITE_TICKS;
                    circling = CIRCLE_TICKS;
                    // Its chase path gives way to its wheel off
                    getNavigation().stop();
                    circleSide = random.nextBoolean() ? 1 : -1;
                }
                return;
            }
            if (--repath <= 0)
            {
                repath = 6;
                moveToward(at, CHASE_SPEED);
            }
        }

        /**
         * Out of the water in an arc that comes down on its target.
         */
        private void leap(ServerLevel server, LivingEntity target, double dx, double dz, double across)
        {
            getNavigation().stop();
            double flight = Math.max(8, across * 2.2);
            double rise = Math.max(0, target.getY() - getY()) + 1.2;
            // Gravity draws 0.08 a tick under a drag of 0.98: enough lift to clear the rise and come down over the target
            double up = Math.min(1.1, rise / flight * 2 + 0.04 * flight);
            setDeltaMovement(dx / flight * 1.1, up, dz / flight * 1.1);
            needsSync = true;
            entityData.set(DATA_LEAPING, true);
            leapTicks = 0;
            leapRest = InvasionBalance.SKATE_LEAP_REST;
            server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.5, getZ(), 20, 0.4, 0.2, 0.4, 0.2);
            playSound(SoundEvents.DOLPHIN_JUMP, 1.4F, 0.6F);
        }
    }

    /**
     * Out of the water and not in a leap, it slaps at whoever stands near and flops back toward the nearest water.
     */
    private class StrandedGoal extends Goal
    {
        private @Nullable BlockPos water;

        StrandedGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return !isInWater() && !isLeaping();
        }

        @Override
        public void start()
        {
            water = null;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            if (!(level() instanceof ServerLevel server))
                return;
            var target = getTarget();
            if (target != null && target.isAlive() && slap <= 0 && distanceToSqr(target) < 2.5 * 2.5)
            {
                target.hurtServer(server, damageSources().mobAttack(Skate.this), InvasionBalance.SKATE_SLAP_DAMAGE);
                playSound(SoundEvents.COD_FLOP, 1.4F, 0.5F);
                slap = InvasionBalance.SKATE_SLAP_TICKS;
            }
            if (!onGround() || tickCount % 10 != 0)
                return;
            if (water == null || !server.getFluidState(water).is(FluidTags.WATER))
                water = nearestWater(server);
            var toward = water == null ? new Vec3(random.nextFloat() - 0.5, 0, random.nextFloat() - 0.5)
                    : Vec3.atCenterOf(water).subtract(position()).multiply(1, 0, 1);
            if (toward.lengthSqr() > 1.0E-4)
                toward = toward.normalize();
            setDeltaMovement(toward.x * 0.3, 0.42, toward.z * 0.3);
            needsSync = true;
            playSound(SoundEvents.COD_FLOP, 1, 0.5F);
        }

        private @Nullable BlockPos nearestWater(ServerLevel server)
        {
            BlockPos best = null;
            double bestDistance = Double.MAX_VALUE;
            var origin = blockPosition();
            var cursor = new BlockPos.MutableBlockPos();
            for (int dx = -WATER_SEARCH; dx <= WATER_SEARCH; dx++)
                for (int dz = -WATER_SEARCH; dz <= WATER_SEARCH; dz++)
                    for (int dy = -3; dy <= 1; dy++)
                    {
                        cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        // Only the water's top, open to the air, which it can flop into, not water under the ground it is stranded on
                        if (!server.getFluidState(cursor).is(FluidTags.WATER) || !server.getBlockState(cursor.above()).isAir())
                            continue;
                        double distance = cursor.distSqr(origin);
                        if (distance < bestDistance)
                        {
                            bestDistance = distance;
                            best = cursor.immutable();
                        }
                    }
            return best;
        }
    }
}
