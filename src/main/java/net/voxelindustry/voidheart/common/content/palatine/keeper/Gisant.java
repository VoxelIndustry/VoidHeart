package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantForms.Form;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.palatine.Sleeper;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.GisantBalance.*;

/**
 * A guard of the palatine halls, standing among their steel sleepers or beside a sealed door's wicket, two and two. Dormant it is one of those figures, its
 * blocks and nothing more. A wicket opened by it or a sleeper struck near it wakes both: they step out of their steel, stand across from one another with
 * their foe between them and work one form at once, each the other's reflection ({@link GisantForms}), now and then sinking into the stone to come out
 * of other sleepers. Whatever brings one to its knees brings its twin down too. Their foe gone, they go back to being still.
 */
public class Gisant extends PalatineKeeper
{
    public enum Phase
    {
        /** The figure's own blocks, nothing of it drawn or there to be struck. */
        SET,
        /** The same, its blocks taken up, so its head may turn. */
        STILL,
        WAKE, STRIDE, FORM, KNEEL, SINK, AWAY, RISE, CLOSE;

        private static final Phase[] VALUES = values();
    }

    public static final int MASK = 0;
    public static final int DEATH_TICKS = 50;

    private static final EntityDataAccessor<Byte>    DATA_PHASE  = SynchedEntityData.defineId(Gisant.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>    DATA_FORM   = SynchedEntityData.defineId(Gisant.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_FIGURE = SynchedEntityData.defineId(Gisant.class, EntityDataSerializers.BOOLEAN);

    private static final Form[] FORM_VALUES = Form.values();
    private static final double TWIN_REACH = 160;
    private static final int    TWIN_TICKS = 20, PLAN_TICKS = 4;
    /** How long a lead waits for its twin before it goes on alone. */
    private static final int    WAIT_MOST = 50;
    private static final int    SALT_REACH = 2;
    private static final float  STAIN = 2.4F;
    private static final double STEP_SOUND = 2.2;
    /** How long its blocks take to be drawn once set, on a client. */
    private static final int    SETTING_TICKS = 6;
    private static final double SAME_FLOOR = 3;

    private final KeeperGround ground;
    private @Nullable KeeperPart mask;

    /** The figure it stands in for, or where it stands outside any. */
    private @Nullable Sleeper figure;
    private @Nullable Vec3 home;
    private float homeYaw;
    /** What it shares with its twin alone, 0 for one with none. */
    private long pair;
    private @Nullable Gisant twin;

    private int phaseTicks;
    private float poise;
    private int steady, rest, forms, noForm, waited;
    private double walked;
    private boolean homeward;
    /** Whether its foe keeps where the two can only stand side by side. */
    private boolean beside;
    private @Nullable Vec3 station;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private @Nullable Sleeper through;
    private float outYaw;
    private boolean maskStruck;
    private final Set<Entity> cut = new HashSet<>();

    /** Client only: when it last changed phase, by its own tick count, and how it is drawn. */
    public int phaseChangedTick = -1000;
    private Phase before = Phase.SET;
    private float open, lastOpen, drawn, lastDrawn, kneel, lastKneel, stride, lastStride, pace, lastPace;

    public Gisant(EntityType<? extends Gisant> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, SWEEP_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Has a figure struck by hand, stone or not, wake what stands among those near it. */
    public static void register()
    {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
        {
            if (level instanceof ServerLevel server && level.dimension() == VoidPalatine.WORLD_KEY && level.getBlockState(pos).is(PalatineContent.METAL))
            {
                var sleeper = GisantPlace.at(server, pos);
                if (sleeper != null)
                    struck(server, sleeper, player);
            }
            return InteractionResult.PASS;
        });
    }

    private static void struck(ServerLevel level, Sleeper sleeper, LivingEntity by)
    {
        nearestStill(level, GisantPlace.middle(sleeper), SLEEPER_REACH, by);
    }

    /** Has a wicket's guards wake at whoever opened it. */
    public static void opened(ServerLevel level, BlockPos wicket, LivingEntity by)
    {
        nearestStill(level, Vec3.atCenterOf(wicket), DOOR_REACH, by);
    }

    private static void nearestStill(ServerLevel level, Vec3 at, double reach, LivingEntity by)
    {
        level.getEntitiesOfClass(Gisant.class, new AABB(at, at).inflate(reach), gisant -> gisant.isAlive() && gisant.isStill() && gisant.position().distanceTo(at) <= reach).stream()
                .min(Comparator.comparingDouble(gisant -> gisant.position().distanceToSqr(at))).ifPresent(gisant -> gisant.provoke(by));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.STILL.ordinal());
        builder.define(DATA_FORM, (byte) 0);
        builder.define(DATA_FIGURE, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key) && level().isClientSide())
        {
            phaseChangedTick = tickCount;
            // One met as it stands still or walks was so all along
            if (tickCount == 0)
                open = lastOpen = drawn = lastDrawn = isStill() ? 0 : 1;
        }
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.GISANT;
    }

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    /** What it works with its glaive now, if it does, and which way: 1 from its left to its right, -1 back. */
    public Form form()
    {
        return FORM_VALUES[Math.floorMod(entityData.get(DATA_FORM) >> 1, FORM_VALUES.length)];
    }

