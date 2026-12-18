package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.DiverDraw;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The Cistern's warden: a hulking diving suit with nothing inside, a brass helmet with portholes, weighted boots, a tank on its back and a bell-mouthed hose
 * for a right hand. Its pump wheezes as it goes. It never swims: it sinks, walks the pool floors as it walks dry stone, hauls itself up a pool's wall hand
 * over hand, and the intakes don't pull on it. Near it a swimmer's air runs out twice as fast. Its grab ({@link DiverDraw}) hisses through the hose and
 * fogs its portholes, then holds a foe within reach and draws the air out of them, in water or out, until it is struck or the hold is spent; Water
 * Breathing and Conduit Power leave it nothing to draw. Between grabs it fights with its fist.
 */
public class Diver extends Automaton
{
    public static final float FIST_DAMAGE = 14;

    /** Ticks into its grab: through the tell, then {@link #HOLDING} while it holds, then on through its recovery; 0 when it isn't grabbing. */
    private static final EntityDataAccessor<Integer> DATA_GRAB = SynchedEntityData.defineId(Diver.class, EntityDataSerializers.INT);
    /** The id of the creature it holds, or -1. */
    private static final EntityDataAccessor<Integer> DATA_HELD = SynchedEntityData.defineId(Diver.class, EntityDataSerializers.INT);

    public static final int HOLDING = DiverDraw.TELL_TICKS + 1;

    private static final int    EXPERIENCE       = 100;
    private static final double SPEED            = 0.23;
    private static final double HEALTH           = 240;
    private static final double ARMOR            = 14;
    private static final double SIGHT_RANGE      = 32;
    private static final double STEP             = 1;
    /** Ticks after it notices a foe before it may first grab. */
    private static final int    FIRST_GRAB_DELAY = 20;
    /** How far it turns toward its foe each tick of the tell, in degrees. */
    private static final float  GRAB_TURN        = 15;
    /** How much higher or lower than its feet a foe's may stand to be grabbed. */
    private static final double GRAB_RISE        = 1.5;
    /** How much it would rather stroll to a pool than anywhere else. */
    private static final float  POOL_PULL        = 10;
    /** Where its hose's mouth is with the arm raised, from its feet: how high, how far ahead, and how far to its right. */
    public static final double  HOSE_HEIGHT      = 1.45;
    public static final double  HOSE_FORWARD     = 1.35;
    public static final double  HOSE_RIGHT       = 0.55;
    /** Where the valve atop its helmet is, from its feet. */
    private static final double VALVE_HEIGHT     = 2.25;

    private int grabCooldown = FIRST_GRAB_DELAY;
    private boolean forceGrab;
    private @Nullable LivingEntity held;
    private int heldTicks;
    /** What the draw has run up and not yet taken from the one it holds. */
    private double owed;
    private boolean answered;

