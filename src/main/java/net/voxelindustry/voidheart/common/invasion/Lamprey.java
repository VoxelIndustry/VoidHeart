package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * What a breach over the sea sends out to feed it: a long eel of flesh with a round sucking mouth ringed in teeth and a sac along its belly. It hunts the
 * sea's creatures, latching on and draining them, crops the tops of the kelp, strips the seagrass and leaves the coral dead, swelling with all it takes,
 * and once full it swims back to its breach's throat and bursts there, or once every rib stands, now and then lays roe under the raft or on a tether
 * instead. It leaves players be until one strikes it, then latches onto them and draws them
 * down until struck off, but never takes hold of anyone in a boat. It can't leave the water: stranded, it flops back toward it and dries out.
 */
public class Lamprey extends VoidMonster
{
    private static final EntityDataAccessor<Float>   DATA_MASS    = SynchedEntityData.defineId(Lamprey.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_BURST   = SynchedEntityData.defineId(Lamprey.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LATCHED = SynchedEntityData.defineId(Lamprey.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CHEW    = SynchedEntityData.defineId(Lamprey.class, EntityDataSerializers.BOOLEAN);

    private static final MobSounds SOUNDS = new MobSounds(SoundEvents.GUARDIAN_AMBIENT, SoundEvents.SALMON_HURT, SoundEvents.SLIME_DEATH,
            SoundEvents.SLIME_SQUISH_SMALL);

    private static final double CHASE_SPEED  = 1.4;
    private static final double CROP_SPEED   = 1.0;
    private static final double RETURN_SPEED = 1.5;
    private static final int    CROP_TRIES   = 24;
    private static final int    CROP_REACH   = 8;
    private static final int    CROP_ABOVE   = 4;
    private static final int    CROP_BELOW   = 48;
    private static final int    CHEW_TICKS   = 20;
    private static final int    HUNT_RANGE   = 16;
    private static final int    MOTES        = 24;
    private static final int    FLESH_COLOR  = 0x8C2030;
    // How near its throat it bursts, and how far it holds on to what it latched onto before falling away
    private static final double BURST_RANGE  = 2.5;
    private static final double LATCH_REACH  = 1.6;

    private @Nullable BlockPos home;
    private long node;
    private long instance = Breach.ANY_BREAK;
    private float yaw;
    private int  foraging;
    private int  hungry;
    private int  latchRest;
    // Whether, once full, it lays roe rather than going back to burst, settled when it first is
    private boolean spinDecided;
    private boolean spinner;

    public Lamprey(EntityType<? extends Lamprey> type, Level level)
    {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
        moveControl = new SmoothSwimmingMoveControl<>(this, 85, 10, 0.1F, 0.5F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(InvasionBalance.LAMPREY_HEALTH, InvasionBalance.LAMPREY_DAMAGE, InvasionBalance.LAMPREY_SPEED)
                .add(Attributes.FOLLOW_RANGE, HUNT_RANGE);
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
        goalSelector.addGoal(0, new BurstGoal());
        goalSelector.addGoal(1, new LatchGoal());
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(3, new ReturnGoal());
        goalSelector.addGoal(3, new SpawnGoal());
        goalSelector.addGoal(5, new CropGoal());
        goalSelector.addGoal(6, new RandomSwimmingGoal(this, 1.0, 20));
        // It senses what swims near through the water, round tethers and under the raft, without seeing it: vanilla's conditions ask for sight whatever
        // the goal is told, so its own are told otherwise
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, (target, level) -> wantsToEat(target))
        {
            {
                targetConditions.ignoreLineOfSight();
            }
        });
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_MASS, 0F);
        builder.define(DATA_BURST, -1);
        builder.define(DATA_LATCHED, -1);
        builder.define(DATA_CHEW, false);
    }

    /**
     * Ties it to the breach that sent it out.
     */
    public void bindTo(Breach breach)
    {
        home = breach.core().immutable();
        node = breach.node();
        instance = breach.instance();
        yaw = breach.yaw();
        setHomeTo(home, InvasionBalance.RAID_RANGE);
    }

    public @Nullable BlockPos home()
    {
        return home;
    }

    public long node()
    {
        return node;
    }

    public float mass()
    {
        return entityData.get(DATA_MASS);
    }

    public float fullness()
    {
        return Math.min(1, mass() / InvasionBalance.GORGER_CAPACITY);
    }

    public boolean isFull()
    {
        return mass() >= InvasionBalance.GORGER_CAPACITY;
    }

    public int burstAge()
    {
        return entityData.get(DATA_BURST);
    }

    public boolean isChewing()
    {
        return entityData.get(DATA_CHEW);
    }

    /**
     * Whether its mouth is fastened onto something.
     */
    public boolean isLatched()
    {
        return entityData.get(DATA_LATCHED) >= 0;
    }

    private @Nullable LivingEntity latched()
    {
        int id = entityData.get(DATA_LATCHED);
        return id >= 0 && level().getEntity(id) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private void latch(@Nullable LivingEntity target)
    {
        entityData.set(DATA_LATCHED, target == null ? -1 : target.getId());
        if (target == null)
            latchRest = InvasionBalance.LAMPREY_LATCH_REST;
    }

    void eat(float amount)
    {
        setMass(mass() + amount);
        hungry = 0;
        playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 0.5F + random.nextFloat() * 0.2F);
    }

    /**
     * Fills it up, for review.
     */
    public void fill()
    {
        setMass(InvasionBalance.GORGER_CAPACITY);
    }

    /**
     * Makes it lay roe as soon as it is full, for review.
     */
    public void spawnWhenFull()
    {
        spinDecided = true;
        spinner = true;
    }

    /**
     * Whether, full, it lays roe rather than going back to burst.
     */
    public boolean willSpawn()
    {
        return spinner;
    }

    private void setMass(float mass)
    {
        entityData.set(DATA_MASS, Math.clamp(mass, 0, InvasionBalance.GORGER_CAPACITY * 1.5F));
    }

    /**
     * The sea's creatures, never tamed ones nor axolotls, within its range and outside a ward.
     */
    private boolean wantsToEat(LivingEntity target)
    {
        if (isFull() || latchRest > 0 || !isPrey(target))
            return false;
        if (home != null && !home.closerToCenterThan(target.position(), InvasionBalance.RAID_RANGE))
            return false;
        return !(level() instanceof ServerLevel server) || !FleshBlocks.warded(server, target.getBlockX(), target.getBlockY(), target.getBlockZ());
    }

    static boolean isPrey(LivingEntity target)
    {
        if (target instanceof Axolotl || target instanceof TamableAnimal tame && tame.isTame())
            return false;
        return target instanceof WaterAnimal || target instanceof AgeableWaterCreature || target instanceof Turtle;
    }

    /**
     * Nobody in a boat or riding anything: it never takes hold of a rider.
     */
    @Override
    public boolean canAttack(LivingEntity target)
    {
        return super.canAttack(target) && !target.isPassenger();
    }

    /**
     * The water under its breach's throat, where it goes back to burst.
     */
    private @Nullable Vec3 throat()
    {
        if (home == null)
            return null;
        var middle = BreachThroat.middle(yaw);
        return new Vec3(home.getX() + middle[0] + 0.5, home.getY() - 2.5, home.getZ() + middle[1] + 0.5);
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level)
    {
        return level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) ? 10 : -10;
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
        // Out of the water it dries out, as a fish does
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
    public void aiStep()
    {
        // Its breach gone, it has nothing left to feed, as a gorger
        if (home != null && level() instanceof ServerLevel level && !Breach.holds(BreachState.get(level).breach(node), instance))
        {
            discard();
            return;
        }
        // Stranded, it flops back toward the water
        if (!isInWater() && onGround() && verticalCollision)
        {
            setDeltaMovement(getDeltaMovement().add((random.nextFloat() * 2 - 1) * 0.08F, 0.4F, (random.nextFloat() * 2 - 1) * 0.08F));
            setOnGround(false);
            needsSync = true;
            playSound(SoundEvents.COD_FLOP, 1, 0.6F);
        }
        super.aiStep();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (burstAge() < 0 && mass() > 0)
            foraging++;
        if (burstAge() < 0)
            hungry++;
        if (latchRest > 0)
            latchRest--;
        if (isFull() && getTarget() != null && isPrey(getTarget()))
            setTarget(null);
        // Full, it settles once and for all whether it lays roe where it is instead of going back to burst
        if (isFull() && !spinDecided)
        {
            spinDecided = true;
            spinner = random.nextFloat() < InvasionBalance.COCOON_SHARE && Cocoons.nestHasRoom(level, node, false);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        // Struck by what it holds, it is knocked loose
        if (hurt && isLatched() && source.getEntity() != null && source.getEntity().getId() == entityData.get(DATA_LATCHED))
            latch(null);
        return hurt;
    }

    private boolean isHomeOpen()
    {
        return home != null && level().getBlockState(home).is(InvasionContent.BREACH_CORE);
    }

    private boolean wantsHome()
    {
        if (spinner && isFull())
            return false;
        return isHomeOpen() && (isFull() || (mass() > 0 && foraging > InvasionBalance.GORGER_FORAGE_TICKS) || hungry > InvasionBalance.GORGER_GIVE_UP_TICKS);
    }

    private void startBurst()
    {
        if (burstAge() < 0)
        {
            latch(null);
            entityData.set(DATA_BURST, 0);
            getNavigation().stop();
            playSound(SoundEvents.WARDEN_HEARTBEAT, 1.5F, 1.6F);
        }
    }

    /**
     * Bursts in the throat: a cloud of gore in the water, hurting what swims too close, and its mass carried up into the tear.
     */
    private void burst(ServerLevel level)
    {
        var center = position().add(0, getBbHeight() * 0.5, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), center.x, center.y, center.z,
                50, getBbWidth() * 0.5, getBbHeight() * 0.5, getBbWidth() * 0.5, 0.3);
        level.sendParticles(ParticleTypes.BUBBLE, center.x, center.y, center.z, 40, 0.6, 0.6, 0.6, 0.2);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_DEATH, getSoundSource(), 1.6F, 0.4F);
        level.playSound(null, blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, getSoundSource(), 1.4F, 0.6F);

        double reach = InvasionBalance.GORGER_BURST_REACH;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach),
                other -> other != this && !(other instanceof Lamprey) && !(other instanceof Gorger)))
            if (living.distanceToSqr(center) <= reach * reach)
                living.hurtServer(level, damageSources().mobAttack(this), InvasionBalance.GORGER_BURST_DAMAGE);

        if (isHomeOpen())
        {
            var breach = BreachState.get(level).breach(node);
            if (breach != null && breach.core().equals(home))
            {
                breach.addMass(mass());
                BreachState.get(level).changed();
            }
            if (level.getBlockEntity(home) instanceof BreachCoreTile core)
                core.fed(level);
            var tear = Vec3.atBottomCenterOf(home).add(0, InvasionBalance.TEAR_LIFT + 2, 0);
            for (int i = 0; i < MOTES; i++)
            {
                var from = center.add((random.nextDouble() - 0.5) * getBbWidth(), (random.nextDouble() - 0.5) * getBbHeight(), (random.nextDouble() - 0.5) * getBbWidth());
                var toward = tear.subtract(from);
                level.sendParticles(new DustParticleOptions(FLESH_COLOR, 1.4F), from.x, from.y, from.z, 0, toward.x, toward.y, toward.z, 0.12);
            }
        }
        discard();
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (home != null)
            output.store("Home", BlockPos.CODEC, home);
        output.putLong("Node", node);
        if (instance != Breach.ANY_BREAK)
            output.putLong("Instance", instance);
        output.putFloat("Yaw", yaw);
        output.putFloat("Mass", mass());
        output.putInt("Foraging", foraging);
        output.putInt("Hungry", hungry);
        output.putBoolean("SpinDecided", spinDecided);
        output.putBoolean("Spinner", spinner);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        node = input.getLongOr("Node", 0);
        instance = input.getLongOr("Instance", Breach.ANY_BREAK);
        yaw = input.getFloatOr("Yaw", Breach.yawOf(node));
        if (home != null)
            setHomeTo(home, InvasionBalance.RAID_RANGE);
        float mass = input.getFloatOr("Mass", 0);
        setMass(Float.isFinite(mass) ? mass : 0);
        foraging = Math.max(0, input.getIntOr("Foraging", 0));
        hungry = Math.max(0, input.getIntOr("Hungry", 0));
        spinDecided = input.getBooleanOr("SpinDecided", false);
        spinner = input.getBooleanOr("Spinner", false);
    }

    /**
     * What it takes from a plant: the top of a kelp stalk over more kelp, seagrass and living coral.
     */
    static float massOf(LevelReader level, BlockPos pos, BlockState state)
    {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean kelpOverKelp = state.is(Blocks.KELP) && level.getBlockState(pos.below()).is(Blocks.KELP_PLANT);
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("minecraft") ? LampreyDiet.massOf(path, kelpOverKelp) : 0;
    }

    /**
     * What a cropped plant leaves: water where kelp or seagrass stood, so the stalk under the kelp grows a new top, and dead coral for living.
     */
    static BlockState cropped(BlockState state)
    {
        var dead = LampreyDiet.deadCoral(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath());
        if (dead != null)
        {
            var block = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(dead));
            if (block != Blocks.AIR)
                return block.withPropertiesOf(state);
        }
        return Blocks.WATER.defaultBlockState();
    }

    /**
     * Swims straight at a point where no path reaches it, as through an opening too narrow for one: turned to face it and pushed along.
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
        addDeltaMovement(toward.normalize().scale(0.03 * speed * getAttributeValue(Attributes.MOVEMENT_SPEED)));
    }

    /**
     * Sent out by one breach, near it.
     */
    static int countFrom(ServerLevel level, BlockPos core)
    {
        return level.getEntitiesOfClass(Lamprey.class, new AABB(core).inflate(InvasionBalance.RAID_RANGE + 16), lamprey -> core.equals(lamprey.home())).size();
    }

    /**
     * Holds on to what it latched onto, draining it: a creature until it dies and is eaten whole, a player who struck it, drawn down a little, until it
     * is struck off. It falls away from anything that leaves the water, that it can no longer reach, or that climbs into a boat.
     */
    private class LatchGoal extends Goal
    {
        private int drained;

        LatchGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return isLatched() && burstAge() < 0;
        }

        @Override
        public void start()
        {
            drained = 0;
            getNavigation().stop();
        }

        @Override
        public void stop()
        {
            if (isLatched())
                latch(null);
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
            var held = latched();
            if (held == null || !held.isInWater() || held.isPassenger() || distanceTo(held) > LATCH_REACH + held.getBbWidth() + 1.5 || !isInWater()
                    || !(level() instanceof ServerLevel server))
            {
                latch(null);
                return;
            }
            // Fastened to its side, facing in
            var side = position().subtract(held.position()).multiply(1, 0, 1);
            side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
            var at = held.position().add(side.scale(held.getBbWidth() * 0.5 + getBbWidth() * 0.4)).add(0, held.getBbHeight() * 0.35, 0);
            setPos(at.x, at.y, at.z);
            setDeltaMovement(Vec3.ZERO);
            getLookControl().setLookAt(held, 30, 30);
            if (held instanceof Player)
                held.addDeltaMovement(new Vec3(0, -InvasionBalance.LAMPREY_PULL, 0));
            if (++drained % InvasionBalance.LAMPREY_DRAIN_TICKS != 0)
                return;
            float drain = held instanceof Player ? InvasionBalance.LAMPREY_PLAYER_DRAIN : InvasionBalance.LAMPREY_DRAIN;
            held.hurtServer(server, damageSources().mobAttack(Lamprey.this), drain);
            server.sendParticles(new DustParticleOptions(FLESH_COLOR, 1.0F), getX(), getY() + getBbHeight() * 0.5, getZ(), 4, 0.15, 0.15, 0.15, 0.02);
            if (!held.isAlive() && isPrey(held))
            {
                eat(held.getMaxHealth());
                setTarget(null);
                latch(null);
            }
        }
    }

    /**
     * Swims at what it hunts, or at whoever struck it, and fastens on once its mouth reaches.
     */
    private class ChaseGoal extends Goal
    {
        private int repath;

        ChaseGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && target.isInWater() && burstAge() < 0 && !isLatched() && latchRest <= 0 && canAttack(target);
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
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
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            double reach = LATCH_REACH + target.getBbWidth() * 0.5;
            if (distanceToSqr(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ()) <= reach * reach)
            {
                latch(target);
                playSound(SoundEvents.SLIME_ATTACK, 1, 0.6F);
                return;
            }
            if (--repath <= 0)
            {
                repath = 8;
                if (!getNavigation().moveTo(target, CHASE_SPEED))
                    swimToward(target.position().add(0, target.getBbHeight() * 0.5, 0), CHASE_SPEED);
            }
        }
    }

    /**
     * Full, or long out with something in it, it swims back to its breach's throat and bursts on reaching it, or where it stands if it makes no headway.
     */
    private class ReturnGoal extends Goal
    {
        private int    repath;
        private double best;
        private int    stuck;

        ReturnGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return burstAge() < 0 && !isLatched() && wantsHome() && (getTarget() == null || isPrey(getTarget()));
        }

        @Override
        public void start()
        {
            repath = 0;
            best = Double.MAX_VALUE;
            stuck = 0;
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
            var throat = throat();
            if (throat == null)
                return;
            double distance = position().distanceTo(throat);
            if (distance <= BURST_RANGE)
            {
                startBurst();
                return;
            }
            if (distance < best - 1)
            {
                best = distance;
                stuck = 0;
            }
            else if (++stuck > InvasionBalance.GORGER_STUCK_TICKS)
            {
                startBurst();
                return;
            }
            if (--repath <= 0)
            {
                repath = 10;
                if (!getNavigation().moveTo(throat.x, throat.y, throat.z, RETURN_SPEED))
                    swimToward(throat, RETURN_SPEED);
            }
        }
    }

    /**
     * Full, a spawner swims to the nearest place to hang roe from, the underside of the raft or the side of a tether, stays there a while wrapping it in
     * strands, and lays it. With nowhere near, or its breach's nest full meanwhile, it goes back to burst after all.
     */
    private class SpawnGoal extends Goal
    {
        private static final int SEARCH = 10;

        private @Nullable BlockPos spot;
        private net.minecraft.core.Direction cling = net.minecraft.core.Direction.UP;
        private int laying;
        private int age;

        SpawnGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (!spinner || !isFull() || burstAge() >= 0 || isLatched() || !isInWater() || !(level() instanceof ServerLevel server))
                return false;
            if (!findSpot(server))
            {
                spinner = false;
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse()
        {
            return spinner && spot != null && burstAge() < 0 && !isLatched() && age < 600;
        }

        @Override
        public void start()
        {
            laying = 0;
            age = 0;
        }

        @Override
        public void stop()
        {
            // Given up on reaching its spot, it goes back to burst
            if (spot != null && age >= 600)
                spinner = false;
            spot = null;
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
            if (spot == null || !(level() instanceof ServerLevel server))
                return;
            age++;
            var target = Vec3.atCenterOf(spot);
            if (distanceToSqr(target) > 1.4 * 1.4)
            {
                if (getNavigation().isDone() && !getNavigation().moveTo(target.x, target.y, target.z, CROP_SPEED))
                    swimToward(target, CROP_SPEED);
                return;
            }
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().scale(0.3));
            laying++;
            double angle = laying * 0.6;
            server.sendParticles(new DustParticleOptions(FLESH_COLOR, 1.0F), target.x + Math.cos(angle) * 0.5, target.y, target.z + Math.sin(angle) * 0.5, 1, 0, 0, 0, 0);
            if (laying % 15 == 0)
                playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 0.5F + random.nextFloat() * 0.2F);
            if (laying < InvasionBalance.COCOON_SPIN_TICKS)
                return;
            // The spot still water and what it hangs from still there, or it goes back to burst
            if (!server.isLoaded(spot) || !BreachTethers.isWater(server.getBlockState(spot)) || support(server, spot) != cling
                    || !Cocoons.nestHasRoom(server, node, false) || !Cocoons.counted(server, node, target)
                    || BreachCocoon.layRoe(server, target, getYRot(), node, 0, cling) == null)
            {
                spinner = false;
                return;
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), getX(), getY() + 0.3, getZ(), 20,
                    0.3, 0.3, 0.3, 0.1);
            playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
            discard();
        }

        /**
         * The nearest water block under the raft, or beside a tether, within reach.
         */
        private boolean findSpot(ServerLevel server)
        {
            var origin = blockPosition();
            var cursor = new BlockPos.MutableBlockPos();
            double bestDistance = Double.MAX_VALUE;
            spot = null;
            for (int dx = -SEARCH; dx <= SEARCH; dx++)
                for (int dz = -SEARCH; dz <= SEARCH; dz++)
                    for (int dy = -3; dy <= 8; dy++)
                    {
                        cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        double distance = cursor.distSqr(origin);
                        if (distance >= bestDistance || !server.isLoaded(cursor) || !BreachTethers.isWater(server.getBlockState(cursor)))
                            continue;
                        var found = support(server, cursor);
                        if (found == null)
                            continue;
                        bestDistance = distance;
                        spot = cursor.immutable();
                        cling = found;
                    }
            return spot != null;
        }

        private net.minecraft.core.@Nullable Direction support(ServerLevel server, BlockPos water)
        {
            if (server.getBlockState(water.above()).is(InvasionContent.BREACH_BLOAT))
                return net.minecraft.core.Direction.UP;
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                if (server.getBlockState(water.relative(side)).is(InvasionContent.RIB_SINEW))
                    return side;
            return null;
        }
    }

    /**
     * Picks a plant it eats near it within its range, swims over and takes it.
     */
    private class CropGoal extends Goal
    {
        private @Nullable BlockPos spot;
        private int chewed;
        private int age;

        CropGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (isFull() || isLatched() || getTarget() != null || burstAge() >= 0 || wantsHome() || random.nextInt(6) != 0)
                return false;
            spot = findSpot();
            return spot != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return spot != null && age < 200 && getTarget() == null && !isFull() && !isLatched()
                    && massOf(level(), spot, level().getBlockState(spot)) > 0;
        }

        @Override
        public void start()
        {
            chewed = 0;
            age = 0;
            getNavigation().moveTo(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, CROP_SPEED);
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_CHEW, false);
            spot = null;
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
            age++;
            getLookControl().setLookAt(spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5);
            // Once it has its mouth on the plant it holds on a little farther, as the water lets it drift
            double reach = 1.4 + getBbWidth() * 0.5 + (chewed > 0 ? 1.2 : 0);
            var target = Vec3.atCenterOf(spot);
            if (distanceToSqr(target) > reach * reach)
            {
                if (getNavigation().isDone() && !getNavigation().moveTo(target.x, target.y, target.z, CROP_SPEED))
                    swimToward(target, CROP_SPEED);
                return;
            }
            getNavigation().stop();
            // It holds still in the water while it feeds
            setDeltaMovement(getDeltaMovement().scale(0.3));
            entityData.set(DATA_CHEW, true);
            if (++chewed < CHEW_TICKS || !(level() instanceof ServerLevel server))
                return;
            if (FleshBlocks.warded(server, spot.getX(), spot.getY(), spot.getZ()))
            {
                spot = null;
                return;
            }
            var state = server.getBlockState(spot);
            float mass = massOf(server, spot, state);
            if (mass <= 0)
            {
                spot = null;
                return;
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), spot.getX() + 0.5, spot.getY() + 0.5, spot.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
            // Tall seagrass goes whole, both its halves, or not at all where a ward holds either
            if (state.is(Blocks.TALL_SEAGRASS))
            {
                var other = state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER
                        ? spot.above() : spot.below();
                if (FleshBlocks.warded(server, other.getX(), other.getY(), other.getZ()))
                {
                    spot = null;
                    return;
                }
                if (server.getBlockState(other).is(Blocks.TALL_SEAGRASS))
                    server.setBlock(other, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            server.setBlock(spot, cropped(state), Block.UPDATE_ALL);
            eat(mass);
            spot = null;
        }

        private @Nullable BlockPos findSpot()
        {
            if (!(level() instanceof ServerLevel server))
                return null;
            // Whole columns of water at a time, from a little over it down toward the sea floor, as the sea's plants stand scattered and far apart
            var origin = blockPosition();
            var cursor = new BlockPos.MutableBlockPos();
            for (int i = 0; i < CROP_TRIES; i++)
            {
                int x = origin.getX() + random.nextInt(CROP_REACH * 2 + 1) - CROP_REACH, z = origin.getZ() + random.nextInt(CROP_REACH * 2 + 1) - CROP_REACH;
                cursor.set(x, origin.getY() + CROP_ABOVE, z);
                if (!server.isLoaded(cursor) || home != null && !home.closerThan(cursor, InvasionBalance.RAID_RANGE))
                    continue;
                boolean inWater = false;
                for (int y = origin.getY() + CROP_ABOVE; y >= origin.getY() - CROP_BELOW; y--)
                {
                    cursor.setY(y);
                    var state = server.getBlockState(cursor);
                    if (massOf(server, cursor, state) > 0 && !FleshBlocks.warded(server, x, y, z))
                        return cursor.immutable();
                    boolean water = state.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
                    if (water)
                        inWater = true;
                    // Over the water, air or raft, it looks on down into it, though not below itself through land; once in it, down to the first thing that
                    // isn't water: the plants stand on the floor, and nothing under it is reached
                    else if (inWater || y < origin.getY() - 2)
                        break;
                }
            }
            return null;
        }
    }

    /**
     * Stands still in the water, swelling and shaking, then bursts.
     */
    private class BurstGoal extends Goal
    {
        BurstGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return burstAge() >= 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, its burst only ends when it is gone
        {
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().scale(0.5));
            int age = burstAge() + 1;
            entityData.set(DATA_BURST, age);
            if (age >= InvasionBalance.GORGER_BURST_TICKS && level() instanceof ServerLevel server)
                burst(server);
        }
    }
}