    public int side()
    {
        return (entityData.get(DATA_FORM) & 1) == 0 ? 1 : -1;
    }

    /** Whether it stands in for one of the halls' figures, as whose blocks it is drawn while it is still. */
    public boolean isFigure()
    {
        return entityData.get(DATA_FIGURE);
    }

    public @Nullable Sleeper figure()
    {
        return figure;
    }

    /** Stands it for one of the halls' figures, as one of two. */
    public void standFor(Sleeper sleeper, long pair)
    {
        figure = sleeper;
        this.pair = pair;
        entityData.set(DATA_FIGURE, true);
        home = GisantPlace.middle(sleeper);
        homeYaw = sleeper.yaw();
        setPos(home);
        turn(homeYaw);
        setPhase(Phase.SET);
    }

    /** Makes it one of two outside the halls. */
    public void pairWith(long pair)
    {
        this.pair = pair;
    }

    public boolean isStill()
    {
        return phase() == Phase.SET || phase() == Phase.STILL;
    }

    @Override
    public boolean isCalm()
    {
        return isStill() || phase() == Phase.CLOSE || homeward;
    }

    private boolean isAway()
    {
        return phase() == Phase.SET || phase() == Phase.AWAY || phase() == Phase.SINK && phaseTicks > SINK_TICKS / 2;
    }