    public Diver(EntityType<? extends Diver> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.WATER_BORDER, 0);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, FIST_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE)
                .add(Attributes.STEP_HEIGHT, STEP);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_GRAB, 0);
        builder.define(DATA_HELD, -1);
    }

    /** Ticks into its grab, or 0. */
    public int grabTicks()
    {
        return entityData.get(DATA_GRAB);
    }

    /** The id of the creature it holds, or -1. */
    public int heldId()
    {
        return entityData.get(DATA_HELD);
    }

    /** Whether its portholes are fogged: from the first hiss until it lets go. */
    public boolean isFogged()
    {
        int grab = grabTicks();
        return grab > 0 && grab <= HOLDING;
    }

    @Override
    protected void registerGoals()
    {
        // No float goal: it sinks
        goalSelector.addGoal(1, new GrabGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.DIVER;
    }

    /** It walks on toward a foe it can't path to, so in a pool it comes up against the wall and climbs. */
    @Override
    protected PathNavigation createNavigation(Level level)
    {
        return new WallClimberNavigation(this, level);
    }

    /** It hauls itself up a pool's wall, hand over hand. */
    @Override
    public boolean onClimbable()
    {
        return isInWater() && horizontalCollision || super.onClimbable();
    }

    /** It walks through water as through air, sinking and striding on the floor. */
    @Override
    protected boolean shouldTravelInFluid(FluidState fluid)
    {
        return !fluid.is(FluidTags.WATER) && super.shouldTravelInFluid(fluid);
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    /** Underwater it steps up as on land, and never strokes upward. */
    @Override
    protected void jumpInLiquid(TagKey<Fluid> fluid)
    {
        if (!fluid.equals(FluidTags.WATER))
            super.jumpInLiquid(fluid);
        else if (onGround())
            jumpFromGround();
    }

    /** It would rather stroll the pools. */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level)
    {
        return level.getFluidState(pos).is(FluidTags.WATER) ? POOL_PULL : super.getWalkTargetValue(pos, level);
    }

    /** While it grabs, its whole body turns with its head toward its foe, so the hose comes to bear. */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (grabTicks() > 0)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), GRAB_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            grabCooldown = Math.max(grabCooldown, FIRST_GRAB_DELAY);
        else if (grabCooldown > 0)
            grabCooldown--;
    }

    /**
     * Hisses at once if it has a target, wherever the target stands, whatever the cooldown, and takes hold if they are in reach at the end: for review.
     *
     * @return whether it will
     */
    public boolean grabNow()
    {
        if (getTarget() == null || grabTicks() > 0)
            return false;
        grabCooldown = 0;
        forceGrab = true;
        return true;
    }

    /** Swimmers near it lose one more air a tick at the odds water takes it, so their air runs out twice as fast. */
    private void drainSwimmers(ServerLevel level)
    {
        double reach = DiverDraw.SWIM_REACH;
        for (var swimmer : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), Diver::canDrown))
        {
            if (swimmer != this && swimmer.isEyeInFluid(FluidTags.WATER) && distanceToSqr(swimmer) <= reach * reach
                && DiverDraw.drainsSwimmer(swimmer.getAttributeValue(Attributes.OXYGEN_BONUS), random.nextDouble()))
                swimmer.setAirSupply(swimmer.getAirSupply() - 1);
        }
    }

    private static boolean canDrown(LivingEntity creature)
    {
        return creature.isAlive() && !creature.isSpectator() && !creature.canBreatheUnderwater() && !MobEffectUtil.hasWaterBreathing(creature)
               && !(creature instanceof Player player && player.getAbilities().invulnerable);
    }

    private boolean inReach(LivingEntity target)
    {
        double across = Math.sqrt(Mth.square(target.getX() - getX()) + Mth.square(target.getZ() - getZ()));
        return DiverDraw.inReach(across, target.getBbWidth() / 2) && Math.abs(target.getY() - getY()) <= GRAB_RISE && getSensing().hasLineOfSight(target);
    }

    private void takeHold(LivingEntity target)
    {
        held = target;
        heldTicks = 0;
        owed = 0;
        answered = false;
        entityData.set(DATA_HELD, target.getId());
        DiverHold.hold(target, this);
        playSound(VoidHeartSounds.DIVER_GRAB, 1.4F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** Draws a tick of air out of whoever it holds, drowning them once none is left; unless water can't drown them, when the hose only sputters. */
    private void drawBreath(ServerLevel level, LivingEntity creature)
    {
        if (MobEffectUtil.hasWaterBreathing(creature))
        {
            if (!answered)
                playSound(VoidHeartSounds.DIVER_SPUTTER, 1.2F, 1);
            answered = true;
            return;
        }
        var breath = DiverDraw.draw(creature.getAirSupply(), owed, creature.getAttributeValue(Attributes.OXYGEN_BONUS));
        owed = breath.owed();
        creature.setAirSupply(breath.air());
        if (breath.drowned())
        {
            level.broadcastEntityEvent(creature, (byte) 67);
            creature.hurtServer(level, damageSources().drown(), DiverDraw.DROWN_DAMAGE);
        }
        if (heldTicks % 10 == 0)
            playSound(VoidHeartSounds.DIVER_DRAW, 1.2F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** Lets go of whoever it holds, if anyone, and stands back a moment if it was holding. */
    private void letGo()
    {
        if (held == null)
            return;
        DiverHold.release(held, this);
        held = null;
        entityData.set(DATA_HELD, -1);
        if (grabTicks() == HOLDING)
            entityData.set(DATA_GRAB, HOLDING + 1);
        playSound(VoidHeartSounds.DIVER_RELEASE, 1.2F, 1);
    }

    /** A blow on it breaks its hold. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && source.getEntity() != null)
            letGo();
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        letGo();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (!level().isClientSide())
            letGo();
        super.remove(reason);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive() && !isResting() && !isDormant())
            drainSwimmers(level);
        // Gone dormant, its goals no longer run, so it lets go here rather than pin whoever it held
        if (!level().isClientSide() && isDormant())
            letGo();
        if (level().isClientSide())
            effects();
    }

    /** Bubbles rise from its helmet's valve under water; its hose hisses through the tell; a stream is drawn out of whoever it holds into the hose. */
    private void effects()
    {
        boolean underwater = isEyeInFluid(FluidTags.WATER);
        if (underwater && random.nextInt(3) == 0)
            level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, getX() + (random.nextDouble() - 0.5) * 0.2, getY() + VALVE_HEIGHT, getZ() + (random.nextDouble() - 0.5) * 0.2,
                    0, 0.04, 0);

        int grab = grabTicks();
        if (grab <= 0 || grab > HOLDING)
            return;
        var hose = hoseMouth();
        if (grab < HOLDING)
        {
            var hiss = isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.WHITE_SMOKE;
            level().addParticle(hiss, hose.x, hose.y, hose.z, (random.nextDouble() - 0.5) * 0.05, 0.02, (random.nextDouble() - 0.5) * 0.05);
            return;
        }
        if (!(level().getEntity(heldId()) instanceof LivingEntity creature))
            return;
        var mouth = new Vec3(creature.getX(), creature.getEyeY() - 0.15, creature.getZ());
        var drawn = creature.isEyeInFluid(FluidTags.WATER) ? ParticleTypes.BUBBLE : ParticleTypes.BUBBLE_POP;
        for (int puff = 0; puff < 2; puff++)
        {
            double along = random.nextDouble();
            var at = mouth.lerp(hose, along);
            var toward = hose.subtract(mouth).scale(0.12);
            level().addParticle(drawn, at.x + (random.nextDouble() - 0.5) * 0.1, at.y + (random.nextDouble() - 0.5) * 0.1, at.z + (random.nextDouble() - 0.5) * 0.1,
                    toward.x, toward.y, toward.z);
        }
    }

    /** Its hose's mouth with the arm raised before it. */
    public Vec3 hoseMouth()
    {
        double forwardX = -Mth.sin(yBodyRot * Mth.DEG_TO_RAD);
        double forwardZ = Mth.cos(yBodyRot * Mth.DEG_TO_RAD);
        // Its right, facing that way
        double rightX = -forwardZ;
        double rightZ = forwardX;
        return new Vec3(getX() + forwardX * HOSE_FORWARD + rightX * HOSE_RIGHT, getY() + HOSE_HEIGHT, getZ() + forwardZ * HOSE_FORWARD + rightZ * HOSE_RIGHT);
    }

    /**
     * It hisses through its hose for {@link DiverDraw#TELL_TICKS}, turning to its foe, then takes hold of them if they are still in reach and draws their
     * breath until the hold is spent, it is struck or they are torn away, and stands back a moment.
     */
    private final class GrabGoal extends Goal
    {
        private GrabGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (grabCooldown > 0 || target == null || !target.isAlive() || isOverloaded())
                return false;
            return forceGrab || inReach(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return grabTicks() > 0 && !isOverloaded();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            entityData.set(DATA_GRAB, 1);
            playSound(VoidHeartSounds.DIVER_HISS, 1.4F, 1);
        }

        @Override
        public void stop()
        {
            letGo();
            entityData.set(DATA_GRAB, 0);
            grabCooldown = DiverDraw.COOLDOWN_TICKS;
            forceGrab = false;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a grab already over must not start another past its cooldown
            if (grabTicks() == 0 || isOverloaded())
                return;
            getNavigation().stop();
            var level = (ServerLevel) level();
            var target = getTarget();
            int grab = grabTicks();
            var facing = held != null ? held : target;
            if (facing != null && grab < HOLDING)
            {
                getLookControl().setLookAt(facing, 30, 30);
                float toward = (float) Math.toDegrees(Math.atan2(facing.getZ() - getZ(), facing.getX() - getX())) - 90;
                setYRot(Mth.approachDegrees(getYRot(), toward, GRAB_TURN));
            }
            else if (held != null)
                getLookControl().setLookAt(held, 30, 30);

            if (grab < DiverDraw.TELL_TICKS)
            {
                entityData.set(DATA_GRAB, grab + 1);
                return;
            }
            if (grab == DiverDraw.TELL_TICKS)
            {
                if (target != null && target.isAlive() && inReach(target) && !DiverHold.heldByAnother(target, Diver.this))
                {
                    takeHold(target);
                    entityData.set(DATA_GRAB, HOLDING);
                }
                else
                {
                    playSound(VoidHeartSounds.DIVER_RELEASE, 1, 1.3F);
                    entityData.set(DATA_GRAB, HOLDING + 1);
                }
                return;
            }
            if (grab == HOLDING)
            {
                if (held == null || !held.isAlive() || held.level() != level || held.isRemoved()
                    || !DiverDraw.holds(heldTicks, Math.sqrt(distanceToSqr(held))))
                {
                    letGo();
                    return;
                }
                heldTicks++;
                drawBreath(level, held);
                return;
            }
            // Standing back
            int next = grab + 1;
            entityData.set(DATA_GRAB, next > HOLDING + DiverDraw.RECOVER_TICKS ? 0 : next);
        }
    }
}
