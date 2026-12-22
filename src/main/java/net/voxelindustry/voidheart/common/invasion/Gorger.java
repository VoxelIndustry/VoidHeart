package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * What a breach sends out to feed it: a low, six-legged thing that is mostly a mouth. It grazes the land round the tear, grass to dirt, plants away and a
 * glebe down to its sprouts, and hunts the animals there, swelling with all it eats, and once full it hurries back and bursts beside the tear, which takes
 * in its mass. Killed on the way, it takes its mass with it. It leaves players be until one hurts it. Sent out by a breach over water, it is a raider: it
 * swims slowly across to the nearest coast in its raid range ({@link BreachCoasts}), grazes there, and swims home full.
 */
public class Gorger extends VoidMonster
{
    private static final EntityDataAccessor<Float>   DATA_MASS  = SynchedEntityData.defineId(Gorger.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_BURST = SynchedEntityData.defineId(Gorger.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CHEW  = SynchedEntityData.defineId(Gorger.class, EntityDataSerializers.BOOLEAN);

    private static final MobSounds SOUNDS = new MobSounds(SoundEvents.HOGLIN_AMBIENT, SoundEvents.SLIME_HURT, SoundEvents.SLIME_DEATH,
            SoundEvents.SLIME_SQUISH_SMALL);

    private static final double CHASE_SPEED  = 1.3;
    private static final double GRAZE_SPEED  = 0.9;
    private static final double RETURN_SPEED = 1.35;
    private static final int    GRAZE_TRIES  = 24;
    private static final int    GRAZE_REACH  = 9;
    private static final int    CHEW_TICKS   = 20;
    private static final int    HUNT_RANGE   = 16;
    private static final int    MOTES        = 24;
    private static final int    FLESH_COLOR  = 0x8C2030;
    // How far above or below its pool a returning gorger may stand and still be taken in at its edge
    private static final double DIGEST_RISE  = 2.5;

    private @Nullable BlockPos home;
    // From the gathering on, the pool it makes for to be digested in rather than bursting at the tear, and how far into that it is
    private @Nullable BlockPos pool;
    private int digestAge = -1;
    private long node;
    // When its breach broke, so one broken again after a reset doesn't take it for its own
    private long instance = Breach.ANY_BREAK;
    private int  foraging;
    // Ticks since it last ate anything
    private int  hungry;
    // Whether, once full, it spins a cocoon instead of going back to burst, settled when it first is
    private boolean spinDecided;
    private boolean spinner;
    // Whether the cocoon it spins holds a spreader rather than a shoggoth
    private boolean spinsSpreader;
    // Whether review made it a spinner, so it spins however full its nest
    private boolean spinForced;
    private int     spinTicks;
    // Sent out by a breach over water, it ranges as far as the coast it raids, and remembers the landings it failed to climb out at
    private boolean raider;
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet failedLandings = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    private static final int VEIN_COLOR = 0x5E1028;

    public Gorger(EntityType<? extends Gorger> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(InvasionBalance.GORGER_HEALTH, InvasionBalance.GORGER_DAMAGE, InvasionBalance.GORGER_SPEED)
                .add(Attributes.FOLLOW_RANGE, HUNT_RANGE);
    }

    @Override
    protected MobSounds sounds()
    {
        return SOUNDS;
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(7);
        goalSelector.addGoal(1, new BurstGoal());
        goalSelector.addGoal(1, new DigestGoal());
        goalSelector.addGoal(1, new SpinGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, CHASE_SPEED, false));
        goalSelector.addGoal(3, new ReturnGoal());
        goalSelector.addGoal(5, new GrazeGoal());
        goalSelector.addGoal(6, new RoamGoal());
        goalSelector.addGoal(6, new RaidGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Animal.class, 10, true, false, (target, level) -> wantsToEat(target)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_MASS, 0F);
        builder.define(DATA_BURST, -1);
        builder.define(DATA_CHEW, false);
    }

    /**
     * Ties it to the tear that sent it out.
     */
    public void bindTo(Breach breach)
    {
        this.home = breach.core().immutable();
        this.node = breach.node();
        this.instance = breach.instance();
        // A raider only where water lies round it and a coast past the water to raid
        this.raider = breach.wetShare() > 0 && level() instanceof ServerLevel server && !BreachCoasts.landings(server, breach).isEmpty();
        setHomeTo(home, range());
    }

    public @Nullable BlockPos home()
    {
        return home;
    }

    /**
     * How far from its tear it feeds: its grazing range, or for a raider the breach's raid range.
     */
    public int range()
    {
        return raider ? InvasionBalance.RAID_RANGE : InvasionBalance.GRAZE_RANGE;
    }

    /**
     * Whether it was sent out by a breach over water, and swims to the coast to graze.
     */
    public boolean isRaider()
    {
        return raider;
    }

    /**
     * The node of the breach it feeds, meaningful only once it has a home.
     */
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

    /**
     * Ticks into its burst, or -1 while it isn't bursting.
     */
    public int burstAge()
    {
        return entityData.get(DATA_BURST);
    }

    public boolean isChewing()
    {
        return entityData.get(DATA_CHEW);
    }

    /**
     * Fills it up, for review.
     */
    public void fill()
    {
        eat(InvasionBalance.GORGER_CAPACITY);
    }

    void eat(float amount)
    {
        setMass(mass() + amount);
        hungry = 0;
        playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 0.6F + random.nextFloat() * 0.2F);
    }