    private void turn(float yaw)
    {
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    // As it is drawn

    private float since(float partialTicks)
    {
        return level().isClientSide() ? tickCount - phaseChangedTick + partialTicks : phaseTicks;
    }

    /** How long it has been at what it does, in ticks. */
    public float phaseTime(float partialTicks)
    {
        return since(partialTicks);
    }

    /** Whether anything of it is drawn. Its blocks just set, it is there until the client has them. */
    public boolean isDrawn()
    {
        return phase() != Phase.SET || since(0) < SETTING_TICKS;
    }

    @Override
    public float presence(float partialTicks)
    {
        if (deathTime > 0)
            return Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1);
        return switch (phase())
        {
            case SET, AWAY -> 0;
            case SINK -> Mth.clamp(1 - since(partialTicks) / SINK_TICKS, 0, 1);
            case RISE -> Mth.clamp(since(partialTicks) / RISE_TICKS, 0, 1);
            case CLOSE -> Mth.clamp(since(partialTicks) / (CLOSE_TICKS * 0.6F), 0, 1);
            default -> 1;
        };
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, HEIGHT * 0.6, 0);
    }

    /** How far its steel has opened, 0 closed as a figure to 1. */
    public float open(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastOpen, open);
    }

    /** How much of its glaive is out of the dark it is drawn from. */
    public float drawn(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastDrawn, drawn);
    }

    public float kneeling(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastKneel, kneel);
    }

    /** How far it has walked, and how quickly it does, 0 to 1. */
    public float stride(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastStride, stride);
    }

    public float pace(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastPace, pace);
    }

    private void look()
    {
        lastOpen = open;
        lastDrawn = drawn;
        lastKneel = kneel;
        lastStride = stride;
        lastPace = pace;
        var phase = phase();
        float since = since(0);
        boolean closed = isStill() || phase == Phase.CLOSE;
        open = phase == Phase.WAKE ? Mth.clamp((since - 6) / (WAKE_TICKS - 16F), 0, 1) : closed ? Mth.clamp(open - 1F / CLOSE_TICKS, 0, 1) : 1;
        drawn = phase == Phase.WAKE ? Mth.clamp((since - WAKE_TICKS * 0.5F) / (WAKE_TICKS * 0.4F), 0, 1) : closed ? 0 : 1;
        kneel = Mth.approach(kneel, phase == Phase.KNEEL || deathTime > 0 ? 1 : 0, phase == Phase.KNEEL ? 0.16F : 0.08F);
        double moved = Math.hypot(getX() - xo, getZ() - zo);
        // Coming out elsewhere isn't walking there
        boolean walks = moved < 1.5 && !closed;
        stride += walks ? (float) moved : 0;
        pace = Mth.lerp(0.25F, pace, walks ? (float) Mth.clamp(moved / STRIDE, 0, 1) : 0);
        if (phase == Phase.WAKE && since < WAKE_TICKS * 0.6F && tickCount % 2 == 0)
        {
            var seam = Vec3.directionFromRotation(0, getYRot()).scale(1.05);
            level().addParticle(ParticleTypes.SQUID_INK, getX() + seam.x, getY() + random.nextDouble() * 6, getZ() + seam.z, seam.x * 0.04, 0.01, seam.z * 0.04);
        }
        if (before != phase && phase == Phase.WAKE)
            open = lastOpen = 0;
        before = phase;
    }

    // Its days

    @Override
    public void tick()
    {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
        if (level().isClientSide())
            look();
    }

    @Override
    protected void tickHeadTurn(float turn)
    {
    }

    @Override
    public void travel(Vec3 input)
    {
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected KeeperMask leaves()
    {
        return KeeperMask.GISANT;
    }

    @Override
    public void robbed(Player thief)
    {
        provoke(thief);
    }

    @Override
    protected void calmDown()
    {
        if (isCalm())
            return;
        goHome();
        var other = twin();
        if (other != null && !other.isCalm())
            other.goHome();
    }

    /** Has it sink where it is and stand still again in its place. */
    private void goHome()
    {
        setTarget(null);
        homeward = true;
        if (phase() == Phase.SINK || phase() == Phase.AWAY)
            return;
        sink();
    }

    /** The one it wakes, fights and falls to its knees with, while both live and are loaded. */
    public @Nullable Gisant twin()
    {
        if (twin != null && (twin.isRemoved() || !twin.isAlive()))
            twin = null;
        if (twin == null && pair != 0 && (tickCount % TWIN_TICKS == 0 || !isStill()))
            twin = level().getEntitiesOfClass(Gisant.class, getBoundingBox().inflate(TWIN_REACH), other -> other != this && other.pair == pair && other.isAlive()).stream().findFirst().orElse(null);
        return twin;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (home == null)
        {
            home = position();
            homeYaw = getYRot();
        }
        phaseTicks++;
        poise = Math.max(0, poise - STEADIES);
        steady = Math.max(0, steady - 1);
        rest = Math.max(0, rest - 1);
        if (!isCalm() && phase() != Phase.WAKE)
            minds();
        switch (phase())
        {
            case SET ->
            {
                if (watched() != null && figure != null)
                {
                    GisantPlace.lift(level, figure);
                    setPhase(Phase.STILL);
                }
            }
            case STILL ->
            {
                if (figure != null && watched() == null && phaseTicks > SETTING_TICKS && GisantPlace.restore(level, figure))
                    setPhase(Phase.SET);
            }
            case WAKE -> wake();
            case STRIDE -> stride(level);
            case FORM -> work(level);
            case KNEEL ->
            {
                if (phaseTicks >= KNEEL_TICKS)
                {
                    steady = STEADY_TICKS;
                    setPhase(Phase.STRIDE);
                }
            }
            case SINK ->
            {
                if (phaseTicks >= SINK_TICKS)
                {
                    setPhase(Phase.AWAY);
                    if (!homeward)
                        findWayOut(level);
                    else
                        mark(level, figure, home, AWAY_TICKS + CLOSE_TICKS / 2);
                }
            }
            case AWAY -> away(level);
            case RISE ->
            {
                setPos(from.lerp(to, Math.min(1, (double) phaseTicks / RISE_TICKS)));
                if (phaseTicks >= RISE_TICKS)
                    setPhase(Phase.STRIDE);
            }
            case CLOSE ->
            {
                if (phaseTicks >= CLOSE_TICKS)
                {
                    homeward = false;
                    poise = 0;
                    steady = 0;
                    setHealth(getMaxHealth());
                    setPhase(Phase.STILL);
                }
            }
        }
        limbs(level);
    }

    // What it is given reason by

    @Override
    protected void hear(HallNoise noise, Vec3 at, @Nullable Entity maker)
    {
        if (!isStill() || figure == null || noise != HallNoise.CLATTER && noise != HallNoise.BREAKING && noise != HallNoise.BLAST || !(level() instanceof ServerLevel level))
            return;
        var by = maker instanceof Projectile shot ? shot.getOwner() : maker;
        if (!(by instanceof LivingEntity foe) || !isFoe(foe) || position().distanceTo(at) > SLEEPER_REACH)
            return;
        double reach = noise == HallNoise.BLAST ? 4 : 1;
        for (var sleeper : GisantPlace.near(level, at, Sleeper.HEIGHT + reach))
        {
            var middle = GisantPlace.middle(sleeper);
            if (new AABB(middle.x - 1.5, middle.y, middle.z - 1.5, middle.x + 1.5, middle.y + Sleeper.HEIGHT, middle.z + 1.5).inflate(reach).contains(at))
            {
                struck(level, sleeper, foe);
                return;
            }
        }
    }

    /** Wakes it and its twin at somebody, if they stand still and may strike at them. */
    public void provoke(LivingEntity foe)
    {
        if (!isStill() && phase() != Phase.CLOSE || !isFoe(foe))
            return;
        stepOut(foe);
        var other = twin();
        if (other != null && (other.isStill() || other.phase() == Phase.CLOSE))
            other.stepOut(foe);
    }

    private void stepOut(LivingEntity foe)
    {
        if (phase() == Phase.SET && figure != null && level() instanceof ServerLevel level)
            GisantPlace.lift(level, figure);
        setTarget(foe);
        homeward = false;
        forms = noForm = waited = 0;
        rest = 0;
        station = null;
        from = position();
        var ahead = from.add(Vec3.directionFromRotation(0, getYRot()).scale(STEP_OUT));
        double floor = GisantStations.footing(ground, ahead.x, ahead.y, ahead.z);
        to = Double.isNaN(floor) ? from : new Vec3(ahead.x, floor, ahead.z);
        setPhase(Phase.WAKE);
        sound(VoidHeartSounds.GISANT_WAKE, heart(1), 3);
    }

    private void wake()
    {
        double t = Math.clamp((phaseTicks - WAKE_TICKS * 0.45) / (WAKE_TICKS * 0.5), 0, 1);
        setPos(from.lerp(to, t * t * (3 - 2 * t)));
        if (phaseTicks == WAKE_TICKS / 2)
            sound(VoidHeartSounds.GISANT_DRAW, heart(1), 2.5F);
        if (phaseTicks >= WAKE_TICKS)
            setPhase(Phase.STRIDE);
    }

    private void minds()
    {
        var target = getTarget();
        if (target == null || !isFoe(target) || home != null && target.position().distanceTo(home) > LEASH * 1.5 || distanceTo(target) > LEASH || ++noForm > NO_FORM_TICKS)
            calmDown();
    }

    // Its stations and its forms

    /** Whether it is the one of the two that chooses what both do. */
    private boolean leads()
    {
        var other = fellow();
        return other == null || getId() < other.getId();
    }

    /** Its twin, if it fights beside it. */
    private @Nullable Gisant fellow()
    {
        var other = twin();
        return other == null || other.isCalm() ? null : other;
    }

    private boolean isReady()
    {
        return phase() == Phase.STRIDE && rest == 0 && station != null && Math.hypot(station.x - getX(), station.z - getZ()) < STATION_NEAR;
    }

    private void stride(ServerLevel level)
    {
        var foe = getTarget();
        if (foe == null)
            return;
        if (leads() && (phaseTicks % PLAN_TICKS == 1 || station == null))
            plan(foe);
        if (station != null)
        {
            var toward = GisantStations.round(getX(), getZ(), foe.getX(), foe.getZ(), station.x, station.z);
            var step = GisantStations.step(ground, getX(), getY(), getZ(), toward[0], toward[1], STRIDE);
            if (step != null)
            {
                walked += Math.hypot(step[0] - getX(), step[2] - getZ());
                setPos(step[0], step[1], step[2]);
                if (walked > STEP_SOUND)
                {
                    walked = 0;
                    sound(sounds().step(), position(), 1.6F);
                }
            }
        }
        face(foe);
        if (phaseTicks > STATION_MOST && !isReady())
        {
            sink();
            return;
        }
        if (leads() && isReady())
            choose();
    }

    /** The height a foe stands at, or whatever carries them: somebody in a saddle sits well over the floor. */
    private static double floor(LivingEntity foe)
    {
        return foe.getRootVehicle().getY();
    }

    /** Sets both their places, each the nearer it can have. */
    private void plan(LivingEntity foe)
    {
        var other = fellow();
        var places = GisantStations.across(ground, foe.getX(), floor(foe), foe.getZ(), getX(), getZ());
        beside = places == null;
        if (beside)
            places = GisantStations.beside(ground, foe.getX(), floor(foe), foe.getZ(), getX(), getZ());
        if (places == null)
        {
            station = null;
            if (other != null)
                other.station = null;
            return;
        }
        var near = new Vec3(places[0], places[1], places[2]);
        var far = new Vec3(places[3], places[4], places[5]);
        if (other != null)
        {
            boolean cross = near.distanceTo(position()) + far.distanceTo(other.position()) > far.distanceTo(position()) + near.distanceTo(other.position());
            other.station = cross ? near : far;
            station = cross ? far : near;
        }
        else
            station = near;
    }

    private void choose()
    {
        var other = fellow();
        if (other != null && !other.isReady() && ++waited < WAIT_MOST)
            return;
        boolean both = other != null && other.isReady();
        waited = 0;
        if (forms >= FORMS)
        {
            forms = 0;
            sink();
            if (both)
                other.sink();
            return;
        }
        forms++;
        // Nothing sweeps into a recess; it is cleft
        boolean cleave = beside || random.nextInt(5) < 2;
        int side = random.nextBoolean() ? 1 : -1;
        var form = cleave ? Form.CLEAVE : twin() == null ? Form.BOTH : Form.SWEEP;
        begin(form, side);
        if (both)
            other.begin(form, -side);
    }

    /** Works a form now, wherever it stands. */
    public void begin(Form form, int side)
    {
        entityData.set(DATA_FORM, (byte) (form.ordinal() << 1 | (side > 0 ? 0 : 1)));
        cut.clear();
        noForm = 0;
        setPhase(Phase.FORM);
        sound(VoidHeartSounds.GISANT_RAISE, heart(1), 2);
    }

    private void work(ServerLevel level)
    {
        var form = form();
        var foe = getTarget();
        if (foe != null && phaseTicks < form.windup - SET_TICKS)
            face(foe);
        if (phaseTicks == form.windup + 1 || form == Form.BOTH && phaseTicks == form.windup + form.blow - SWEEP_TICKS)
        {
            cut.clear();
            sound(form == Form.CLEAVE ? VoidHeartSounds.GISANT_CLEAVE : VoidHeartSounds.GISANT_SWEEP, heart(1), 2.5F);
        }
        if (form.lands(phaseTicks))
            cut(level, form);
        if (form == Form.CLEAVE && phaseTicks == form.windup + form.blow)
            split(level);
        if (phaseTicks >= form.ticks())
        {
            rest = REST_TICKS;
            setPhase(Phase.STRIDE);
        }
    }

    private void cut(ServerLevel level, Form form)
    {
        var ahead = Vec3.directionFromRotation(0, getYRot());
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REACH + 2, 1, REACH + 2), this::isFoe))
        {
            double x = foe.getX() - getX(), z = foe.getZ() - getZ(), feet = foe.getY() - getY();
            // Its right lies on -z as it faces x
            if (cut.contains(foe) || !GisantForms.cuts(form, side(), phaseTicks, x * ahead.x + z * ahead.z, -x * ahead.z + z * ahead.x, feet, feet + foe.getBbHeight(), foe.getBbWidth() / 2) || !reaches(level, foe))
                continue;
            cut.add(foe);
            if (!strike(level, foe, form == Form.CLEAVE ? CLEAVE_DAMAGE : SWEEP_DAMAGE))
                continue;
            var away = new Vec3(x, 0, z).normalize().scale(form == Form.CLEAVE ? 0.3 : 0.7);
            foe.push(away.x, 0.3, away.z);
            foe.syncVelocity = true;
        }
    }

    /** Whether no wall stands between it and somebody its blade would cut, from its own height or from the blade's. */
    private boolean reaches(ServerLevel level, LivingEntity foe)
    {
        var middle = foe.position().add(0, foe.getBbHeight() / 2, 0);
        return clear(level, heart(1), middle) || clear(level, position().add(0, 1.2, 0), middle);
    }

    private boolean clear(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** The floor broken up along where the blade came down. */
    private void split(ServerLevel level)
    {
        var ahead = Vec3.directionFromRotation(0, getYRot());
        for (double far = REACH * 0.45; far <= REACH; far += 1)
        {
            var at = position().add(ahead.scale(far));
            var floor = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
            if (!floor.isAir())
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.2, at.z, 14, 0.3, 0.1, 0.3, 0.15);
        }
        sound(VoidHeartSounds.GISANT_STRIKE, position().add(ahead.scale(REACH * 0.8)), 3);
    }

    private void face(LivingEntity foe)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-(foe.getX() - getX()), foe.getZ() - getZ()));
        turn(Mth.approachDegrees(getYRot(), yaw, TURN));
    }

    // Its ways through the stone

    /** Has it sink into the floor it stands on. */
    public void sink()
    {
        if (!(level() instanceof ServerLevel level) || phase() == Phase.SINK || phase() == Phase.AWAY || isStill())
            return;
        // Salt round it holds it out of the stone, and it fights on where it is
        if (!homeward && (isPinned() || saltNear(level, position(), SALT_REACH)))
        {
            setPhase(Phase.STRIDE);
            return;
        }
        setPhase(Phase.SINK);
        WraithStain.under(level, position(), STAIN, SINK_TICKS, SINK_TICKS / 2);
        sound(VoidHeartSounds.GISANT_SINK, position(), 2);
    }

    /** Where it comes out: of a sleeper near its foe, or of the floor behind them, or before them where they stand in a recess. */
    private void findWayOut(ServerLevel level)
    {
        through = null;
        from = to = position();
        outYaw = getYRot();
        var foe = getTarget();
        if (foe == null)
            return;
        var other = fellow();
        through = GisantPlace.near(level, foe.position(), OUT_NEAR).stream()
                .filter(sleeper -> Math.abs(sleeper.y() - floor(foe)) < SAME_FLOOR && sleeper.distance(foe.getX(), foe.getY(), foe.getZ()) > 2.5)
                .filter(sleeper -> (other == null || !sleeper.equals(other.through) && !sleeper.equals(other.figure)) && GisantPlace.isWhole(level, sleeper) && !saltNear(level, GisantPlace.middle(sleeper), SALT_REACH + 1))
                .min(Comparator.comparingDouble(sleeper -> sleeper.distance(foe.getX(), foe.getY(), foe.getZ()))).orElse(null);
        if (through != null)
        {
            from = GisantPlace.middle(through);
            outYaw = through.yaw();
            var ahead = from.add(through.dx() * 3, 0, through.dz() * 3);
            double floor = GisantStations.footing(ground, ahead.x, ahead.y, ahead.z);
            to = Double.isNaN(floor) ? from : new Vec3(ahead.x, floor, ahead.z);
            mark(level, through, from, AWAY_TICKS + RISE_TICKS / 2);
            return;
        }
        var behind = foe.position().subtract(foe.getLookAngle().multiply(1, 0, 1).normalize().scale(STATION));
        var places = GisantStations.across(ground, foe.getX(), floor(foe), foe.getZ(), behind.x, behind.z);
        // Someone in a recess has only their front open
        if (places == null)
            places = GisantStations.beside(ground, foe.getX(), floor(foe), foe.getZ(), behind.x, behind.z);
        if (places == null)
            return;
        // The second of the two comes out across from the first
        int side = other != null && other.phase() == Phase.AWAY && !other.homeward && other.to.distanceTo(new Vec3(places[0], places[1], places[2])) < 3 ? 3 : 0;
        var out = new Vec3(places[side], places[side + 1], places[side + 2]);
        if (saltNear(level, out, SALT_REACH))
            return;
        from = to = out;
        outYaw = (float) Math.toDegrees(Math.atan2(-(foe.getX() - out.x), foe.getZ() - out.z));
        mark(level, null, out, AWAY_TICKS + RISE_TICKS / 2);
    }

    /** The mark it will come out of, on a figure's robe or on the floor. */
    private void mark(ServerLevel level, @Nullable Sleeper sleeper, @Nullable Vec3 at, int ticks)
    {
        if (at == null)
            return;
        if (sleeper != null)
        {
            var front = GisantPlace.middle(sleeper).add(sleeper.dx(), Sleeper.ROBE / 2.0, sleeper.dz());
            if (GisantPlace.isWhole(level, sleeper))
                WraithStain.onFace(level, front, GisantPlace.facing(sleeper), 1.5F, 3, AWAY_TICKS, Math.max(1, ticks - AWAY_TICKS));
            else
                WraithStain.under(level, at, STAIN / 2, AWAY_TICKS, Math.max(1, ticks - AWAY_TICKS));
        }
        else
            WraithStain.under(level, at, STAIN, AWAY_TICKS, Math.max(1, ticks - AWAY_TICKS));
        sound(VoidHeartSounds.GISANT_SINK, at, 2);
    }

    private void away(ServerLevel level)
    {
        if (phaseTicks < AWAY_TICKS)
            return;
        if (homeward)
        {
            if (home != null && !level.isLoaded(BlockPos.containing(home)))
                return;
            setPos(home == null ? position() : home);
            turn(homeYaw);
            setPhase(Phase.CLOSE);
            sound(VoidHeartSounds.GISANT_CLOSE, position(), 2);
            return;
        }
        // Its old place is a figure again, and this one is gone from its own. Where the old one can't be set back, somebody standing in it, it keeps that
        // place and takes no other, or a figure would be lost for good
        if (through != null && GisantPlace.isWhole(level, through) && (figure == null || GisantPlace.restore(level, figure)))
        {
            GisantPlace.lift(level, through);
            figure = through;
            home = GisantPlace.middle(figure);
            homeYaw = figure.yaw();
            entityData.set(DATA_FIGURE, true);
        }
        through = null;
        setPos(from);
        turn(outYaw);
        station = null;
        setPhase(Phase.RISE);
    }

    // Blows

    private void limbs(ServerLevel level)
    {
        double up = phase() == Phase.KNEEL ? KNEEL_MASK_UP : MASK_UP;
        var at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(MASK_AHEAD)).add(0, up, 0);
        if (mask == null || mask.isRemoved())
            mask = makePart(level, MASK, MASK_SIZE, MASK_SIZE, at);
        mask.setPos(at);
    }

    public @Nullable KeeperPart mask()
    {
        return mask;
    }

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        maskStruck = true;
        try
        {
            return hurtServer(level, source, damage);
        }
        finally
        {
            maskStruck = false;
        }
    }

    private float share()
    {
        return switch (phase())
        {
            case STILL, CLOSE -> CLOSED_SHARE;
            case KNEEL -> maskStruck ? KNEEL_MASK_SHARE : KNEEL_SHARE;
            default -> maskStruck ? MASK_SHARE : STEEL_SHARE;
        };
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean always = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (isAway() && !always)
            return false;
        var target = getTarget();
        if (!always)
            damage *= share();
        float whole = getHealth();
        boolean hurt = super.hurtServer(level, source, damage);
        // Whom the two are after is theirs to choose, not whoever strikes one
        setTarget(target);
        if (!hurt || !isAlive())
            return hurt;
        if (isStill() || phase() == Phase.CLOSE)
        {
            if (source.getEntity() instanceof LivingEntity by)
                provoke(by);
            return hurt;
        }
        if (shaken(whole - getHealth()))
            stagger();
        return hurt;
    }

    /** Takes from its poise, and says whether nothing of it is left. */
    private boolean shaken(float by)
    {
        if (steady > 0 || phase() == Phase.KNEEL || isCalm())
            return false;
        poise += by;
        return poise >= GisantBalance.POISE;
    }

    /** One blade turned throws both off, each being the other's reflection. */
    @Override
    public void parried()
    {
        var other = fellow();
        boolean falls = shaken(PARRIED);
        if (other != null)
            falls |= other.shaken(PARRIED);
        if (falls)
            stagger();
    }

    /** Brings it to its knees, and its twin with it. */
    public void stagger()
    {
        fall();
        var other = fellow();
        if (other != null)
            other.fall();
    }

    private void fall()
    {
        poise = 0;
        if (isCalm() || phase() == Phase.SINK || phase() == Phase.AWAY || phase() == Phase.KNEEL)
            return;
        setPhase(Phase.KNEEL);
        sound(VoidHeartSounds.GISANT_KNEEL, heart(1), 3);
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && !isAway();
    }

    @Override
    protected boolean limbsOut()
    {
        return isAlive() && !isAway();
    }

    /** Slain, it runs to ink on its knees. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (level() instanceof ServerLevel level && deathTime % 3 == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 2.5, getZ(), 10, 1, 1.5, 1, 0.02);
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    /** Still, it makes no sound at all. */
    @Override
    public void playAmbientSound()
    {
        if (!isStill())
            super.playAmbientSound();
    }

    @Override
    protected float getSoundVolume()
    {
        return 2.5F;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("Pair", pair);
        output.putBoolean("Set", phase() == Phase.SET);
        output.putBoolean("Still", isStill());
        output.storeNullable("Home", Vec3.CODEC, home);
        output.putFloat("HomeYaw", homeYaw);
        if (figure != null)
        {
            output.storeNullable("Figure", BlockPos.CODEC, new BlockPos(figure.x(), figure.y(), figure.z()));
            output.putInt("FigureFacing", GisantPlace.facing(figure).get2DDataValue());
            output.putBoolean("FigureDoor", figure.door());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        pair = input.getLongOr("Pair", 0);
        home = input.read("Home", Vec3.CODEC).orElse(null);
        homeYaw = input.getFloatOr("HomeYaw", 0);
        var at = input.read("Figure", BlockPos.CODEC).orElse(null);
        if (at != null)
        {
            var facing = net.minecraft.core.Direction.from2DDataValue(input.getIntOr("FigureFacing", 0));
            figure = new Sleeper(at.getX(), at.getY(), at.getZ(), facing.getStepX(), facing.getStepZ(), input.getBooleanOr("FigureDoor", false));
        }
        entityData.set(DATA_FIGURE, figure != null);
        if (input.getBooleanOr("Set", false))
            setPhase(Phase.SET);
        else if (input.getBooleanOr("Still", true))
            setPhase(Phase.STILL);
        else
        {
            // Left in the middle of a fight, it has gone back to its place
            homeward = true;
            setPhase(Phase.AWAY);
        }
    }
}
