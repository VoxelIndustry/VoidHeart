package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Gallery's warden: a slender automaton on a copper mast, with windings on its shoulders and a lightning-rod staff. It drinks the arcs of the
 * colonnades unhurt, one charge from each up to three, shown by its lit coils, and spends one each time it plants its staff: a ring of current then runs
 * out along the floor ({@link ConductorRing}), striking and slowing whatever stands on it and overloading automatons. With no charge it fights with its
 * staff and walks to the nearest colonnade to drink.
 */
public class Conductor extends Automaton
{
    public static final ResourceKey<DamageType> RING_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "conductor_ring"));
    public static final float STAFF_DAMAGE = 14;
    /** Ticks it holds its staff planted once the ring has run out. */
    public static final int RECOVER_TICKS = 10;

    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(Conductor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLANT = SynchedEntityData.defineId(Conductor.class, EntityDataSerializers.INT);
    /** Where the ring left the staff, which it runs out from wherever the Conductor is pushed since. */
    private static final EntityDataAccessor<Vector3fc> DATA_RING_CENTRE = SynchedEntityData.defineId(Conductor.class, EntityDataSerializers.VECTOR3);

    private static final int    EXPERIENCE        = 90;
    private static final double SPEED             = 0.24;
    private static final double HEALTH            = 210;
    private static final double ARMOR             = 12;
    private static final double SIGHT_RANGE       = 32;
    /** How much further its staff reaches than a mob's arm of its size. */
    private static final double STAFF_REACH       = 0.9;
    private static final int    PLANT_COOLDOWN    = 60;
    /** Ticks after it notices a foe before it may first plant, so it is first seen humming, not striking. */
    private static final int    FIRST_PLANT_DELAY = 20;
    /** How far above or below it a foe may stand for it to plant: the ring only runs along its own floor. */
    private static final double PLANT_MAX_RISE    = 1.5;
    /** How far it turns toward its foe each tick of the tell, in degrees, so it faces them well before the staff comes down. */
    private static final float  PLANT_TURN        = 18;
    /** How far it looks for a colonnade to drink from. */
    private static final double DRINK_RANGE       = 24;
    private static final int    DRINK_SEARCH_EVERY = 40;
    /** How long an aisle it gave up reaching is passed over for another, before it tries that one again. */
    private static final int    FAILED_AISLE_TICKS = 1200;
    /** How long it waits in an aisle for an arc before looking for another. */
    private static final int    DRINK_GIVE_UP     = 600;
    private static final int    SWING_COOLDOWN    = 20;
    /** How close to the aisle's middle counts as standing in it. */
    private static final double AISLE_SLACK       = 0.6;
    /** The ring's dust and sparks run at about this many to a block of its rim. */
    private static final double SPARKS_PER_BLOCK  = 0.35;
    /** How high over the floor the ring is tested for walls between it and what it strikes. */
    private static final double RING_HEIGHT       = 0.3;

    private int plantCooldown = FIRST_PLANT_DELAY;

    public Conductor(EntityType<? extends Conductor> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, STAFF_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGE, 0);
        builder.define(DATA_PLANT, 0);
        builder.define(DATA_RING_CENTRE, new Vector3f());
    }

    /** How many arcs it holds, from 0 to {@link ConductorRing#MAX_CHARGE}. */
    public int charge()
    {
        return entityData.get(DATA_CHARGE);
    }

    public void setCharge(int charge)
    {
        entityData.set(DATA_CHARGE, Mth.clamp(charge, 0, ConductorRing.MAX_CHARGE));
    }

    /** Ticks into its plant, counting the tell, or 0 when it isn't planting. */
    public int plantTicks()
    {
        return entityData.get(DATA_PLANT);
    }

    /** Ticks since the ring left its staff, or 0 while none runs. */
    public int ringTicks()
    {
        int ring = plantTicks() - ConductorRing.TELL_TICKS;
        return ring > 0 && ring <= ConductorRing.RUN_TICKS ? ring : 0;
    }

    /** Where the ring running now left the staff, the middle it is drawn round and strikes from, or where it stands while none runs. */
    public Vec3 ringCentre()
    {
        if (ringTicks() <= 0)
            return position();
        var centre = entityData.get(DATA_RING_CENTRE);
        return new Vec3(centre.x(), centre.y(), centre.z());
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new PlantGoal());
        goalSelector.addGoal(2, new DrinkGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.CONDUCTOR;
    }

    @Override
    protected AABB getAttackBoundingBox(double horizontalExpansion)
    {
        return super.getAttackBoundingBox(horizontalExpansion + STAFF_REACH);
    }

    /**
     * While it plants its staff its whole body turns with its head toward its foe; otherwise its body would only come round to its head a while after it
     * stops, and the tell would be drawn side on.
     */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (plantTicks() > 0)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), PLANT_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            plantCooldown = Math.max(plantCooldown, FIRST_PLANT_DELAY);
        else if (plantCooldown > 0)
            plantCooldown--;
    }

    /**
     * Takes an arc that would have struck it into its mast, unhurt: called by the collars it stands between or near.
     */
    public void drink(ServerLevel level)
    {
        setCharge(ConductorRing.drink(charge()));
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.CONDUCTOR_DRINK, SoundSource.HOSTILE, 1.2F, 0.9F + 0.1F * charge());
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() * 0.85, getZ(), 18, 0.2, 0.4, 0.2, 0.2);
    }

    /** An arc never overloads it: it drinks it instead, and nothing else it meets overloads it either. */
    @Override
    public void overload(int ticks)
    {
    }

    /**
     * Plants its staff at once if it has a target, giving it a charge if it holds none, whatever the cooldown: for review.
     *
     * @return whether it will
     */
    public boolean plantNow()
    {
        if (getTarget() == null || plantTicks() > 0)
            return false;
        if (charge() == 0)
            setCharge(1);
        plantCooldown = 0;
        return true;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
            sparks();
    }

    /** Sparks rising round its feet through the tell, and along the ring's rim as it runs. */
    private void sparks()
    {
        int plant = plantTicks();
        if (plant > 0 && plant <= ConductorRing.TELL_TICKS)
        {
            for (int spark = 0; spark < 2; spark++)
            {
                double angle = random.nextDouble() * Mth.TWO_PI;
                double out = 0.5 + random.nextDouble() * 0.8;
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX() + Math.cos(angle) * out, getY() + 0.05, getZ() + Math.sin(angle) * out, 0, 0.12 + random.nextDouble() * 0.1, 0);
            }
        }
        int ring = ringTicks();
        if (ring > 0)
        {
            var centre = ringCentre();
            double radius = ConductorRing.radius(ring);
            int sparks = Math.max(2, (int) (Mth.TWO_PI * radius * SPARKS_PER_BLOCK));
            for (int spark = 0; spark < sparks; spark++)
            {
                double angle = random.nextDouble() * Mth.TWO_PI;
                level().addParticle(ParticleTypes.ELECTRIC_SPARK, centre.x + Math.cos(angle) * radius, centre.y + 0.1, centre.z + Math.sin(angle) * radius,
                        (random.nextDouble() - 0.5) * 0.1, random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.1);
            }
        }
    }

    private static boolean canBeStruck(LivingEntity entity)
    {
        return entity.isAlive() && !entity.isSpectator() && !(entity instanceof Player player && (player.isCreative() || player.getAbilities().flying));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("charge", charge());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setCharge(input.getIntOr("charge", 0));
    }

    private boolean swingAt(ServerLevel level, @Nullable LivingEntity target, int[] cooldown)
    {
        if (cooldown[0] > 0)
        {
            cooldown[0]--;
            return false;
        }
        if (target == null || !isWithinMeleeAttackRange(target) || !getSensing().hasLineOfSight(target))
            return false;
        swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        doHurtTarget(level, target);
        cooldown[0] = SWING_COOLDOWN;
        return true;
    }

    /**
     * It plants its staff: a tell of {@link ConductorRing#TELL_TICKS}, coils flaring and sparks rising round its feet, then a ring of current runs out
     * along its floor, and it holds the staff down until the ring has run and a moment more.
     */
    private final class PlantGoal extends Goal
    {
        private Vec3 centre = Vec3.ZERO;
        private final Set<Integer> struck = new HashSet<>();

        private PlantGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (plantCooldown > 0 || charge() == 0 || target == null || !target.isAlive() || !onGround() || isOverloaded())
                return false;
            double across = Math.hypot(target.getX() - getX(), target.getZ() - getZ());
            return across <= ConductorRing.REACH && Math.abs(target.getY() - getY()) <= PLANT_MAX_RISE && getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return plantTicks() > 0;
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
            struck.clear();
            entityData.set(DATA_PLANT, 1);
            playSound(VoidHeartSounds.CONDUCTOR_GATHER, 1.4F, 1);
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_PLANT, 0);
            plantCooldown = PLANT_COOLDOWN;
            struck.clear();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a plant already over must not start another past its cooldown
            if (plantTicks() == 0)
                return;
            getNavigation().stop();
            var target = getTarget();
            if (target != null && plantTicks() <= ConductorRing.TELL_TICKS)
            {
                getLookControl().setLookAt(target, 30, 30);
                float facing = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
                setYRot(Mth.approachDegrees(getYRot(), facing, PLANT_TURN));
            }
            var level = (ServerLevel) level();
            int ticks = plantTicks() + 1;
            if (ticks == ConductorRing.TELL_TICKS + 1)
            {
                centre = position();
                entityData.set(DATA_RING_CENTRE, new Vector3f((float) centre.x, (float) centre.y, (float) centre.z));
                setCharge(charge() - 1);
                playSound(VoidHeartSounds.CONDUCTOR_RING, 2, 1);
            }
            int ring = ticks - ConductorRing.TELL_TICKS;
            // Gone to ground through a Metal creature, the ring runs no farther
            if (ring >= 1 && ring <= ConductorRing.RUN_TICKS && run(level, ring))
                ticks = ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + 1;
            boolean done = ticks > ConductorRing.TELL_TICKS + ConductorRing.RUN_TICKS + RECOVER_TICKS;
            entityData.set(DATA_PLANT, done ? 0 : ticks);
        }

        /**
         * @return whether a Metal creature it reached took the whole ring to ground, ending it
         */
        private boolean run(ServerLevel level, int ring)
        {
            double reach = ConductorRing.radius(ring) + 2;
            var around = new AABB(centre.x - reach, centre.y - 1, centre.z - reach, centre.x + reach, centre.y + 2, centre.z + reach);
            var reached = new ArrayList<LivingEntity>();
            for (var creature : level.getEntitiesOfClass(LivingEntity.class, around, Conductor::canBeStruck))
            {
                if (creature == Conductor.this || struck.contains(creature.getId()))
                    continue;
                double across = Math.hypot(creature.getX() - centre.x, creature.getZ() - centre.z);
                double wasAcross = Math.hypot(creature.xo - centre.x, creature.zo - centre.z);
                if (!ConductorRing.reaches(ring, across, wasAcross, creature.getBbWidth() / 2) || !ConductorRing.onFloor(creature.onGround(), creature.getY(), centre.y)
                    || !clearAlongFloor(level, creature))
                    continue;
                reached.add(creature);
            }
            var rod = reached.stream().filter(Abomination::isLightningRod).min(Comparator.comparingDouble(creature -> creature.distanceToSqr(centre)));
            if (rod.isPresent())
            {
                var body = (Abomination) rod.get();
                body.hurtServer(level, damageSources().source(RING_DAMAGE, Conductor.this), ConductorRing.DAMAGE);
                body.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ConductorRing.SLOW_TICKS, ConductorRing.SLOW_AMPLIFIER), Conductor.this);
                body.stun(AbominationBalance.STUN_TICKS);
                level.playSound(null, body.getX(), body.getY(), body.getZ(), VoidHeartSounds.ARC_COLLAR_STRIKE, SoundSource.HOSTILE, 1, 0.8F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getY(0.3), body.getZ(), 20, body.getBbWidth() * 0.5,
                        body.getBbHeight() * 0.3, body.getBbWidth() * 0.5, 0.15);
                return true;
            }
            for (var creature : reached)
            {
                struck.add(creature.getId());
                creature.hurtServer(level, damageSources().source(RING_DAMAGE, Conductor.this), ConductorRing.DAMAGE);
                creature.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ConductorRing.SLOW_TICKS, ConductorRing.SLOW_AMPLIFIER), Conductor.this);
                if (creature instanceof Automaton automaton)
                    automaton.overload(ArcCycle.OVERLOAD_TICKS);
                level.playSound(null, creature.getX(), creature.getY(), creature.getZ(), VoidHeartSounds.ARC_COLLAR_STRIKE, SoundSource.HOSTILE, 0.9F, 1.1F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, creature.getX(), creature.getY(0.3), creature.getZ(), 12, creature.getBbWidth() * 0.5,
                        creature.getBbHeight() * 0.3, creature.getBbWidth() * 0.5, 0.15);
            }
            return false;
        }

        /** Whether the ring reaches it along the floor: walls and columns between them shelter it. */
        private boolean clearAlongFloor(ServerLevel level, LivingEntity creature)
        {
            var from = new Vec3(centre.x, centre.y + RING_HEIGHT, centre.z);
            var to = new Vec3(creature.getX(), centre.y + RING_HEIGHT, creature.getZ());
            return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Conductor.this)).getType() == HitResult.Type.MISS;
        }
    }

    /**
     * With no charge, or none to spend and no foe, it walks to the nearest colonnade and waits in its aisle for the arc, swinging its staff at whatever
     * comes within reach.
     */
    private final class DrinkGoal extends Goal
    {
        private @Nullable Vec3 aisle;
        private @Nullable BlockPos lead;
        /** Aisles it gave up reaching, and until when it passes them over. */
        private final java.util.Map<BlockPos, Long> failed = new java.util.HashMap<>();
        private int searchIn;
        private int waited;
        private int chargeAtStart;
        private final int[] swing = { 0 };

        private DrinkGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (charge() >= ConductorRing.MAX_CHARGE || (charge() > 0 && getTarget() != null) || isOverloaded())
                return false;
            if (searchIn > 0)
            {
                searchIn--;
                return false;
            }
            searchIn = DRINK_SEARCH_EVERY;
            var found = nearestAisle((ServerLevel) level());
            if (found == null)
                return false;
            lead = found;
            var tile = (ArcCollarTile) level().getBlockEntity(found);
            var box = ArcCycle.aisle(found.getX(), found.getY(), found.getZ(), ArcCollarTile.alongX(tile.getBlockState()));
            aisle = new Vec3(box.getCenter().x, box.minY, box.getCenter().z);
            return true;
        }

        @Override
        public boolean canContinueToUse()
        {
            if (aisle == null || lead == null || waited > DRINK_GIVE_UP || !(level().getBlockEntity(lead) instanceof ArcCollarTile) || isOverloaded())
                return false;
            if (charge() >= ConductorRing.MAX_CHARGE)
                return false;
            // Once it has drunk, a foe draws it back into the fight
            return charge() == chargeAtStart || getTarget() == null;
        }

        @Override
        public void start()
        {
            waited = 0;
            chargeAtStart = charge();
            getNavigation().moveTo(aisle.x, aisle.y, aisle.z, 1);
        }

        @Override
        public void stop()
        {
            // Walled off, or out of its way: it tries another aisle for a while, and this one again once something may have moved
            if (lead != null && waited > DRINK_GIVE_UP)
                failed.put(lead, level().getGameTime() + FAILED_AISLE_TICKS);
            aisle = null;
            lead = null;
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, an extra tick only turns or moves it
        {
            waited++;
            if (charge() != chargeAtStart)
            {
                chargeAtStart = charge();
                waited = 0;
            }
            var target = getTarget();
            if (target != null)
                getLookControl().setLookAt(target, 30, 30);
            swingAt((ServerLevel) level(), target, swing);
            double off = Math.hypot(aisle.x - getX(), aisle.z - getZ());
            if (off <= AISLE_SLACK)
                getNavigation().stop();
            else if (getNavigation().isDone() || waited % 20 == 0)
                getNavigation().moveTo(aisle.x, aisle.y, aisle.z, 1);
        }

        /** The leading collar of the nearest whole pair whose aisle lies within reach. */
        private @Nullable BlockPos nearestAisle(ServerLevel level)
        {
            long now = level.getGameTime();
            failed.values().removeIf(until -> until <= now);
            BlockPos best = null;
            double bestDistance = DRINK_RANGE * DRINK_RANGE;
            int chunks = SectionPos.blockToSectionCoord(DRINK_RANGE) + 1;
            int chunkX = SectionPos.blockToSectionCoord(getBlockX());
            int chunkZ = SectionPos.blockToSectionCoord(getBlockZ());
            for (int dz = -chunks; dz <= chunks; dz++)
            {
                for (int dx = -chunks; dx <= chunks; dx++)
                {
                    var chunk = level.getChunkSource().getChunkNow(chunkX + dx, chunkZ + dz);
                    if (chunk == null)
                        continue;
                    for (var tile : chunk.getBlockEntities().values())
                    {
                        if (!(tile instanceof ArcCollarTile collar))
                            continue;
                        var pos = collar.getBlockPos();
                        boolean alongX = ArcCollarTile.alongX(collar.getBlockState());
                        if (failed.containsKey(pos) || !ArcCollarTile.intact(level, pos, alongX))
                            continue;
                        var middle = ArcCycle.aisle(pos.getX(), pos.getY(), pos.getZ(), alongX).getCenter();
                        double distance = middle.distanceToSqr(position());
                        if (distance < bestDistance && Math.abs(middle.y - getY()) < 3)
                        {
                            bestDistance = distance;
                            best = pos;
                        }
                    }
                }
            }
            return best;
        }
    }
}