    private void setMass(float mass)
    {
        float clamped = Math.clamp(mass, 0, InvasionBalance.GORGER_CAPACITY * 1.5F);
        entityData.set(DATA_MASS, clamped);
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null)
            scale.setBaseValue(1 + (InvasionBalance.GORGER_FULL_SCALE - 1) * Math.min(1, clamped / InvasionBalance.GORGER_CAPACITY));
    }

    private boolean wantsToEat(LivingEntity target)
    {
        if (isFull() || !(target instanceof Animal) || (target instanceof TamableAnimal tame && tame.isTame()))
            return false;
        if (home != null && !home.closerToCenterThan(target.position(), range()))
            return false;
        return !(level() instanceof ServerLevel server) || !FleshBlocks.warded(server, target.getBlockX(), target.getBlockY(), target.getBlockZ());
    }

    /**
     * An animal it kills it eats whole, its mass by its health.
     */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        // An animal that fled into a ward since it was picked is let go
        if (target instanceof Animal && FleshBlocks.warded(level, target.getBlockX(), target.getBlockY(), target.getBlockZ()))
        {
            setTarget(null);
            return false;
        }
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && target instanceof Animal animal && animal.isDeadOrDying())
        {
            eat(animal.getMaxHealth());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), animal.getX(),
                    animal.getY() + animal.getBbHeight() * 0.5, animal.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
            setTarget(null);
        }
        return hurt;
    }

    @Override
    public void aiStep()
    {
        // Its breach closed or deleted while it was out, perhaps while its chunk lay unloaded, or broken anew since, it has nothing left to feed and is
        // gone, before its goals can take another bite. Bound to a breach is having a home; node 0 is a node like any other
        if (home != null && level() instanceof ServerLevel level && !Breach.holds(BreachState.get(level).breach(node), instance))
        {
            discard();
            return;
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
        // Full, it settles once and for all whether it spins a cocoon where it is instead of going back to burst
        if (isFull() && !spinDecided)
        {
            spinDecided = true;
            spinsSpreader = random.nextFloat() < InvasionBalance.SPREADER_SHARE && Infestations.roomForSpreader(level, node, true);
            spinner = random.nextFloat() < InvasionBalance.COCOON_SHARE && Cocoons.nestHasRoom(level, node, spinsSpreader);
        }
        // Full, it lets go of whatever it hunted and makes for the tear
        if (isFull() && getTarget() instanceof Animal)
            setTarget(null);
    }

    private boolean isHomeOpen()
    {
        return home != null && level().getBlockState(home).is(InvasionContent.BREACH_CORE);
    }

    private boolean wantsHome()
    {
        // A spinner full stays where it finished feeding, waiting to land if it must, unless water keeps it from spinning there
        if (spinner && isFull() && !isInWater())
            return false;
        return isHomeOpen() && (isFull() || (mass() > 0 && foraging > InvasionBalance.GORGER_FORAGE_TICKS) || hungry > InvasionBalance.GORGER_GIVE_UP_TICKS);
    }

    private void startBurst()
    {
        if (burstAge() < 0)
        {
            entityData.set(DATA_BURST, 0);
            getNavigation().stop();
            playSound(SoundEvents.WARDEN_HEARTBEAT, 1.5F, 1.4F);
        }
    }

    /**
     * Bursts beside the tear: a spray of gore that hurts whoever stands too close, and its mass carried into the tear.
     */
    private void burst(ServerLevel level)
    {
        var center = position().add(0, getBbHeight() * 0.5, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), center.x, center.y, center.z,
                60, getBbWidth() * 0.4, getBbHeight() * 0.4, getBbWidth() * 0.4, 0.35);
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.playSound(null, blockPosition(), SoundEvents.SLIME_DEATH, getSoundSource(), 1.6F, 0.5F);
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.6F, 1.6F);

        double reach = InvasionBalance.GORGER_BURST_REACH;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), other -> other != this && !(other instanceof Gorger)))
        {
            if (living.distanceToSqr(center) <= reach * reach)
                living.hurtServer(level, damageSources().mobAttack(this), InvasionBalance.GORGER_BURST_DAMAGE);
        }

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
            // Its mass streams into the tear as motes, each sent off toward it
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

    /**
     * The nearest of its gathering breach's pools with acid at its top, where it goes to be digested, or null while its breach doesn't gather or has none.
     */
    private @Nullable BlockPos choosePool(ServerLevel level)
    {
        var breach = BreachState.get(level).breach(node);
        if (breach == null || home == null || !breach.core().equals(home) || !breach.stage().atLeast(HarvestStage.GATHERING))
            return null;
        BlockPos best = null;
        double bestDistance = (double) InvasionBalance.GRAZE_RANGE * InvasionBalance.GRAZE_RANGE;
        for (var tentacle : breach.tentacles())
        {
            if (tentacle.stage() != Tentacle.Stage.DONE)
                continue;
            for (var acid : tentacle.fill())
            {
                if (!level.isLoaded(acid) || level.getFluidState(acid).getType() != InvasionContent.ACID || !level.getBlockState(acid.above()).isAir())
                    continue;
                double distance = acid.distToCenterSqr(position());
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    best = acid.immutable();
                }
            }
        }
        return best;
    }

    /**
     * Whether it is sinking into a pool to be digested.
     */
    public boolean isDigesting()
    {
        return digestAge >= 0;
    }

    private void startDigest()
    {
        if (digestAge < 0)
        {
            digestAge = 0;
            getNavigation().stop();
            playSound(SoundEvents.HONEY_DRINK.value(), 1.2F, 0.5F);
        }
    }

    /**
     * Digested in its pool: its mass, and a share more, goes to its breach, and the pool churns.
     */
    private void digest(ServerLevel level)
    {
        var center = position().add(0, getBbHeight() * 0.3, 0);
        level.sendParticles(ParticleTypes.BUBBLE_POP, center.x, center.y + 0.5, center.z, 30, getBbWidth() * 0.6, 0.2, getBbWidth() * 0.6, 0.05);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), center.x, center.y, center.z,
                20, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0.1);
        level.playSound(null, blockPosition(), SoundEvents.LAVA_EXTINGUISH, getSoundSource(), 1.0F, 0.6F);
        var breach = BreachState.get(level).breach(node);
        if (isHomeOpen() && breach != null && breach.core().equals(home))
        {
            breach.addMass(mass() * InvasionBalance.DIGEST_MASS_SHARE);
            BreachState.get(level).changed();
            if (level.getBlockEntity(home) instanceof BreachCoreTile core)
                core.fed(level);
        }
        discard();
    }

    /**
     * Makes it go home once full rather than ever spin a cocoon, for review.
     */
    public void goHomeWhenFull()
    {
        spinDecided = true;
        spinner = false;
        spinsSpreader = false;
    }

    /**
     * Makes it spin a cocoon as soon as it is full, for review.
     */
    public void spinWhenFull()
    {
        spinDecided = true;
        spinner = true;
        spinForced = true;
        spinsSpreader = random.nextFloat() < InvasionBalance.SPREADER_SHARE;
    }

    public boolean isSpinning()
    {
        return spinTicks > 0;
    }

    /**
     * Whether, full, it spins a cocoon rather than going back to burst.
     */
    public boolean willSpin()
    {
        return spinner;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("SpinDecided", spinDecided);
        output.putBoolean("Spinner", spinner);
        output.putBoolean("SpinsSpreader", spinsSpreader);
        output.putBoolean("SpinForced", spinForced);
        if (home != null)
            output.store("Home", BlockPos.CODEC, home);
        output.putLong("Node", node);
        if (instance != Breach.ANY_BREAK)
            output.putLong("Instance", instance);
        output.putFloat("Mass", mass());
        output.putInt("Foraging", foraging);
        output.putInt("Hungry", hungry);
        output.putBoolean("Raider", raider);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        node = input.getLongOr("Node", 0);
        instance = input.getLongOr("Instance", input.getLongOr("BrokeAt", Breach.ANY_BREAK));
        raider = input.getBooleanOr("Raider", false);
        if (home != null)
            setHomeTo(home, range());
        float mass = input.getFloatOr("Mass", 0);
        setMass(Float.isFinite(mass) ? mass : 0);
        foraging = Math.max(0, input.getIntOr("Foraging", 0));
        hungry = Math.max(0, input.getIntOr("Hungry", 0));
        spinDecided = input.getBooleanOr("SpinDecided", false);
        spinner = input.getBooleanOr("Spinner", false);
        spinsSpreader = input.getBooleanOr("SpinsSpreader", false);
        spinForced = input.getBooleanOr("SpinForced", false);
    }

    /**
     * What the gorger eats of a block, if anything: grass, crops, plants and leaves, and a glebe's cells past sprouting.
     */
    static float massOf(BlockState state)
    {
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK))
            return InvasionBalance.MASS_GRASS;
        if (state.is(BlockTags.CROPS) || GlebeContent.isCell(state) && state.getValue(GlebeCellBlock.STAGE) != Glebe.Stage.SPROUT.ordinal())
            return InvasionBalance.MASS_CROP;
        if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.REPLACEABLE_BY_TREES))
            return InvasionBalance.MASS_PLANT;
        return 0;
    }

    /**
     * Full, a spinner stands where it finished feeding and wraps itself in veined flesh, which becomes a cocoon.
     */
    private class SpinGoal extends Goal
    {
        SpinGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return spinner && isFull() && burstAge() < 0 && onGround() && !isInWater() && getLastHurtByMob() == null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            getNavigation().stop();
        }

        @Override
        public void stop()
        {
            spinTicks = 0;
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
            getNavigation().stop();
            spinTicks++;
            if (!(level() instanceof ServerLevel server))
                return;
            // Strands of vein wind up round it as it turns
            double angle = spinTicks * 0.6;
            double rise = getBbHeight() * spinTicks / InvasionBalance.COCOON_SPIN_TICKS;
            server.sendParticles(new DustParticleOptions(VEIN_COLOR, 1.2F), getX() + Math.cos(angle) * getBbWidth() * 0.6, getY() + rise,
                    getZ() + Math.sin(angle) * getBbWidth() * 0.6, 1, 0, 0, 0, 0);
            if (spinTicks % 15 == 0)
                playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 0.5F + random.nextFloat() * 0.2F);
            if (spinTicks >= InvasionBalance.COCOON_SPIN_TICKS)
            {
                boolean spreader = spinsSpreader;
                // Others may have spent its breach's last spreaders while it spun, and then its cocoon holds a shoggoth instead, as one opening
                // past the limit does
                if (spreader && !spinForced && !Infestations.roomForSpreader(server, node, true))
                    spreader = false;
                // Another may have filled its nest while it spun, and then it goes back to burst after all
                if (!spinForced && !Cocoons.nestHasRoom(server, node, spreader))
                {
                    spinner = false;
                    return;
                }
                // A spreader's cocoon hangs from a wall or column near, if there is one
                var wall = spreader ? CocoonWalls.find(server, blockPosition(), random) : null;
                // Strayed past where its nest counts cocoons, down a cave say, it goes back to burst rather than spin one the nest can't see
                if (!spinForced && !Cocoons.counted(server, node, wall != null ? wall.at() : position()))
                {
                    spinner = false;
                    return;
                }
                var cocoon = wall != null
                        ? BreachCocoon.spin(server, wall.at(), getYRot(), node, 0, true, wall.toward())
                        : BreachCocoon.spin(server, position(), getYRot(), node, 0, spreader, null);
                // No cocoon made, it keeps its mass and goes back to burst
                if (cocoon == null)
                {
                    spinner = false;
                    return;
                }
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), getX(),
                        getY() + getBbHeight() * 0.5, getZ(), 30, getBbWidth() * 0.4, getBbHeight() * 0.4, getBbWidth() * 0.4, 0.15);
                playSound(SoundEvents.SLIME_SQUISH, 1.2F, 0.5F);
                discard();
            }
        }
    }

    /**
     * Stands still, swelling and shaking, then bursts.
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
            int age = burstAge() + 1;
            entityData.set(DATA_BURST, age);
            if (age >= InvasionBalance.GORGER_BURST_TICKS && level() instanceof ServerLevel server)
                burst(server);
        }
    }

    /**
     * Sinks into its pool, churning it, until it is digested. Holding the jump keeps it from swimming up out of the acid.
     */
    private class DigestGoal extends Goal
    {
        DigestGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return digestAge >= 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, its digesting only ends when it is gone
        {
            digestAge++;
            if (pool != null)
                getMoveControl().setWantedPosition(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5, 0.6);
            setDeltaMovement(getDeltaMovement().add(0, -0.02, 0));
            if (level() instanceof ServerLevel server)
            {
                if (digestAge % 4 == 0)
                    server.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + getBbHeight() * 0.6, getZ(), 4, getBbWidth() * 0.5, 0.1,
                            getBbWidth() * 0.5, 0.02);
                if (digestAge >= InvasionBalance.DIGEST_TICKS)
                    digest(server);
            }
        }
    }

    /**
     * Full, or long out with something in it, it hurries back to the tear and bursts on reaching it, or from the gathering on makes for a pool to be
     * digested in, and failing to reach one goes on to the tear.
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
            return burstAge() < 0 && digestAge < 0 && getTarget() == null && wantsHome();
        }

        @Override
        public void start()
        {
            repath = 0;
            best = Double.MAX_VALUE;
            stuck = 0;
            pool = level() instanceof ServerLevel server ? choosePool(server) : null;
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
            if (pool != null)
            {
                double px = getX() - pool.getX() - 0.5, pz = getZ() - pool.getZ() - 0.5;
                // At the pool's edge, not under it in a tunnel or over it on a ledge, or in its acid
                boolean beside = Math.abs(getY() - pool.getY()) <= DIGEST_RISE;
                if (beside && px * px + pz * pz <= InvasionBalance.DIGEST_REACH * InvasionBalance.DIGEST_REACH || level().getFluidState(blockPosition()).getType() == InvasionContent.ACID)
                {
                    startDigest();
                    return;
                }
            }
            var target = pool != null ? pool : home;
            double dx = getX() - target.getX() - 0.5, dz = getZ() - target.getZ() - 0.5;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (pool == null && distance <= InvasionBalance.GORGER_BURST_RANGE)
            {
                startBurst();
                return;
            }
            // Ribs, cliffs or water between it and the tear: it bursts where it stands rather than wait there for good
            if (distance < best - 1)
            {
                best = distance;
                stuck = 0;
            }
            else if (++stuck > InvasionBalance.GORGER_STUCK_TICKS)
            {
                // A pool it can't reach it gives up on for the tear
                if (pool != null)
                {
                    pool = null;
                    best = Double.MAX_VALUE;
                    stuck = 0;
                    repath = 0;
                    return;
                }
                startBurst();
                return;
            }
            if (--repath <= 0)
            {
                repath = 10;
                // Out on the water a path may not reach that far: it swims straight for it
                if (!getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, RETURN_SPEED))
                    getMoveControl().setWantedPosition(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, RETURN_SPEED);
            }
        }
    }

    /**
     * Gone a while without finding a bite, it sets off out past its tear's flesh, where there is still something to eat, grazing again as soon as it
     * finds some.
     */
    private class RoamGoal extends Goal
    {
        private int age;

        RoamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (isFull() || getTarget() != null || burstAge() >= 0 || wantsHome() || home == null || hungry < InvasionBalance.GORGER_ROAM_AFTER
                    || random.nextInt(10) != 0 || !(level() instanceof ServerLevel server) || raider && offShore())
                return false;
            var breach = BreachState.get(server).breach(node);
            int reach = breach == null ? 0 : BreachGrowth.reach(breach.ribs());
            double from = Math.min(reach + 6, InvasionBalance.GRAZE_RANGE - 8), to = InvasionBalance.GRAZE_RANGE - 4;
            double angle = random.nextDouble() * Math.PI * 2, distance = from + random.nextDouble() * (to - from);
            int x = home.getX() + (int) Math.round(Math.cos(angle) * distance), z = home.getZ() + (int) Math.round(Math.sin(angle) * distance);
            if (!server.isLoaded(new BlockPos(x, home.getY(), z)))
                return false;
            int y = server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            age = 0;
            return getNavigation().moveTo(x + 0.5, y, z + 0.5, GRAZE_SPEED);
        }

        @Override
        public boolean canContinueToUse()
        {
            return !getNavigation().isDone() && age < 600 && getTarget() == null && !wantsHome() && hungry > 0;
        }

        @Override
        public void tick()
        {
            age++;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /**
     * Whether it is out on the water, the sea's ice or its breach's flesh, rather than on land it may graze.
     */
    private boolean offShore()
    {
        var on = getBlockStateOn();
        return isInWater() || FleshBlocks.isFlesh(on) || on.is(BlockTags.ICE);
    }

    /**
     * A raider gone a while without a bite while out on the water or its breach's raft swims for the nearest coast in its raid range, slowly, making for
     * a spot a little inland, and grazes again as soon as it is ashore.
     */
    private class RaidGoal extends Goal
    {
        private CoastFinder.@Nullable Landing landing;
        private int    age;
        private int    repath;
        private double best;
        private int    stuck;

        RaidGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (!raider || isFull() || getTarget() != null || burstAge() >= 0 || wantsHome() || home == null || hungry < InvasionBalance.GORGER_ROAM_AFTER
                    || random.nextInt(10) != 0 || !(level() instanceof ServerLevel server) || !offShore())
                return false;
            var breach = BreachState.get(server).breach(node);
            if (breach == null)
                return false;
            var landings = BreachCoasts.landings(server, breach);
            if (landings.isEmpty())
                return false;
            // The nearest landing it hasn't already failed to climb out at
            var open = landings.stream().filter(candidate -> !failedLandings.contains(BlockPos.asLong(candidate.x(), 0, candidate.z()))).toList();
            if (open.isEmpty())
            {
                failedLandings.clear();
                open = landings;
            }
            landing = CoastFinder.nearest(open, getX(), getZ());
            return true;
        }

        @Override
        public void start()
        {
            age = 0;
            repath = 0;
            best = Double.MAX_VALUE;
            stuck = 0;
        }

        @Override
        public boolean canContinueToUse()
        {
            return landing != null && age < 2400 && stuck < 200 && !arrived() && getTarget() == null && !wantsHome() && !isFull() && burstAge() < 0;
        }

        @Override
        public void stop()
        {
            // Held off a landing, by a bank too steep or a wall, it tries another next time
            if (landing != null && stuck >= 200)
                failedLandings.add(BlockPos.asLong(landing.x(), 0, landing.z()));
            landing = null;
            getNavigation().stop();
        }

        private boolean arrived()
        {
            double dx = landing.x() + 0.5 - getX(), dz = landing.z() + 0.5 - getZ();
            // Ashore, near enough: still in the water by a narrow spit's landing, it swims on until it climbs out
            return !offShore() && dx * dx + dz * dz < 100;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, an extra tick only turns or moves it
        {
            age++;
            double dx = landing.x() + 0.5 - getX(), dz = landing.z() + 0.5 - getZ();
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < best - 1)
            {
                best = distance;
                stuck = 0;
            }
            else
                stuck++;
            if (--repath > 0 || !(level() instanceof ServerLevel server))
                return;
            repath = 20;
            var at = new BlockPos(landing.x(), 0, landing.z());
            int y = server.isLoaded(at) ? server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ())
                    : (int) getY();
            if (!getNavigation().moveTo(landing.x() + 0.5, y, landing.z() + 0.5, GRAZE_SPEED))
                getMoveControl().setWantedPosition(landing.x() + 0.5, y, landing.z() + 0.5, GRAZE_SPEED);
        }
    }

    /**
     * Picks something edible near it within its tear's range, walks over and chews it away. Grass and moss it strips to coarse dirt, which grass
     * never spreads back onto, so the land it grazes stays barren.
     */
    private class GrazeGoal extends Goal
    {
        private @Nullable BlockPos spot;
        private int chewed;
        private int age;

        GrazeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (isFull() || getTarget() != null || burstAge() >= 0 || wantsHome() || random.nextInt(8) != 0)
                return false;
            spot = findSpot();
            return spot != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            return spot != null && age < 200 && getTarget() == null && !isFull() && massOf(level().getBlockState(spot)) > 0;
        }

        @Override
        public void start()
        {
            chewed = 0;
            age = 0;
            getNavigation().moveTo(spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, GRAZE_SPEED);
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
            double reach = 1.2 + getBbWidth() * 0.5;
            if (distanceToSqr(Vec3.atCenterOf(spot)) > reach * reach + 1)
            {
                if (getNavigation().isDone())
                    getNavigation().moveTo(spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, GRAZE_SPEED);
                return;
            }
            getNavigation().stop();
            entityData.set(DATA_CHEW, true);
            if (++chewed < CHEW_TICKS || !(level() instanceof ServerLevel server))
                return;

            // A ward set over the spot since it was picked keeps it whole
            if (FleshBlocks.warded(server, spot.getX(), spot.getY(), spot.getZ()))
            {
                spot = null;
                return;
            }
            var state = server.getBlockState(spot);
            float mass = massOf(state);
            // On ticks the goal runs without being asked whether to go on, what stood on the spot may have been swapped for something it can't eat
            if (mass <= 0 || state.hasBlockEntity())
            {
                spot = null;
                return;
            }
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), spot.getX() + 0.5, spot.getY() + 0.8, spot.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.05);
            if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK))
                server.setBlockAndUpdate(spot, Blocks.COARSE_DIRT.defaultBlockState());
            // A glebe is grazed down to a sprout, and grows back
            else if (GlebeContent.isCell(state))
                GlebeState.get(server).hew(server, spot);
            else
                server.destroyBlock(spot, false);
            eat(mass);
            spot = null;
        }

        private @Nullable BlockPos findSpot()
        {
            if (!(level() instanceof ServerLevel server))
                return null;
            var origin = blockPosition();
            for (int i = 0; i < GRAZE_TRIES; i++)
            {
                var pos = origin.offset(random.nextInt(GRAZE_REACH * 2 + 1) - GRAZE_REACH, random.nextInt(5) - 2, random.nextInt(GRAZE_REACH * 2 + 1) - GRAZE_REACH);
                if (!server.isLoaded(pos) || massOf(server.getBlockState(pos)) <= 0)
                    continue;
                // Nothing under water, which a gorger can't reach floating over it: the sea's plants are its lampreys'
                if (!server.getBlockState(pos).getFluidState().isEmpty() || !server.getFluidState(pos.above()).isEmpty())
                    continue;
                // Grass only where its top lies open, so it isn't chewing at the ground under a plant it could eat first
                if (server.getBlockState(pos).is(Blocks.GRASS_BLOCK) && !server.getBlockState(pos.above()).isAir())
                    continue;
                if (home != null && !home.closerThan(pos, range()))
                    continue;
                if (FleshBlocks.warded(server, pos.getX(), pos.getY(), pos.getZ()))
                    continue;
                return pos;
            }
            return null;
        }
    }

    /**
     * Gorgers sent out by one tear, near it.
     */
    static int countFrom(ServerLevel level, BlockPos core)
    {
        return level.getEntitiesOfClass(Gorger.class, new AABB(core).inflate(InvasionBalance.RAID_RANGE + 16), gorger -> core.equals(gorger.home())).size();
    }
}
