package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.keeper.FlightWatch;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantStations;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperGround;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.Act;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.Statue;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.*;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;

/**
 * The steward of the palatine halls, who holds court in a processional. Called, it wears one of the statues that line it: the statue sits as it did, but its
 * arms are the High Seneschal's own and come down on whoever is in court. Every few acts it calls one of the halls' rules, cut on their steles, and whoever keeps
 * it is received: one arm lies down as a stair to its chest, whose socket opens. Enough struck there breaks the statue, and it goes along the floor into the
 * next. The third broken, it comes down and stands, and once it bows and is bowed to by everyone it falters. Never saved: its statues are given back by
 * {@link Courts}, and a court left empty is closed, the next call free.
 */
public class HighSeneschal extends PalatineKeeper implements PartyBoss
{
    public enum Phase
    {
        ARRIVE, HOLD, ACT, CALL, RULE, OFFER, RECEIVE, WITHDRAW, SPENT, PASS, WAIT,
        GATHER, STRIDE, REAP, LINE, BOW, FALTER;

        private static final Phase[] VALUES = values();

        /** Whether it sits in a statue, or goes between two. */
        public boolean worn()
        {
            return ordinal() <= WAIT.ordinal();
        }
    }

    public static final int LEFT = 0, RIGHT = 1;

    private static final EntityDataAccessor<Byte>       DATA_PHASE  = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>       DATA_RULE   = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<BlockPos>   DATA_SEAT   = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Direction>  DATA_FACING = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Byte>       DATA_LEFT   = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>       DATA_RIGHT  = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Vector3fc>  DATA_LEFT_AIM  = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc>  DATA_RIGHT_AIM = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer>    DATA_GAZE   = SynchedEntityData.defineId(HighSeneschal.class, EntityDataSerializers.INT);

    private static final Act[]       ACTS_ALL = Act.values();
    private static final CourtRule[] RULES    = CourtRule.values();

    /** How far along the wall and out from it a hand may come down, and how far up from the floor. */
    private static final double AIM_NEAR = 21, AIM_FAR = 59, AIM_UP = 40;
    /** For how long a hand follows whoever it goes for, before its mark is set. */
    private static final int    FOLLOWS = 9;
    /** How thick a deck over somebody's head must stand to keep a hand off them: it is looked for so far up. */
    private static final double SHELTER = 14;
    private static final double UPRIGHT = 4;
    private static final int    REFUSE_EVERY = 12;
    /** How fast the light it is to be bowed to runs down its arm, how much before and after it one may bow, and how high its box sits on the chest. */
    private static final double BOW_SPEED = 1.3;
    private static final int    BOW_LATE  = 4, BOW_EARLY = 8;
    private static final double CHEST_UP  = Statue.SOCKET_UP - CHEST_BOX / 2;
    private static final int    WITHDRAWS_AT = 22, LIMP_AT = WITHDRAWS_AT + LAY_TICKS + 4;
    /** Where it stands as it comes down, out from its last statue. */
    private static final double STANDS_OUT = 29;
    private static final int    STAND_ATTACKS = 4;
    private static final int    OVERLAY_EVERY = 20;

    /** One of its arms as it is on the server. */
    private final class Arm
    {
        private final int side;
        private final Set<Entity> struck = new HashSet<>();
        private Act act = Act.REST;
        private int ticks;
        private double[] aim = { 0, 30, 0 };
        private float damage;
        private @Nullable LivingEntity after;
        private @Nullable KeeperPart hand;

        private Arm(int side)
        {
            this.side = side;
        }

        private void set(Act act, double[] aim)
        {
            this.act = act;
            this.aim = aim;
            ticks = 0;
            damage = 0;
            after = null;
            struck.clear();
            entityData.set(side > 0 ? DATA_LEFT : DATA_RIGHT, (byte) act.ordinal());
            entityData.set(side > 0 ? DATA_LEFT_AIM : DATA_RIGHT_AIM, new Vector3f((float) aim[0], (float) aim[1], (float) aim[2]));
        }

        private void aim(double[] aim)
        {
            this.aim = aim;
            entityData.set(side > 0 ? DATA_LEFT_AIM : DATA_RIGHT_AIM, new Vector3f((float) aim[0], (float) aim[1], (float) aim[2]));
        }

        private void set(Act act)
        {
            set(act, aim);
        }

        private boolean rests()
        {
            return act == Act.REST;
        }

        private double[] wrist(double tick)
        {
            return pose(act, side, aim, tick).wrist();
        }
    }

    private record Refused(UUID player, int at)
    {
    }

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
    private final FightParty party = new FightParty();
    private final Arm left = new Arm(1), right = new Arm(-1);
    private final List<Statue> worn = new ArrayList<>();
    private final Map<UUID, Conduct> conducts = new HashMap<>();
    private final Map<UUID, Integer> bowed = new HashMap<>();
    private final List<Refused> refused = new ArrayList<>();
    private final Set<Entity> struck = new HashSet<>();
    private final KeeperGround ground;

    private int phaseTicks, empty, acts, side = 1, attacks, restTicks;
    private @Nullable CourtRule lastRule;
    private @Nullable Act lastAct;
    private boolean secondHand;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private int passes = PASS_TICKS;
    private @Nullable CompletableFuture<Statue> next;
    private double walked;

    /** Client only: when each thing it does changed, by its own tick count. */
    private int phaseChanged, leftChanged, rightChanged;
    private Vector3fc lastLeftAim = new Vector3f(), lastRightAim = new Vector3f(), leftAim = new Vector3f(), rightAim = new Vector3f();
    private float stride, lastStride, pace, lastPace;

