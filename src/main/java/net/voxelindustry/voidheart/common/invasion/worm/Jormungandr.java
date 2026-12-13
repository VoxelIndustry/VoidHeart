package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.invasion.worm.JormungandrBalance.*;

/**
 * A breach's worm: thirty blocks of flesh that never strikes, but eats. A land worm slithers over the ground, its head swinging side to side and its
 * body following where it went; a sea worm swims just under the surface, its back and fin heaving out of it. It roams its breach's reach and goes for
 * whoever it may eat, swimmers and boats at sea, walkers on land: it gathers itself under them or rears over them, then strikes, and whoever its maw
 * closes on is swallowed into its belly, where its heart beats. Its body is a chain of {@link WormSegment}s, each passing the blows it takes to this
 * head, so the whole length can be struck; struck, it may spray its blood ({@link WormBlood}).
 */
public class Jormungandr extends Monster implements PartyBoss
{
    public enum Phase
    {
        ROAM, CHASE, GATHER, STRIKE, SPENT;

        static final Phase[] VALUES = values();
    }

    private static final EntityDataAccessor<Boolean> DATA_SEA   = SynchedEntityData.defineId(Jormungandr.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte>    DATA_PHASE = SynchedEntityData.defineId(Jormungandr.class, EntityDataSerializers.BYTE);

    private static final int SEEN_TICKS  = 100;
    private static final int CHECK_TICKS = 20;
    private static final int SHOVE_TICKS = 4;
    private static final double SHOVE    = 0.35;
    // Past this far out of its range it turns home, whatever it chases
    private static final double LEASH_MARGIN = 16;
    private static final double CLIMB_RATE   = 0.3;

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final FightParty      party     = new FightParty();
    private final WormSpine       spine     = new WormSpine();
    private final List<WormSegment> segments = new ArrayList<>();

    private @Nullable BlockPos home;
    private long  node;
    private long  instance = Breach.ANY_BREAK;
    private int   belly    = -1;
    private float course;
    private int   phaseTicks;
    private @Nullable Vec3 strikeAt;
    // Whether this strike has already burst up through the raft over it
    private boolean toreRaft;
    private int   sprayRest;
    private int   wander;
    // The heading it wanders toward, turned to at its turn rate; NaN when it isn't wandering, so it never turns back to a stale one
    private float wanderYaw = Float.NaN;
    // Whom a review set it on, creative or not
    private java.util.@Nullable UUID forcedPrey;

    /** Client only: when it last changed phase, by its own tick count. */
    public int phaseChangedTick = -100;

    public Jormungandr(EntityType<? extends Jormungandr> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 80;
        bossEvent.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, HUNT_RANGE)
                .add(Attributes.MOVEMENT_SPEED, CRUISE_SPEED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SEA, false);
        builder.define(DATA_PHASE, (byte) Phase.ROAM.ordinal());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key) && level().isClientSide())
            phaseChangedTick = tickCount;
    }

    /**
     * Ties it to the breach that sent it out and the belly it swallows into.
     */
    void bindTo(Breach breach, boolean sea, int belly)
    {
        home = breach.core().immutable();
        node = breach.node();
        instance = breach.instance();
        this.belly = belly;
        entityData.set(DATA_SEA, sea);
    }

    /** Lays its body behind it straight down into the ground or the sea, so it comes up out of it as it goes. */
    void layRising()
    {
        var below = new ArrayList<double[]>();
        double centre = getY() + HEAD_GIRTH / 2;
        for (double back = 0; back <= LENGTH + 4; back += 1)
            below.add(new double[] { getX(), centre - back, getZ() });
        spine.lay(below);
        course = getYRot();
    }

    public boolean isSea()
    {
        return entityData.get(DATA_SEA);
    }

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    private void setPhase(Phase phase)
    {
        if (phase() != phase)
            entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    public int belly()
    {
        return belly;
    }

    public long instance()
    {
        return instance;
    }

    public @Nullable BlockPos home()
    {
        return home;
    }

    WormSpine spine()
    {
        return spine;
    }

    @Override
    public FightParty fightParty()
    {
        return party;
    }

    @Override
    public double healthPerMate()
    {
        return HEALTH_PER_MATE;
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return true;
    }

    @Override
    public boolean isAffectedByFluids()
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (spine.isEmpty())
            spine.layStraight(getX(), getY() + HEAD_GIRTH / 2, getZ(), getYRot());
        if (tickCount % CHECK_TICKS == 0 && checkLinks(level))
            return;
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        if (sprayRest > 0)
            sprayRest--;

        steer(level);
        holdSegments(level);
        if (tickCount % SHOVE_TICKS == 0)
            shove(level);
        if (tickCount % SEEN_TICKS == 0 && belly >= 0)
            BellyState.get(level.getServer()).seen(belly, GlobalPos.of(level.dimension(), blockPosition()));
        if (tickCount % 20 == 0)
            updateBossBar(level);
    }

    /**
     * Its breach closing kills it, as it withers its nexuses; and its heart broken from inside kills it too.
     *
     * @return whether it died
     */
    private boolean checkLinks(ServerLevel level)
    {
        if (belly >= 0)
        {
            var state = BellyState.get(level.getServer());
            var entry = state.get(belly);
            if (entry != null && entry.heartBroken())
            {
                hurtServer(level, damageSources().genericKill(), Float.MAX_VALUE);
                return true;
            }
        }
        if (instance != Breach.ANY_BREAK && level.dimension() == Level.OVERWORLD && !Breach.holds(BreachState.get(level).breach(node), instance))
        {
            hurtServer(level, damageSources().genericKill(), Float.MAX_VALUE);
            return true;
        }
        return false;
    }

    // ---- Moving ----

    private void steer(ServerLevel level)
    {
        phaseTicks++;
        var target = getTarget();
        if (target != null && !mayEat(level, target))
            setTarget(target = null);
        if (target == null && (phase() == Phase.CHASE || phase() == Phase.GATHER))
            setPhase(Phase.ROAM);
        if (target == null && phase() == Phase.ROAM && tickCount % 10 == 0)
        {
            target = pickPrey(level);
            setTarget(target);
            if (target != null)
                setPhase(Phase.CHASE);
        }

        var centre = centre();
        double speed = CRUISE_SPEED;
        double wantY;
        float wantYaw = course;
        boolean turnFree = false;
        switch (phase())
        {
            case ROAM ->
            {
                wantYaw = roamCourse(level, centre);
                wantY = cruiseY(level, centre.x, centre.z);
            }
            case CHASE ->
            {
                speed = CHASE_SPEED;
                wantYaw = yawTo(centre, target.position());
                wantY = cruiseY(level, centre.x, centre.z);
                if (Math.hypot(target.getX() - centre.x, target.getZ() - centre.z) < LUNGE_REACH)
                    setPhase(Phase.GATHER);
            }
            case GATHER ->
            {
                if (isSea())
                {
                    // Down under its prey, bubbles rising round them as it goes
                    var under = new Vec3(target.getX(), Math.max(floorY(level, target.getX(), target.getZ()) + BODY_GIRTH, target.getY() - SOUND_DEPTH), target.getZ());
                    double flat = Math.hypot(under.x - centre.x, under.z - centre.z);
                    speed = Math.min(CHASE_SPEED, flat);
                    wantYaw = flat > 0.5 ? yawTo(centre, under) : course;
                    wantY = under.y;
                    if (phaseTicks % 4 == 0)
                        bubbleRing(level, target);
                }
                else
                {
                    // Rearing over its prey, its maw open
                    speed = CRUISE_SPEED * 0.3;
                    wantYaw = yawTo(centre, target.position());
                    wantY = groundY(level, centre.x, centre.z) + REAR_HEIGHT;
                    turnFree = true;
                }
                if (phaseTicks >= WIND_UP_TICKS)
                {
                    toreRaft = false;
                    strikeAt = isSea() ? new Vec3(target.getX(), seaTop(level, target.getX(), target.getZ()) + 2.5, target.getZ())
                                       : target.position().add(target.position().subtract(centre).multiply(1, 0, 1).normalize().scale(2));
                    setPhase(Phase.STRIKE);
                    level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3, 0.45F);
                }
            }
            case STRIKE ->
            {
                strike(level, centre);
                return;
            }
            default ->
            {
                // Spent, or sated: it drifts slowly on as its body settles
                speed = CRUISE_SPEED * 0.5;
                wantYaw = roamCourse(level, centre);
                wantY = cruiseY(level, centre.x, centre.z);
                if (phaseTicks >= SPENT_TICKS)
                    setPhase(target != null ? Phase.CHASE : Phase.ROAM);
            }
        }

        // Out of its range it turns home, and never onto ground it can't go
        if (home != null && horizontal(centre, Vec3.atCenterOf(home)) > ROAM_RANGE + LEASH_MARGIN)
        {
            wantYaw = yawTo(centre, Vec3.atCenterOf(home));
            wanderYaw = Float.NaN;
        }
        if (phase() != Phase.ROAM)
            wanderYaw = Float.NaN;
        course = turnFree ? wantYaw : approachAngle(course, wantYaw, TURN_RATE * (phase() == Phase.CHASE ? 1.4F : 1));
        float heading = course + swing();
        double rad = Math.toRadians(heading);
        double nx = centre.x - Math.sin(rad) * speed, nz = centre.z + Math.cos(rad) * speed;
        if (!mayGo(level, nx, nz))
        {
            // Blocked: it turns about where it is
            course = approachAngle(course, course + 90, TURN_RATE * 2);
            wanderYaw = Float.NaN;
            nx = centre.x;
            nz = centre.z;
        }
        double ny = centre.y + Mth.clamp(wantY - centre.y, -CLIMB_RATE, CLIMB_RATE);
        moveHeadTo(nx, ny, nz, heading);
    }

    private void strike(ServerLevel level, Vec3 centre)
    {
        if (strikeAt == null)
        {
            setPhase(Phase.SPENT);
            return;
        }
        var toward = strikeAt.subtract(centre);
        double length = toward.length();
        Vec3 next = length <= STRIKE_SPEED ? strikeAt : centre.add(toward.scale(STRIKE_SPEED / length));
        float heading = length > 1e-3 && Math.hypot(toward.x, toward.z) > 0.2 ? (float) yawTo(centre, strikeAt) : course;
        course = heading;
        wanderYaw = Float.NaN;
        moveHeadTo(next.x, next.y, next.z, heading);
        // Rising under the raft, it bursts up through it, leaving a hole of open water
        if (isSea() && !toreRaft && next.y + HEAD_GIRTH / 2 >= seaTop(level, next.x, next.z) - 1)
        {
            toreRaft = true;
            tearRaft(level, next.x, next.z);
        }
        if (swallowInMaw(level))
        {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_BURP, SoundSource.HOSTILE, 3, 0.3F);
            setTarget(null);
            forcedPrey = null;
            setPhase(Phase.SPENT);
            phaseTicks = -SPENT_TICKS;
            return;
        }
        if (phaseTicks >= STRIKE_TICKS || length <= STRIKE_SPEED)
        {
            level.playSound(null, getX(), getY(), getZ(), isSea() ? SoundEvents.GENERIC_SPLASH : SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 2.5F, 0.5F);
            if (isSea())
                level.sendParticles(ParticleTypes.SPLASH, getX(), seaTop(level, getX(), getZ()), getZ(), 60, 2, 0.3, 2, 0.2);
            setPhase(Phase.SPENT);
        }
    }

    /**
     * Bursts a hole through the raft over the water round a column, as wide as its head: the raft gives way to the water under it, and whatever grew
     * on it goes with it. Nothing else of the breach's, its ribs, tether or core, gives.
     */
    private void tearRaft(ServerLevel level, double x, double z)
    {
        int reach = Mth.ceil(RAFT_TEAR_RADIUS);
        int cx = Mth.floor(x), cz = Mth.floor(z);
        int torn = 0;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++)
            {
                double ox = cx + dx + 0.5 - x, oz = cz + dz + 0.5 - z;
                if (ox * ox + oz * oz > RAFT_TEAR_RADIUS * RAFT_TEAR_RADIUS)
                    continue;
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, cx + dx, cz + dz) - 1;
                for (int y = top; y > top - 4; y--)
                {
                    cursor.set(cx + dx, y, cz + dz);
                    var state = level.getBlockState(cursor);
                    if (state.is(InvasionContent.BREACH_BLOAT))
                    {
                        if (!level.getBlockState(cursor.below()).getFluidState().is(FluidTags.WATER))
                            break;
                        level.setBlock(cursor, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
                        torn++;
                        break;
                    }
                    // What grew on the raft goes with it
                    if (grewOnRaft(state))
                    {
                        level.setBlock(cursor, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        continue;
                    }
                    if (!state.isAir())
                        break;
                }
            }
        if (torn <= 0)
            return;
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_BLOAT.defaultBlockState());
        double surface = seaTop(level, x, z);
        level.sendParticles(particle, x, surface, z, 120, RAFT_TEAR_RADIUS * 0.6, 0.4, RAFT_TEAR_RADIUS * 0.6, 0.3);
        level.sendParticles(ParticleTypes.SPLASH, x, surface, z, 80, RAFT_TEAR_RADIUS * 0.6, 0.3, RAFT_TEAR_RADIUS * 0.6, 0.2);
        level.playSound(null, x, surface, z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 3, 0.4F);
    }

    /** How far its head swings off its course: side to side on land, a little at sea. */
    private float swing()
    {
        if (phase() == Phase.STRIKE || phase() == Phase.GATHER)
            return 0;
        float amplitude = isSea() ? SLITHER_SWING * 0.3F : SLITHER_SWING;
        return amplitude * Mth.sin((float) (tickCount * Math.PI * 2 / SLITHER_TICKS));
    }

    private float roamCourse(ServerLevel level, Vec3 centre)
    {
        if (home == null)
            return course;
        double away = horizontal(centre, Vec3.atCenterOf(home));
        if (away > ROAM_RANGE * 0.75)
        {
            wanderYaw = Float.NaN;
            return (float) yawTo(centre, Vec3.atCenterOf(home));
        }
        // A new wander is a heading to turn toward at its turn rate, never a snap of the course itself
        if (--wander <= 0)
        {
            wander = 80 + random.nextInt(120);
            wanderYaw = course + (random.nextFloat() - 0.5F) * 120;
        }
        return Float.isNaN(wanderYaw) ? course : wanderYaw;
    }

    private double cruiseY(ServerLevel level, double x, double z)
    {
        if (isSea())
        {
            double heave = SWIM_HEAVE * Math.sin(tickCount * Math.PI * 2 / SWIM_TICKS);
            double y = seaTop(level, x, z) - SWIM_DEPTH + heave;
            return Math.max(y, floorY(level, x, z) + BODY_GIRTH / 2);
        }
        return groundY(level, x, z) + HEAD_GIRTH / 2 - 0.7;
    }

    private void moveHeadTo(double x, double centreY, double z, float heading)
    {
        double dy = centreY - (getY() + HEAD_GIRTH / 2);
        double flat = Math.hypot(x - getX(), z - getZ());
        setPos(x, centreY - HEAD_GIRTH / 2, z);
        setYRot(heading);
        setYHeadRot(heading);
        setYBodyRot(heading);
        if (flat + Math.abs(dy) > 1e-4)
            setXRot((float) Math.toDegrees(-Math.atan2(dy, Math.max(flat, 1e-4))) * 0.7F);
        spine.advance(x, centreY, z);
    }

    private Vec3 centre()
    {
        return new Vec3(getX(), getY() + HEAD_GIRTH / 2, getZ());
    }

    private boolean mayGo(ServerLevel level, double x, double z)
    {
        var pos = BlockPos.containing(x, getY(), z);
        if (!level.isLoaded(pos))
            return false;
        if (isSea())
            return seaDepth(level, x, z) >= 3;
        // On land it keeps out of deep water
        return seaDepth(level, x, z) < 3;
    }

    // ---- The ground and the sea under it ----

    /** @return the top of the ground it slithers on: the first block over what stops motion, leaves aside */
    static double groundY(ServerLevel level, double x, double z)
    {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    /** @return the height of the sea's surface at a column, under any raft laid over it, or its ground where there is no water */
    static double seaTop(ServerLevel level, double x, double z)
    {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
        var cursor = new BlockPos.MutableBlockPos(bx, top, bz);
        for (int y = top; y > top - 4; y--)
        {
            cursor.setY(y);
            var state = level.getBlockState(cursor);
            if (state.getFluidState().is(FluidTags.WATER))
                return y + 1;
            if (!state.isAir() && !state.is(InvasionContent.BREACH_BLOAT) && !grewOnRaft(state))
                break;
        }
        return top + 1;
    }

    /**
     * @return the first y over the sea floor at a column, followed down the water from its surface, as a heightmap would take the raft laid over the
     * water for the floor; its ground where there is no water
     */
    static double floorY(ServerLevel level, double x, double z)
    {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        int surface = (int) seaTop(level, x, z);
        var cursor = new BlockPos.MutableBlockPos(bx, surface - 1, bz);
        if (!level.getBlockState(cursor).getFluidState().is(FluidTags.WATER))
            return level.getHeight(Heightmap.Types.OCEAN_FLOOR, bx, bz);
        while (cursor.getY() > level.getMinY() && level.getBlockState(cursor).getFluidState().is(FluidTags.WATER))
            cursor.move(0, -1, 0);
        return cursor.getY() + 1;
    }

    /** @return how deep the water is at a column, 0 on dry land */
    static double seaDepth(ServerLevel level, double x, double z)
    {
        return Math.max(0, seaTop(level, x, z) - floorY(level, x, z));
    }

    // ---- Prey ----

    /** Sets it on a player at once, for review, whatever they stand in. */
    public void hunt(ServerPlayer player)
    {
        forcedPrey = player.getUUID();
        setTarget(player);
        setPhase(Phase.CHASE);
    }

    /** @return whether it may go after someone: at sea a swimmer, someone in a boat or someone on its breach's raft, on land someone on the ground */
    boolean mayEat(ServerLevel level, LivingEntity target)
    {
        if (target instanceof ServerPlayer player && player.getUUID().equals(forcedPrey))
            return player.isAlive() && player.level() == level;
        if (!(target instanceof ServerPlayer player) || !player.isAlive() || player.isCreative() || player.isSpectator())
            return false;
        if (player.level() != level || player.distanceToSqr(this) > (double) HUNT_RANGE * HUNT_RANGE * 1.5)
            return false;
        if (home != null && horizontal(player.position(), Vec3.atCenterOf(home)) > ROAM_RANGE + LEASH_MARGIN)
            return false;
        boolean boat = player.getVehicle() instanceof AbstractBoat;
        if (isSea())
            return (boat || player.isInWater() || onRaft(level, player)) && seaDepth(level, player.getX(), player.getZ()) >= 3;
        if (boat || player.isPassenger())
            return false;
        return seaDepth(level, player.getX(), player.getZ()) < 2 && player.getY() - groundY(level, player.getX(), player.getZ()) < 4;
    }

    /** @return whether a player stands on raft over the water, or jumps just over it */
    static boolean onRaft(ServerLevel level, LivingEntity player)
    {
        var feet = player.blockPosition();
        for (int down = 1; down <= 2; down++)
        {
            var state = level.getBlockState(feet.below(down));
            if (state.is(InvasionContent.BREACH_BLOAT))
                return true;
            if (!state.isAir() && !grewOnRaft(state))
                return false;
        }
        return false;
    }

    /** @return whether a block is what grows on the raft, its veins and the pustules they bud, which give way with it */
    static boolean grewOnRaft(BlockState state)
    {
        return state.is(InvasionContent.BREACH_VEIN) || state.is(InvasionContent.BREACH_PUSTULE);
    }

    private @Nullable LivingEntity pickPrey(ServerLevel level)
    {
        var candidates = new ArrayList<ServerPlayer>();
        for (var player : level.players())
            if (player.distanceToSqr(this) <= (double) HUNT_RANGE * HUNT_RANGE && mayEat(level, player))
                candidates.add(player);
        candidates.sort(Comparator.comparingDouble(p -> p.distanceToSqr(this)));
        return FightParties.target(this, candidates);
    }

    /** @return the maw's middle: in front of its head, or over it as it rises out of the sea */
    public Vec3 maw()
    {
        var centre = centre();
        if (isSea() && phase() == Phase.STRIKE)
            return centre.add(0, HEAD_GIRTH / 2, 0);
        double rad = Math.toRadians(getYRot());
        return centre.add(-Math.sin(rad) * HEAD_GIRTH * 0.6, 0, Math.cos(rad) * HEAD_GIRTH * 0.6);
    }

    /** @return whether it swallowed anyone */
    private boolean swallowInMaw(ServerLevel level)
    {
        if (belly < 0)
            return false;
        var maw = maw();
        var box = new AABB(maw, maw).inflate(MAW_RADIUS, MAW_RADIUS + 0.5, MAW_RADIUS);
        boolean swallowed = false;
        for (var player : level.getEntitiesOfClass(ServerPlayer.class, box, p -> p.isAlive() && !p.isSpectator() && (!p.isCreative() || p.getUUID().equals(forcedPrey))))
        {
            if (!player.isAlive() || player.level() != level)
                continue;
            swallowed |= swallow(level, player);
        }
        return swallowed;
    }

    /**
     * Swallows a player whole into its belly, with their boat and whoever else rides it.
     *
     * @return whether they went in
     */
    public boolean swallow(ServerLevel level, ServerPlayer player)
    {
        if (belly < 0)
            return false;
        if (player.getVehicle() instanceof AbstractBoat boat)
            return Bellies.swallowBoat(level.getServer(), belly, boat);
        return Bellies.swallow(level.getServer(), belly, player);
    }

    private void bubbleRing(ServerLevel level, LivingEntity target)
    {
        double surface = seaTop(level, target.getX(), target.getZ());
        for (int i = 0; i < 12; i++)
        {
            double angle = Math.PI * 2 * i / 12 + phaseTicks * 0.2;
            double radius = 2 + 0.6 * Math.sin(phaseTicks * 0.3);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, target.getX() + Math.cos(angle) * radius, surface - 0.5, target.getZ() + Math.sin(angle) * radius, 2, 0.1, 0.2, 0.1, 0.05);
            level.sendParticles(ParticleTypes.BUBBLE_POP, target.getX() + Math.cos(angle) * radius, surface, target.getZ() + Math.sin(angle) * radius, 1, 0.1, 0, 0.1, 0.02);
        }
        if (phaseTicks % 12 == 0)
            level.playSound(null, target.getX(), surface, target.getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, 1.5F, 0.6F);
    }

    // ---- Its body ----

    /** Keeps its segments where its spine lies, making them again where they are missing, as after it loads. */
    private void holdSegments(ServerLevel level)
    {
        segments.removeIf(segment -> segment.isRemoved());
        if (segments.size() < SEGMENTS)
        {
            for (var segment : segments)
                segment.discard();
            segments.clear();
            for (int i = 0; i < SEGMENTS; i++)
            {
                var segment = new WormSegment(WormContent.SEGMENT, level);
                segment.hold(this, i);
                place(segment, i);
                level.addFreshEntity(segment);
                segments.add(segment);
            }
            return;
        }
        for (int i = 0; i < segments.size(); i++)
            place(segments.get(i), i);
    }

    private void place(WormSegment segment, int index)
    {
        double[] pose = spine.at(WormSpine.backOf(index));
        float girth = girth(index);
        segment.snapToPose(pose[0], pose[1] - girth / 2, pose[2], (float) pose[3], (float) pose[4]);
    }

    public List<WormSegment> segments()
    {
        return segments;
    }

    /** Its body shoves aside what it brushes, harming nothing. */
    private void shove(ServerLevel level)
    {
        var parts = new ArrayList<Entity>(segments);
        parts.add(this);
        for (var part : parts)
        {
            for (var other : level.getEntities(part, part.getBoundingBox().inflate(0.2), e -> e instanceof LivingEntity && !(e instanceof Jormungandr) && e.isPushable()))
            {
                var away = other.position().subtract(part.position()).multiply(1, 0, 1);
                if (away.lengthSqr() < 1e-4)
                    away = new Vec3(1, 0, 0);
                other.push(away.normalize().scale(SHOVE).add(0, 0.1, 0));
                other.needsSync = true;
            }
        }
    }

    // ---- Harm ----

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return hurtFrom(level, source, damage, null);
    }

    /**
     * A blow on it, on its head or on one of its segments.
     *
     * @param where the struck segment's middle, or null for its head
     */
    boolean hurtFrom(ServerLevel level, DamageSource source, float damage, @Nullable Vec3 where)
    {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.CRAMMING))
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && sprayRest <= 0 && source.getEntity() != null && !source.is(DamageTypes.GENERIC_KILL) && random.nextFloat() < SPRAY_CHANCE)
        {
            sprayRest = SPRAY_REST;
            var from = where != null ? where : centre();
            WormBlood.spray(level, this, from, source.getEntity().position());
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (!(level() instanceof ServerLevel level))
            return;
        bossEvent.removeAllPlayers();
        if (belly >= 0)
            BellyState.get(level.getServer()).fought(belly, party.participants());
        WormEnds.wormDied(level, this);
        for (var segment : segments)
            segment.discard();
        segments.clear();
    }

    /** It is laid as its cadaver at once, without the usual fall. */
    @Override
    protected void tickDeath()
    {
        if (!level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        // Where it lies unloaded, so its breach looks for it there and doesn't take it for lost
        if (belly >= 0 && level() instanceof ServerLevel level && (reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER))
            BellyState.get(level.getServer()).seen(belly, GlobalPos.of(level.dimension(), blockPosition()));
        super.remove(reason);
        if (reason.shouldDestroy() || reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER)
        {
            for (var segment : segments)
                segment.discard();
            segments.clear();
        }
    }

    private void updateBossBar(ServerLevel level)
    {
        boolean show = getTarget() != null || party.size() > 0 && !party.quietAt(level.getGameTime());
        bossEvent.setVisible(show);
        for (var player : level.players())
        {
            boolean near = player.distanceToSqr(this) < 64 * 64;
            if (near)
                bossEvent.addPlayer(player);
            else
                bossEvent.removePlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    // ---- Saving ----

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (home != null)
            output.putLong("Home", home.asLong());
        output.putLong("Node", node);
        output.putLong("Instance", instance);
        output.putInt("Belly", belly);
        output.putBoolean("Sea", isSea());
        output.putFloat("Course", course);
        var party = this.party;
        output.store("Party", FightParty.CODEC, party);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.getLong("Home").map(BlockPos::of).orElse(null);
        node = input.getLongOr("Node", 0);
        instance = input.getLongOr("Instance", Breach.ANY_BREAK);
        belly = input.getIntOr("Belly", -1);
        entityData.set(DATA_SEA, input.getBooleanOr("Sea", false));
        course = input.getFloatOr("Course", getYRot());
        input.read("Party", FightParty.CODEC).ifPresent(party::copyFrom);
        // It lies where it was, its body laid behind it again
        spine.layStraight(getX(), getY() + HEAD_GIRTH / 2, getZ(), getYRot());
    }

    // ---- Angles ----

    private static double horizontal(Vec3 a, Vec3 b)
    {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static float yawTo(Vec3 from, Vec3 to)
    {
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }

    private static float approachAngle(float from, float to, float step)
    {
        float delta = Mth.wrapDegrees(to - from);
        return from + Mth.clamp(delta, -step, step);
    }

    /** Spawns a breach's worm out of its throat at sea, or out of the ground beside its tear on land. */
    static @Nullable Jormungandr emerge(ServerLevel level, Breach breach, boolean sea, double x, double y, double z, float yaw)
    {
        var worm = WormContent.JORMUNGANDR.create(level, EntitySpawnReason.EVENT);
        if (worm == null)
            return null;
        worm.snapTo(x, y - HEAD_GIRTH / 2, z, yaw, -60);
        int belly = BellyState.get(level.getServer()).add(worm.getUUID(), breach.node(), breach.instance(), sea, GlobalPos.of(level.dimension(), BlockPos.containing(x, y, z)));
        if (belly < 0)
            return null;
        worm.bindTo(breach, sea, belly);
        worm.layRising();
        worm.finalizeSpawn(level, level.getCurrentDifficultyAt(worm.blockPosition()), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(worm);
        var particle = new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState());
        level.sendParticles(particle, x, y, z, 80, 1.5, 0.8, 1.5, 0.2);
        if (sea)
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, y, z, 80, 2, 1, 2, 0.2);
        level.playSound(null, x, y, z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4, 0.35F);
        return worm;
    }

    static boolean isSegmentOf(Entity entity, Mob worm)
    {
        return entity instanceof WormSegment segment && segment.head() == worm;
    }
}