    public HighSeneschal(EntityType<? extends HighSeneschal> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, SLAM_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.ARRIVE.ordinal());
        builder.define(DATA_RULE, (byte) 0);
        builder.define(DATA_SEAT, BlockPos.ZERO);
        builder.define(DATA_FACING, Direction.NORTH);
        builder.define(DATA_LEFT, (byte) 0);
        builder.define(DATA_RIGHT, (byte) 0);
        builder.define(DATA_LEFT_AIM, new Vector3f(0, 30, 0));
        builder.define(DATA_RIGHT_AIM, new Vector3f(0, 30, 0));
        builder.define(DATA_GAZE, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key))
        {
            phaseChanged = tickCount;
            refreshDimensions();
        }
        else if (DATA_LEFT.equals(key))
            leftChanged = tickCount;
        else if (DATA_RIGHT.equals(key))
            rightChanged = tickCount;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        return phase().worn() ? EntityDimensions.scalable(CHEST_BOX, CHEST_BOX) : EntityDimensions.scalable(STAND_WIDE, STAND_TALL).withEyeHeight(STAND_TALL * 0.9F);
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.HIGH_SENESCHAL;
    }

    // What it is, on both sides

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    /** The rule it calls or holds everyone to, or did last. */
    public CourtRule rule()
    {
        return RULES[Mth.clamp(entityData.get(DATA_RULE), 0, RULES.length - 1)];
    }

    /** The statue it wears, wore last or goes to. */
    public Statue statue()
    {
        return Statue.of(entityData.get(DATA_SEAT), entityData.get(DATA_FACING));
    }

    /** The height of its court's floor. */
    public double floor()
    {
        return entityData.get(DATA_SEAT).getY();
    }

    /** What an arm does, 0 the one toward the processional's high end. */
    public Act act(int arm)
    {
        return ACTS_ALL[Mth.clamp(entityData.get(arm == LEFT ? DATA_LEFT : DATA_RIGHT), 0, ACTS_ALL.length - 1)];
    }

    /** Client only: where an arm is, in its statue's frame. */
    public SeneschalArms.Pose arm(int arm, float partialTicks)
    {
        var before = arm == LEFT ? lastLeftAim : lastRightAim;
        var now = arm == LEFT ? leftAim : rightAim;
        double[] aim = { Mth.lerp(partialTicks, before.x(), now.x()), Mth.lerp(partialTicks, before.y(), now.y()), Mth.lerp(partialTicks, before.z(), now.z()) };
        return pose(act(arm), arm == LEFT ? 1 : -1, aim, tickCount - (arm == LEFT ? leftChanged : rightChanged) + partialTicks);
    }

    /** Client only: how long an arm has been at what it does, in ticks. */
    public float armTime(int arm, float partialTicks)
    {
        return tickCount - (arm == LEFT ? leftChanged : rightChanged) + partialTicks;
    }

    /** How long it has been at what it does, in ticks. */
    public float phaseTime(float partialTicks)
    {
        return level().isClientSide() ? tickCount - phaseChanged + partialTicks : phaseTicks;
    }

    /** Whom its mask is turned to, or null. */
    public @Nullable Entity gaze()
    {
        int id = entityData.get(DATA_GAZE);
        return id < 0 ? null : level().getEntity(id);
    }

    /** How far the light to be bowed to has run down its arm, along the way from its statue's middle, -1 while none does. */
    public double bow(double phaseTick)
    {
        if (phase() != Phase.RECEIVE || phaseTick < BOW_FIRST)
            return -1;
        double run = (phaseTick - BOW_FIRST) % BOW_EVERY * BOW_SPEED;
        return run > ArmRamp.FAR + 4 ? -1 : run;
    }

    /** The light it holds everyone to kneel to, and how long it has run, or -1. */
    public double wave(float partialTicks)
    {
        float time = phaseTime(partialTicks);
        if (phase() == Phase.RULE && rule() == CourtRule.KNEEL)
            return time <= LightWave.COURT.ticks() ? time : -1;
        return phase() == Phase.BOW && time >= LINE_WINDUP && time <= LINE_WINDUP + LightWave.STANDING.ticks() ? time - LINE_WINDUP : -1;
    }

    public float stride(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastStride, stride);
    }

    public float pace(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastPace, pace);
    }

    @Override
    public boolean isCalm()
    {
        return false;
    }

    @Override
    protected void calmDown()
    {
    }

    @Override
    public void robbed(Player thief)
    {
    }

    @Override
    protected @Nullable KeeperMask leaves()
    {
        return null;
    }

    @Override
    public float presence(float partialTicks)
    {
        if (deathTime > 0)
            return Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1);
        return switch (phase())
        {
            case ARRIVE -> Mth.clamp(phaseTime(partialTicks) / (ARRIVE_TICKS * 0.6F), 0, 1);
            case SPENT -> Mth.clamp((SPENT_TICKS - phaseTime(partialTicks)) / 20, 0, 1);
            case PASS, WAIT -> 0;
            case GATHER -> Mth.clamp(phaseTime(partialTicks) / (GATHER_TICKS * 0.7F), 0, 1);
            default -> 1;
        };
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, getBbHeight() * 0.6, 0);
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected boolean restsUnwatched()
    {
        return false;
    }

    @Override
    public FightParty fightParty()
    {
        return party;
    }

    @Override
    public double healthPerMate()
    {
        return PER_MATE;
    }

    // Its days

    @Override
    public void tick()
    {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
        if (!level().isClientSide())
            return;
        lastLeftAim = leftAim;
        lastRightAim = rightAim;
        leftAim = entityData.get(DATA_LEFT_AIM);
        rightAim = entityData.get(DATA_RIGHT_AIM);
        // A new aim comes with a new act, and isn't slid to from the last
        if (tickCount - leftChanged <= 1)
            lastLeftAim = leftAim;
        if (tickCount - rightChanged <= 1)
            lastRightAim = rightAim;
        lastStride = stride;
        lastPace = pace;
        double moved = phase().worn() ? 0 : Math.hypot(getX() - xo, getZ() - zo);
        stride += moved < 1.5 ? (float) moved : 0;
        pace = Mth.lerp(0.25F, pace, moved < 1.5 ? (float) Mth.clamp(moved / STRIDE, 0, 1) : 0);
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

    private void turn(float yaw)
    {
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    /** Whoever is in court: in survival, alive and near enough. */
    private List<ServerPlayer> present(ServerLevel level)
    {
        return level.getPlayers(player -> isFoe(player) && Math.abs(player.getY() - floor()) < Statue.LAP * 2.2 && far(player) < COURT);
    }

    /** How far from it somebody is over the floor: from the foot of its statue while it wears one. */
    private double far(Entity entity)
    {
        return phase().worn() ? statue().distance(entity.getX(), entity.getZ()) : Math.hypot(entity.getX() - getX(), entity.getZ() - getZ());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        phaseTicks++;
        if (worn.isEmpty())
            standHere(level);
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        var present = present(level);
        empty = present.isEmpty() ? empty + 1 : 0;
        if (empty > EMPTY_TICKS)
        {
            discard();
            return;
        }
        gaze(present);
        if (phase().worn())
            sit(level, present);
        else
            stand(level, present);
        limbs(level);
    }

    /** So many ticks went by where it no longer runs, with nobody before it. */
    void leftBehind(int ticks)
    {
        empty += ticks;
        if (empty > EMPTY_TICKS)
            discard();
    }

    private void gaze(List<ServerPlayer> present)
    {
        if (tickCount % 20 != 1 && gaze() != null)
            return;
        var sorted = new ArrayList<>(present);
        sorted.sort(java.util.Comparator.comparingDouble(this::far));
        var target = FightParties.target(this, sorted);
        setTarget(target);
        entityData.set(DATA_GAZE, target == null ? -1 : target.getId());
    }

    /** Has it wear a statue from now on, waking in it once somebody is near. */
    void wear(Statue statue)
    {
        entityData.set(DATA_SEAT, statue.seat());
        entityData.set(DATA_FACING, statue.direction());
        worn.add(statue);
        side = level() instanceof ServerLevel server ? Courts.side(Palatine.key(server.getSeed()), statue) : 1;
        if (side == 0)
            side = 1;
        seat();
        left.set(Act.REST);
        right.set(Act.REST);
        setPhase(Phase.ARRIVE);
    }

    private void seat()
    {
        double[] at = statue().at(0, Statue.CHEST_OUT, CHEST_UP);
        setPos(at[0], at[1], at[2]);
        turn(statue().yaw());
    }

    /** Whether it still has a use for a statue's arms. */
    boolean keeps(Statue statue)
    {
        return isAlive() && phase().worn() && phase() != Phase.PASS && phase() != Phase.WAIT && statue.equals(statue());
    }

    private void sit(ServerLevel level, List<ServerPlayer> present)
    {
        arm(level, left);
        arm(level, right);
        switch (phase())
        {
            case ARRIVE ->
            {
                if (phaseTicks == 1)
                    sound(VoidHeartSounds.HIGH_SENESCHAL_WAKE, position(), 6);
                if (phaseTicks == ARRIVE_TICKS / 2)
                {
                    Courts.lift(level, statue());
                    ink(level, 40);
                }
                if (phaseTicks >= ARRIVE_TICKS)
                    setPhase(Phase.HOLD);
            }
            case HOLD ->
            {
                if (phaseTicks < HOLD_TICKS - 5 * (worn.size() - 1) || present.isEmpty())
                    return;
                if (acts >= ACTS)
                    call();
                else
                    begin(present);
            }
            case ACT ->
            {
                if (secondHand && phaseTicks == SLAM_RISE / 2)
                    second(present);
                if (phaseTicks > 1 && left.rests() && right.rests())
                    setPhase(Phase.HOLD);
            }
            case CALL ->
            {
                say(present);
                if (phaseTicks >= CALL_TICKS)
                    keep(present);
            }
            case RULE -> rule(level, present);
            case OFFER ->
            {
                if (phaseTicks == 1 || left.act != Act.LAY && left.act != Act.FOLD)
                {
                    // Whatever its hands were still at, first
                    if (!left.rests() || !right.rests())
                    {
                        phaseTicks = 1;
                        return;
                    }
                    layer().set(Act.LAY);
                    other().set(Act.FOLD);
                    phaseTicks = 1;
                    sound(VoidHeartSounds.HIGH_SENESCHAL_LAY, position(), 5);
                    band(level, true);
                    return;
                }
                if (phaseTicks > LAY_TICKS)
                {
                    layer().set(Act.LAID);
                    other().set(Act.SHELF);
                    Courts.lay(level, statue(), side);
                    dust(level);
                    bowed.clear();
                    setPhase(Phase.RECEIVE);
                }
            }
            case RECEIVE -> receive(level, present);
            case WITHDRAW ->
            {
                if (left.rests() && right.rests())
                {
                    acts = 0;
                    setPhase(Phase.HOLD);
                }
            }
            case SPENT -> spend(level);
            case PASS -> pass(level);
            case WAIT ->
            {
                if (present.stream().anyMatch(player -> far(player) < WAKE_NEAR) && Courts.isLoaded(level, statue()))
                    setPhase(Phase.ARRIVE);
            }
            default ->
            {
            }
        }
        // Come down out of its last statue this very tick, it is no longer seated
        if (phase().worn() && phase() != Phase.RECEIVE && phase() != Phase.PASS && phase() != Phase.WAIT)
            seat();
    }

    /** The arm it lays down, and the other. */
    private Arm layer()
    {
        return side > 0 ? left : right;
    }

    private Arm other()
    {
        return side > 0 ? right : left;
    }

    // What its hands do

    private double[] aimAt(Entity entity)
    {
        double[] local = statue().local(entity.getX(), entity.getY(), entity.getZ());
        return new double[] { Math.clamp(local[0], -REACH_ALONG, REACH_ALONG), Math.clamp(local[1], AIM_NEAR, AIM_FAR), Math.clamp(local[2], 0, AIM_UP) };
    }

    /** The height of the floor under somebody, so a hand that comes down for them lies on it. */
    private double[] floorUnder(ServerLevel level, double[] aim)
    {
        double[] at = statue().at(aim[0], aim[1], aim[2]);
        var pos = BlockPos.containing(at[0], at[1] + 0.2, at[2]);
        for (int down = 0; down < 8 && level.getBlockState(pos.below()).isAir(); down++)
            pos = pos.below();
        return new double[] { aim[0], aim[1], Math.max(0, pos.getY() - statue().floor()) };
    }

    private void begin(List<ServerPlayer> present)
    {
        acts++;
        setPhase(Phase.ACT);
        for (var player : present)
        {
            if (aloft(player))
            {
                pluck(player);
                return;
            }
        }
        var foe = getTarget() == null ? present.getFirst() : getTarget();
        var choices = new ArrayList<>(List.of(Act.SLAM, Act.SLAM, Act.SWEEP));
        if (worn.size() > 1)
            choices.add(Act.CLAP);
        choices.removeIf(act -> act == lastAct && act != Act.SLAM);
        begin(choices.get(random.nextInt(choices.size())), foe);
    }

    /** Has it do one thing at somebody now. */
    public void begin(Act act, LivingEntity foe)
    {
        if (phase() != Phase.ACT)
            setPhase(Phase.ACT);
        lastAct = act;
        double[] aim = aimAt(foe);
        var near = aim[0] >= 0 ? left : right;
        secondHand = act == Act.SLAM && worn.size() > 1 || act == Act.SWEEP && worn.size() > 2;
        if (act == Act.CLAP)
        {
            for (var arm : List.of(left, right))
            {
                arm.set(act, aim);
                arm.damage = CLAP_DAMAGE;
                arm.after = foe;
            }
        }
        else if (act == Act.SWEEP)
        {
            var arm = random.nextBoolean() ? left : right;
            arm.set(act, new double[] { 0, aim[1], 0 });
            arm.damage = SWEEP_DAMAGE;
        }
        else if (act == Act.PLUCK)
            pluck(foe);
        else
            slam(near, foe, SLAM_DAMAGE);
        sound(VoidHeartSounds.HIGH_SENESCHAL_RAISE, position(), 4);
    }

    private void second(List<ServerPlayer> present)
    {
        secondHand = false;
        var arm = left.rests() ? left : right.rests() ? right : null;
        if (arm != null && !present.isEmpty())
            slam(arm, present.get(random.nextInt(present.size())), SLAM_DAMAGE);
    }

    private void slam(Arm arm, LivingEntity foe, float damage)
    {
        arm.set(Act.SLAM, aimAt(foe));
        arm.damage = damage;
        arm.after = foe;
    }

    private void pluck(LivingEntity foe)
    {
        double[] aim = aimAt(foe);
        var arm = aim[0] >= 0 && left.rests() || !right.rests() ? left : right;
        arm.set(Act.PLUCK, aim);
        arm.damage = PLUCK_DAMAGE;
        arm.after = foe;
    }

    /** Whether somebody flies, which is let nobody here. */
    private static boolean aloft(ServerPlayer player)
    {
        return FlightWatch.flies(player) && !player.hasEffect(MobEffects.SLOW_FALLING);
    }

    private void arm(ServerLevel level, Arm arm)
    {
        if (arm.act == Act.REST)
            return;
        arm.ticks++;
        int t = arm.ticks;
        switch (arm.act)
        {
            case SLAM ->
            {
                if (t <= FOLLOWS && arm.after != null && arm.after.isAlive())
                    arm.aim(floorUnder(level, aimAt(arm.after)));
                if (t == FOLLOWS + 1)
                    WraithStain.under(level, world(arm.aim), (float) SLAM_RADIUS, SLAM_RISE - FOLLOWS, SLAM_FALL + 10);
                if (t == SLAM_RISE)
                    sound(VoidHeartSounds.HIGH_SENESCHAL_FALL, world(arm.aim), 5);
                if (t == SLAM_RISE + SLAM_FALL)
                    land(level, arm, SLAM_RADIUS);
            }
            case SWEEP ->
            {
                if (t == 2)
                {
                    for (double u = -SWEEP_FAR; u <= SWEEP_FAR; u += SWEEP_HALF * 1.6)
                        WraithStain.under(level, world(new double[] { u, arm.aim[1], 0 }), (float) SWEEP_HALF, SWEEP_SET - 4, SWEEP_DRAW / 2);
                }
                if (t == SWEEP_SET)
                    sound(VoidHeartSounds.HIGH_SENESCHAL_SWEEP, position(), 5);
                if (t > SWEEP_SET && t <= SWEEP_SET + SWEEP_DRAW)
                    draw(level, arm, SWEEP_HALF, SWEEP_HIGH, new Vec3(-arm.side, 0.35, 0));
            }
            case CLAP ->
            {
                if (t <= FOLLOWS && arm.after != null && arm.after.isAlive())
                    arm.aim(floorUnder(level, aimAt(arm.after)));
                if (t == FOLLOWS + 1 && arm == left)
                {
                    for (double u = -CLAP_FAR; u <= CLAP_FAR; u += CLAP_HALF * 1.7)
                        WraithStain.under(level, world(new double[] { arm.aim[0] + u, arm.aim[1], arm.aim[2] }), (float) CLAP_HALF, CLAP_SET - FOLLOWS, 14);
                }
                if (t > CLAP_SET && t <= CLAP_SET + CLAP_SHUT)
                    draw(level, arm, CLAP_HALF, CLAP_HIGH, new Vec3(-arm.side * 0.4, 0.3, 0));
                if (t == CLAP_SET + CLAP_SHUT && arm == left)
                {
                    sound(VoidHeartSounds.HIGH_SENESCHAL_STRIKE, world(arm.aim), 6);
                    crumble(level, world(arm.aim), 4);
                }
            }
            case PLUCK ->
            {
                if (t < PLUCK_GO - 3 && arm.after != null && arm.after.isAlive())
                    arm.aim(aimAt(arm.after));
                if (t >= PLUCK_GO && t < PLUCK_GO + PLUCK_GRIP)
                    grab(level, arm);
            }
            default ->
            {
            }
        }
        if (arm.act.ticks > 0 && t >= arm.act.ticks && (arm.act != Act.LAY && arm.act != Act.FOLD))
            arm.set(Act.REST);
    }

    private Vec3 world(double[] local)
    {
        double[] at = statue().at(local[0], local[1], local[2]);
        return new Vec3(at[0], at[1], at[2]);
    }

    /** The way a push in its statue's frame goes in the world. */
    private Vec3 way(double u, double up, double c)
    {
        var along = statue().along();
        var out = statue().direction();
        return new Vec3(along.getStepX() * u + out.getStepX() * c, up, along.getStepZ() * u + out.getStepZ() * c);
    }

    /** Whether no deck stands between somebody and what comes down on them from over their heads. */
    private boolean open(ServerLevel level, LivingEntity foe)
    {
        var head = foe.position().add(0, foe.getBbHeight() * 0.8, 0);
        return level.clip(new ClipContext(head, head.add(0, SHELTER, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, foe)).getType() == HitResult.Type.MISS;
    }

    private void land(ServerLevel level, Arm arm, double radius)
    {
        var at = world(arm.aim);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, UPRIGHT, radius), this::isFoe))
        {
            double x = foe.getX() - at.x, z = foe.getZ() - at.z;
            if (Math.hypot(x, z) > radius || !open(level, foe) || !foe.hurtServer(level, damageSources().mobAttack(this), arm.damage))
                continue;
            var away = new Vec3(x, 0, z).normalize().scale(0.8);
            foe.push(away.x, 0.45, away.z);
            foe.syncVelocity = true;
        }
        crumble(level, at, radius);
        sound(VoidHeartSounds.HIGH_SENESCHAL_STRIKE, at, 6);
    }

    /** Drags its hand on by a tick's way along the floor, striking whatever that takes it through. */
    private void draw(ServerLevel level, Arm arm, double half, double high, Vec3 push)
    {
        double before = arm.wrist(arm.ticks - 1)[0], now = arm.wrist(arm.ticks)[0];
        double low = Math.min(before, now) - half, top = Math.max(before, now) + half;
        var middle = world(new double[] { now, arm.aim[1], arm.aim[2] });
        if (arm.ticks % 2 == 0)
            crumble(level, middle, 2);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(Math.abs(now - before) + half + 2, high + 1, Math.abs(now - before) + half + 2), this::isFoe))
        {
            double[] local = statue().local(foe.getX(), foe.getY(), foe.getZ());
            if (local[0] < low || local[0] > top || Math.abs(local[1] - arm.aim[1]) > half || local[2] < arm.aim[2] - 1.5 || local[2] > arm.aim[2] + high
                    || left.struck.contains(foe) && right.struck.contains(foe) || arm.struck.contains(foe) || !open(level, foe))
                continue;
            // Both hands of a clap tell once between them
            left.struck.add(foe);
            right.struck.add(foe);
            if (!foe.hurtServer(level, damageSources().mobAttack(this), arm.damage))
                continue;
            var thrown = way(push.x, push.y, push.z);
            foe.push(thrown.x, thrown.y, thrown.z);
            foe.syncVelocity = true;
        }
    }

    /** Shuts its hand on whoever flies through it, and throws them down. */
    private void grab(ServerLevel level, Arm arm)
    {
        var at = world(arm.wrist(arm.ticks));
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(PLUCK_REACH), this::isFoe))
        {
            if (!arm.struck.isEmpty() || foe.position().distanceTo(at) > PLUCK_REACH || !foe.hurtServer(level, damageSources().mobAttack(this), arm.damage))
                continue;
            arm.struck.add(foe);
            if (foe instanceof Player player)
                StolenLift.strip(player);
            foe.setDeltaMovement(0, -1.2, 0);
            foe.syncVelocity = true;
            sound(VoidHeartSounds.HIGH_SENESCHAL_STRIKE, at, 4);
        }
    }

    private void crumble(ServerLevel level, Vec3 at, double radius)
    {
        var floor = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!floor.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.2, at.z, (int) (radius * 16), radius * 0.45, 0.2, radius * 0.45, 0.2);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.3, at.z, (int) (radius * 2), radius * 0.4, 0.1, radius * 0.4, 0.02);
    }

    /** Where its arm will lie, or lay, marked along the floor. */
    private void band(ServerLevel level, boolean coming)
    {
        double lane = ArmRamp.LANE + ArmRamp.WIDE / 2.0;
        for (double u = ArmRamp.SHELF_HALF + 2; coming && u <= ArmRamp.FAR + 2; u += 4)
            WraithStain.under(level, world(new double[] { side * u, lane, 0 }), ArmRamp.WIDE / 2F + 0.6F, LAY_TICKS - 4, 6);
    }

    private void dust(ServerLevel level)
    {
        double lane = ArmRamp.LANE + ArmRamp.WIDE / 2.0;
        for (int tread = 0; tread <= ArmRamp.SHELF; tread += 3)
        {
            var at = world(new double[] { ArmRamp.along(tread, side) + 0.5, lane, ArmRamp.SHELF - tread + 1 });
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 6, 1.5, 0.3, 1.5, 0.02);
        }
        sound(VoidHeartSounds.HIGH_SENESCHAL_STRIKE, world(new double[] { side * ArmRamp.FAR, lane, 0 }), 5);
    }

    private void ink(ServerLevel level, int count)
    {
        for (int way : new int[] { 1, -1 })
        {
            var at = world(new double[] { way * 8.5, 11, 52 });
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, count, 1.5, 7, 1.5, 0.04);
        }
    }

    // Its rules

    private void call()
    {
        CourtRule rule;
        if (lastRule == null)
            rule = CourtRule.KNEEL;
        else
        {
            do
                rule = RULES[random.nextInt(RULES.length)];
            while (rule == lastRule);
        }
        call(rule);
    }

    /** Has it call a rule now. */
    public void call(CourtRule rule)
    {
        lastRule = rule;
        entityData.set(DATA_RULE, (byte) rule.ordinal());
        left.set(Act.REST);
        right.set(Act.REST);
        setPhase(Phase.CALL);
        sound(VoidHeartSounds.HIGH_SENESCHAL_CALL, position(), 8);
    }

    private void say(List<ServerPlayer> present)
    {
        if (phaseTicks % OVERLAY_EVERY != 1)
            return;
        for (var player : present)
            player.sendOverlayMessage(Component.translatable(rule().key()).withStyle(net.minecraft.ChatFormatting.ITALIC));
    }

    private void keep(List<ServerPlayer> present)
    {
        conducts.clear();
        refused.clear();
        for (var player : present)
            conducts.put(player.getUUID(), new Conduct(rule(), LightWave.COURT));
        setPhase(Phase.RULE);
        if (rule() == CourtRule.KNOCK)
            right.set(Act.RAISE);
        if (rule() == CourtRule.KNEEL)
            sound(VoidHeartSounds.HIGH_SENESCHAL_LIGHT, position(), 7);
    }

    private static boolean walks(ServerPlayer player)
    {
        return player.getKnownMovement().horizontalDistanceSqr() > 0.0016;
    }

    private void rule(ServerLevel level, List<ServerPlayer> present)
    {
        var rule = rule();
        int t = phaseTicks;
        say(present);
        if (rule == CourtRule.MEASURE && CourtRule.drums(t))
            sound(VoidHeartSounds.HIGH_SENESCHAL_DRUM, position(), 8);
        for (var player : present)
        {
            // Whoever comes in while a rule is kept isn't held to it, nor received for it
            var conduct = conducts.get(player.getUUID());
            if (conduct != null && conduct.tick(t, new Conduct.Seen(far(player), player.isShiftKeyDown(), walks(player), player.isSwinging())))
            {
                refused.add(new Refused(player.getUUID(), t));
                sound(VoidHeartSounds.HIGH_SENESCHAL_REFUSE, player.position(), 2);
            }
        }
        if (rule == CourtRule.KNOCK && left.rests() && t > CourtRule.RAISED && t % 34 == 0 && refused.isEmpty() && !present.isEmpty())
            slam(left, present.get(random.nextInt(present.size())), SLAM_DAMAGE);
        punish(level);
        if (t < rule.ticks || !refused.isEmpty())
            return;
        if (right.act == Act.RAISE)
            right.set(Act.LOWER);
        boolean kept = present.stream().anyMatch(player -> conducts.get(player.getUUID()) instanceof Conduct conduct && !conduct.broke());
        acts = 0;
        setPhase(kept ? Phase.OFFER : Phase.WITHDRAW);
    }

    /** Brings a hand down on whoever broke a rule. */
    private void punish(ServerLevel level)
    {
        if (refused.isEmpty() || phaseTicks < refused.getFirst().at() + REFUSE_EVERY)
            return;
        var arm = left.rests() ? left : right.rests() ? right : null;
        if (arm == null)
            return;
        var player = level.getPlayerByUUID(refused.removeFirst().player());
        if (player != null && isFoe(player) && far(player) < COURT)
            slam(arm, player, REFUSED_DAMAGE);
    }

    // Received

    private void receive(ServerLevel level, List<ServerPlayer> present)
    {
        double run = bow(phaseTicks), before = bow(phaseTicks - 1);
        if (phaseTicks >= BOW_FIRST && (phaseTicks - BOW_FIRST) % BOW_EVERY == 0)
            sound(VoidHeartSounds.HIGH_SENESCHAL_LIGHT, position(), 4);
        for (var player : level.getPlayers(this::isFoe))
        {
            if (player.isShiftKeyDown())
                bowed.put(player.getUUID(), phaseTicks);
            if (run < 0 || !Courts.borne(level, player))
                continue;
            double along = Math.abs(statue().local(player.getX(), player.getY(), player.getZ())[0]) + BOW_LATE * BOW_SPEED;
            if (run < along || before >= along && before >= 0)
                continue;
            if (phaseTicks - bowed.getOrDefault(player.getUUID(), -1000) <= BOW_LATE + BOW_EARLY || !player.hurtServer(level, damageSources().mobAttack(this), BOW_DAMAGE))
                continue;
            // Ground takes nearly half of it as they leave it, and the shelf is ten blocks deep
            var off = way(0, 0.4, 1.5);
            player.push(off.x, off.y, off.z);
            player.syncVelocity = true;
            Courts.setDown(player);
        }
        if (phaseTicks == RECEIVE_TICKS - WARN_TICKS)
            sound(VoidHeartSounds.HIGH_SENESCHAL_CALL, position(), 5);
        if (phaseTicks >= RECEIVE_TICKS)
        {
            withdraw(level);
            setPhase(Phase.WITHDRAW);
        }
    }

    private void withdraw(ServerLevel level)
    {
        Courts.withdraw(level, statue());
        if (layer().act == Act.LAID || layer().act == Act.LAY)
            layer().set(Act.LIFT);
        if (other().act == Act.SHELF || other().act == Act.FOLD)
            other().set(Act.UNFOLD);
        sound(VoidHeartSounds.HIGH_SENESCHAL_LAY, position(), 4);
    }

    // Broken, and on its way

    private void spend(ServerLevel level)
    {
        if (phaseTicks == 1)
        {
            sound(VoidHeartSounds.HIGH_SENESCHAL_BREAK, position(), 8);
            var chest = position().add(0, CHEST_BOX / 2, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, net.voxelindustry.voidheart.common.content.palatine.PalatineContent.STONE.defaultBlockState()),
                    chest.x, chest.y, chest.z, 200, 3, 3, 3, 0.2);
            var from = statue();
            var been = List.copyOf(worn);
            long key = Palatine.key(level.getSeed());
            next = worn.size() >= STATUES ? null : CompletableFuture.supplyAsync(() -> Courts.next(key, from, been));
        }
        if (phaseTicks == WITHDRAWS_AT && (layer().act == Act.LAID || layer().act == Act.LAY))
            withdraw(level);
        if (phaseTicks == LIMP_AT)
        {
            left.set(Act.LIMP);
            right.set(Act.LIMP);
        }
        if (phaseTicks < SPENT_TICKS || next != null && !next.isDone())
            return;
        ink(level, 60);
        Courts.restore(level, statue());
        double[] foot = statue().at(0, STANDS_OUT, 0);
        from = new Vec3(foot[0], foot[1], foot[2]);
        if (next == null)
        {
            comeDown(level);
            return;
        }
        var statue = next.isCompletedExceptionally() ? statue() : next.join();
        next = null;
        double[] there = statue.at(0, AIM_NEAR, 0);
        to = new Vec3(there[0], there[1], there[2]);
        passes = Math.clamp((int) (from.distanceTo(to) / 1.4), 20, PASS_TICKS);
        wear(statue);
        setPhase(Phase.PASS);
        setPos(from);
        sound(VoidHeartSounds.HIGH_SENESCHAL_PASS, from, 5);
    }

    private void pass(ServerLevel level)
    {
        double t = Math.min(1, (double) phaseTicks / passes);
        var at = from.lerp(to, t);
        setPos(at);
        if (phaseTicks % 2 == 0)
            WraithStain.under(level, at, 2.6F, 4, 10);
        if (phaseTicks >= passes)
        {
            acts = 0;
            setPhase(Phase.WAIT);
        }
    }

    // Come down, it stands

    private void comeDown(ServerLevel level)
    {
        var at = from;
        double floor = GisantStations.footing(ground, at.x, at.y, at.z);
        setPhase(Phase.GATHER);
        setPos(at.x, Double.isNaN(floor) ? at.y : floor, at.z);
        turn(statue().yaw());
        WraithStain.under(level, position(), 4, GATHER_TICKS / 2, GATHER_TICKS / 2);
        sound(VoidHeartSounds.HIGH_SENESCHAL_WAKE, position(), 6);
    }

    /** Skips to where it stands. */
    public void standNow(ServerLevel level)
    {
        if (!phase().worn())
            return;
        Courts.restore(level, statue());
        double[] foot = statue().at(0, STANDS_OUT, 0);
        from = new Vec3(foot[0], foot[1], foot[2]);
        setHealth(Math.min(getHealth(), getMaxHealth() * BREAKS[STATUES - 1]));
        while (worn.size() < STATUES)
            worn.add(statue());
        comeDown(level);
    }

    /** Called up out of any court, by an egg or a command, it has no statue to wear and only ever stands. */
    private void standHere(ServerLevel level)
    {
        float yaw = getYRot();
        entityData.set(DATA_SEAT, blockPosition());
        while (worn.size() < STATUES)
            worn.add(statue());
        setHealth(getMaxHealth() * BREAKS[STATUES - 1]);
        from = position();
        comeDown(level);
        turn(yaw);
    }

    private void stand(ServerLevel level, List<ServerPlayer> present)
    {
        var foe = getTarget();
        restTicks = Math.max(0, restTicks - 1);
        switch (phase())
        {
            case GATHER ->
            {
                if (phaseTicks >= GATHER_TICKS)
                    setPhase(Phase.STRIDE);
            }
            case STRIDE ->
            {
                if (foe != null)
                    stride(foe);
            }
            case REAP ->
            {
                if (foe != null && phaseTicks < REAP_WINDUP - 6)
                    face(foe);
                if (phaseTicks == REAP_WINDUP)
                    sound(VoidHeartSounds.HIGH_SENESCHAL_SWEEP, position(), 3);
                if (phaseTicks > REAP_WINDUP && phaseTicks <= REAP_WINDUP + REAP_TICKS)
                    reap(level);
                if (phaseTicks >= REAP_WINDUP + REAP_TICKS + REAP_REST)
                    rest();
            }
            case LINE -> line(level, foe);
            case BOW -> bow(level, present);
            case FALTER ->
            {
                if (phaseTicks >= FALTER_TICKS)
                    rest();
            }
            default ->
            {
            }
        }
    }

    private void rest()
    {
        restTicks = 14;
        setPhase(Phase.STRIDE);
    }

    private void face(LivingEntity foe)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-(foe.getX() - getX()), foe.getZ() - getZ()));
        turn(Mth.approachDegrees(getYRot(), yaw, TURN));
    }

    private void stride(LivingEntity foe)
    {
        face(foe);
        double far = far(foe);
        if (far > REAP_REACH * 0.55)
        {
            var step = GisantStations.step(ground, getX(), getY(), getZ(), foe.getX(), foe.getZ(), STRIDE);
            if (step != null)
            {
                walked += Math.hypot(step[0] - getX(), step[2] - getZ());
                setPos(step[0], step[1], step[2]);
                if (walked > 2.6)
                {
                    walked = 0;
                    sound(sounds().step(), position(), 2);
                }
            }
        }
        if (restTicks > 0 || phaseTicks < 8)
            return;
        if (attacks >= STAND_ATTACKS)
        {
            attack(Phase.BOW);
            // Its bow is none of the round it ends
            attacks = 0;
        }
        else if (far < REAP_REACH - 1.5)
            attack(random.nextInt(4) == 0 ? Phase.LINE : Phase.REAP);
        else if (phaseTicks > 50 && far < LINE_LONG)
            attack(Phase.LINE);
    }

    /** Has it work one of what it does standing, now. */
    public void attack(Phase phase)
    {
        // Seated it has only its arms
        if (phase().worn() || phase() == Phase.GATHER)
            return;
        attacks++;
        struck.clear();
        setPhase(phase);
        sound(phase == Phase.BOW ? VoidHeartSounds.HIGH_SENESCHAL_CALL : VoidHeartSounds.HIGH_SENESCHAL_RAISE, position(), 3);
        if (phase != Phase.LINE || !(level() instanceof ServerLevel level))
            return;
        if (getTarget() != null)
            turn((float) Math.toDegrees(Math.atan2(-(getTarget().getX() - getX()), getTarget().getZ() - getZ())));
        var ahead = Vec3.directionFromRotation(0, getYRot());
        for (double far = 3; far <= LINE_LONG; far += LINE_HALF * 1.5)
            WraithStain.under(level, position().add(ahead.scale(far)), (float) LINE_HALF, LINE_WINDUP, (int) (far / LINE_LONG * LINE_TICKS) + 4);
    }

    private void reap(ServerLevel level)
    {
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REAP_REACH, 2, REAP_REACH), this::isFoe))
        {
            var to = foe.position().subtract(position()).multiply(1, 0, 1);
            double turned = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z)) - getYRot());
            if (struck.contains(foe) || to.length() > REAP_REACH || foe.getY() > getY() + 4 || to.length() > 1.5 && !StaffForms.reaps(phaseTicks, turned) || !clear(level, foe))
                continue;
            struck.add(foe);
            if (!foe.hurtServer(level, damageSources().mobAttack(this), REAP_DAMAGE))
                continue;
            var away = to.normalize().scale(0.9);
            foe.push(away.x, 0.35, away.z);
            foe.syncVelocity = true;
        }
    }

    private boolean clear(ServerLevel level, LivingEntity foe)
    {
        return level.clip(new ClipContext(position().add(0, 2.5, 0), foe.position().add(0, foe.getBbHeight() / 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    private void line(ServerLevel level, @Nullable LivingEntity target)
    {
        int into = phaseTicks - LINE_WINDUP;
        if (into == 0)
            sound(VoidHeartSounds.HIGH_SENESCHAL_STRIKE, position(), 4);
        if (into > 0 && into <= LINE_TICKS)
        {
            var ahead = Vec3.directionFromRotation(0, getYRot());
            double low = LINE_LONG * (into - 1) / LINE_TICKS, high = LINE_LONG * into / LINE_TICKS;
            for (double far = low; far < high; far += 0.7)
            {
                var at = position().add(ahead.scale(far + 2));
                level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.4, at.z, 10, 0.7, 1.4, 0.7, 0.08);
            }
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LINE_LONG + 2, 2, LINE_LONG + 2), this::isFoe))
            {
                var to = foe.position().subtract(position());
                double along = to.x * ahead.x + to.z * ahead.z - 2, across = Math.abs(-to.x * ahead.z + to.z * ahead.x);
                if (struck.contains(foe) || along < low - 1 || along > high || across > LINE_HALF || Math.abs(to.y) > 4 || !clear(level, foe))
                    continue;
                struck.add(foe);
                if (foe.hurtServer(level, damageSources().mobAttack(this), LINE_DAMAGE))
                {
                    foe.push(0, 0.8, 0);
                    foe.syncVelocity = true;
                }
            }
        }
        if (into >= LINE_TICKS + LINE_REST)
            rest();
    }

    /** It bows, and everyone near is to kneel as its light goes out and to stand as it comes back. */
    private void bow(ServerLevel level, List<ServerPlayer> present)
    {
        int into = phaseTicks - LINE_WINDUP;
        var wave = LightWave.STANDING;
        entityData.set(DATA_RULE, (byte) CourtRule.KNEEL.ordinal());
        say(present);
        if (into == 0)
        {
            conducts.clear();
            for (var player : present)
            {
                if (far(player) < wave.reach())
                    conducts.put(player.getUUID(), new Conduct(CourtRule.KNEEL, wave));
            }
            sound(VoidHeartSounds.HIGH_SENESCHAL_LIGHT, position(), 4);
        }
        if (into < 0)
            return;
        for (var player : present)
        {
            var conduct = conducts.get(player.getUUID());
            if (conduct == null || !conduct.tick(into, new Conduct.Seen(far(player), player.isShiftKeyDown(), walks(player), player.isSwinging()))
                    || !player.hurtServer(level, damageSources().mobAttack(this), UNBOWED_DAMAGE))
                continue;
            var away = player.position().subtract(position()).multiply(1, 0, 1).normalize();
            player.push(away.x, 0.4, away.z);
            player.syncVelocity = true;
        }
        if (into < wave.ticks() + 6)
            return;
        // Whoever walked out of the light's way hasn't bowed either, but nobody waits for one who is gone
        var bowing = present.stream().map(player -> conducts.get(player.getUUID())).filter(java.util.Objects::nonNull).toList();
        boolean kept = !bowing.isEmpty() && bowing.stream().allMatch(Conduct::completed) && conducts.values().stream().noneMatch(Conduct::broke);
        if (!kept)
        {
            rest();
            return;
        }
        setPhase(Phase.FALTER);
        sound(VoidHeartSounds.HIGH_SENESCHAL_BREAK, position(), 4);
    }

    // Blows

    private void limbs(ServerLevel level)
    {
        for (var arm : List.of(left, right))
        {
            if (!limbsOut())
            {
                if (arm.hand != null)
                    arm.hand.discard();
                arm.hand = null;
                continue;
            }
            double[] wrist = arm.wrist(arm.ticks);
            var at = world(new double[] { wrist[0], wrist[1], Math.max(0, wrist[2] - HAND_TALL / 2) });
            if (arm.hand == null || arm.hand.isRemoved())
                arm.hand = makePart(level, arm == left ? LEFT : RIGHT, HAND_WIDE, HAND_TALL, at);
            arm.hand.setPos(at);
        }
    }

    @Override
    protected boolean limbsOut()
    {
        return switch (phase())
        {
            case HOLD, ACT, CALL, RULE, OFFER, RECEIVE, WITHDRAW -> isAlive();
            default -> false;
        };
    }

    @Override
    public boolean isPickable()
    {
        return super.isPickable() && phase() != Phase.PASS && phase() != Phase.WAIT;
    }

    private @Nullable Arm struckHand;

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        struckHand = slot == LEFT ? left : right;
        try
        {
            return hurtServer(level, source, damage);
        }
        finally
        {
            struckHand = null;
        }
    }

    private float share()
    {
        if (struckHand != null)
            return lies(struckHand.act, struckHand.ticks) ? LAID_SHARE : HAND_SHARE;
        return switch (phase())
        {
            case RECEIVE -> OPEN_SHARE;
            case ARRIVE, SPENT, PASS, WAIT, GATHER -> 0;
            case FALTER -> FALTER_SHARE;
            case STRIDE, REAP, LINE, BOW -> 1;
            default -> SHUT_SHARE;
        };
    }

    /** Its foe is whoever its gaze picks among the players come before it, never a creature that struck it, which its strides and forms would turn to. */
    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        if (target == null || target instanceof ServerPlayer)
            super.setTarget(target);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        float share = share();
        if (share <= 0)
            return false;
        float told = damage * share;
        if (!phase().worn())
            return super.hurtServer(level, source, told);
        // Whoever joins with this blow is counted first, as they change how much health it has
        if (source.getEntity() instanceof ServerPlayer player && !player.isSpectator())
            FightParties.engage(this, player);
        // However hard it is struck, one statue breaks at a time
        float least = getMaxHealth() * BREAKS[Math.min(worn.size(), STATUES) - 1];
        boolean hurt = super.hurtServer(level, source, Math.max(0.01F, Math.min(told, getHealth() - least + 0.01F)));
        if (hurt && getHealth() <= least + 0.05F && phase().worn() && phase() != Phase.SPENT)
            breakStatue();
        return hurt;
    }

    /** Breaks the statue it wears now. */
    public void breakStatue()
    {
        if (!phase().worn() || phase() == Phase.SPENT || phase() == Phase.PASS || phase() == Phase.WAIT)
            return;
        setHealth(Math.min(getHealth(), getMaxHealth() * BREAKS[Math.min(worn.size(), STATUES) - 1]));
        refused.clear();
        setPhase(Phase.SPENT);
    }

    /** Has it lay its arm down now. */
    public void receiveNow()
    {
        if (!phase().worn() || phase() == Phase.SPENT || phase() == Phase.PASS || phase() == Phase.WAIT || phase() == Phase.RECEIVE)
            return;
        left.set(Act.REST);
        right.set(Act.REST);
        refused.clear();
        setPhase(Phase.OFFER);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel && dead)
            bossEvent.setVisible(false);
    }

    @Override
    protected void fell(ServerLevel level, Set<UUID> fighters)
    {
        var all = new HashSet<>(fighters);
        all.addAll(party.participants());
        PalatineBosses.fell(level.getServer(), PalatineBoss.SENESCHAL, all);
        PalatineBosses.leave(level, PalatineBoss.SENESCHAL, phase().worn() ? world(new double[] { 0, STANDS_OUT, 0 }) : position(), getYRot(), DEATH_TICKS);
        Courts.fell(level);
    }

    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (deathTime % 2 == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + STAND_TALL * 0.5, getZ(), 8, 1, STAND_TALL * 0.3, 1, 0.03);
        if (deathTime >= DEATH_TICKS && !isRemoved())
        {
            level.broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason)
    {
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player)
    {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    /** Which side its arm lies down at, 1 or -1. */
    public int laidSide()
    {
        return side;
    }

    /** How many statues it has worn, the one it wears counted. */
    public int statuesWorn()
    {
        return worn.size();
    }
}
