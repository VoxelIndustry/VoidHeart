package net.voxelindustry.voidheart.common.content.palatine.quickening;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickPart.State;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.util.PlayerPull;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.common.world.palatine.SeatFoot;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningBalance.*;
import static net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningForms.*;

/**
 * What grows at the Seat's foot, in a crystal hung over the dais. Every wave of the halls' breath sets a limb of it hard and starts another; one cut away while
 * it is soft makes its crystal open, the only time it can be hurt. With all five hard it is whole, and {@link Quickenings} has everyone gone. Never saved.
 */
public class Quickening extends PalatineKeeper implements PartyBoss
{
    private static final EntityDataAccessor<Byte>       DATA_PHASE = SynchedEntityData.defineId(Quickening.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer>    DATA_MOVE  = SynchedEntityData.defineId(Quickening.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer>    DATA_LIMBS = SynchedEntityData.defineId(Quickening.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc>  DATA_AIM   = SynchedEntityData.defineId(Quickening.class, EntityDataSerializers.VECTOR3);

    private static final int MOVE_BITS = 15, HARD = 16, COUNT = 32;
    /** How long a limb gives those striking it, as a creature would. */
    private static final int GRACE = 10;
    private static final double EDGE = 2.5;

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private final FightParty party = new FightParty();
    private final Set<UUID> cutters = new HashSet<>();
    private QuickeningGrowth growth;

    private @Nullable Vec3 home;
    private boolean stray;
    private int phaseTicks, moveTicks, empty, rest, done;
    private QuickeningMove last = QuickeningMove.SPLINTERS;
    private float gaped, softLeft, softBlow;
    private int softStruck;
    private @Nullable KeeperPart soft;

    /** Client only: when what it does, its move and each limb last changed, by its own tick count, and what each limb was before. */
    private int phaseChanged, moveChanged, limbsBefore;
    private QuickeningPhase phaseNow = QuickeningPhase.SLEEP, phaseWas = QuickeningPhase.SLEEP;
    private final int[] limbChanged = new int[QuickPart.values().length];
    private final State[] limbWas = { State.ABSENT, State.ABSENT, State.ABSENT, State.ABSENT, State.ABSENT };

    public Quickening(EntityType<? extends Quickening> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        growth = new QuickeningGrowth(random.nextLong());
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, SLAM_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) 0);
        builder.define(DATA_MOVE, 0);
        builder.define(DATA_LIMBS, 0);
        builder.define(DATA_AIM, new Vector3f());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide())
            return;
        if (DATA_PHASE.equals(key))
        {
            phaseChanged = tickCount;
            phaseWas = phaseNow;
            phaseNow = phase();
        }
        else if (DATA_MOVE.equals(key))
            moveChanged = tickCount;
        else if (DATA_LIMBS.equals(key))
        {
            int packed = entityData.get(DATA_LIMBS);
            for (var part : QuickPart.values())
            {
                if (part.in(packed) == part.in(limbsBefore))
                    continue;
                limbChanged[part.ordinal()] = tickCount;
                limbWas[part.ordinal()] = part.in(limbsBefore);
            }
            limbsBefore = packed;
        }
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.QUICKENING;
    }

    // What it is, on both sides

    public QuickeningPhase phase()
    {
        return QuickeningPhase.of(entityData.get(DATA_PHASE));
    }

    private void setPhase(QuickeningPhase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    public float phaseTime(float partialTicks)
    {
        return level().isClientSide() ? tickCount - phaseChanged + partialTicks : phaseTicks;
    }

    /** The move it is at, or null between two. */
    public @Nullable QuickeningMove move()
    {
        int move = entityData.get(DATA_MOVE) & MOVE_BITS;
        return move == 0 ? null : QuickeningMove.values()[Math.min(move, QuickeningMove.values().length) - 1];
    }

    /** Whether the limb that move is done with is hard, as it was when it began. */
    public boolean isHardMove()
    {
        return (entityData.get(DATA_MOVE) & HARD) != 0;
    }

    public float moveTime(float partialTicks)
    {
        return level().isClientSide() ? tickCount - moveChanged + partialTicks : moveTicks;
    }

    /** Where its move goes: the claw's mark, or in x the bearing the blade starts from. */
    public Vec3 aim()
    {
        return new Vec3(entityData.get(DATA_AIM));
    }

    public State limb(QuickPart part)
    {
        return part.in(entityData.get(DATA_LIMBS));
    }

    /** Client only: how long a limb has been as it is, in ticks. */
    public float limbTime(QuickPart part, float partialTicks)
    {
        return tickCount - limbChanged[part.ordinal()] + partialTicks;
    }

    /** Client only: what a limb was before it became what it is. */
    public State limbBefore(QuickPart part)
    {
        return limbWas[part.ordinal()];
    }

    /** Client only: what it was at before what it is at now. */
    public QuickeningPhase phaseBefore()
    {
        return phaseWas;
    }

    /** Where a limb touches the floor at rest, from its middle. */
    public Vec3 restOf(QuickPart part)
    {
        return Vec3.directionFromRotation(0, getYRot() + part.bearing()).scale(QuickPart.OUT);
    }

    public boolean isAwake()
    {
        return phase() != QuickeningPhase.SLEEP;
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
        return deathTime > 0 ? Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1) : 1;
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, TALL * 0.55, 0);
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

    @Override
    protected boolean limbsOut()
    {
        return phase() == QuickeningPhase.HANG && isAlive();
    }

    @Override
    public boolean isFoe(Entity entity)
    {
        return super.isFoe(entity);
    }

    /** Everything it is hangs further out than its own box. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < 256 * 256;
    }

    // Where it hangs

    /** Where its box stands as it hangs over the dais. */
    static Vec3 place()
    {
        return new Vec3(SeatFoot.middleX() + 0.5, SeatFoot.FLOOR + HANG, SeatFoot.middleZ() + 0.5);
    }

    private void settle()
    {
        stray = level().dimension() != VoidPalatine.WORLD_KEY || !SeatFoot.holds(getX(), getY(), getZ());
        home = stray ? position() : new Vec3(SeatFoot.middleX() + 0.5, SeatFoot.FLOOR, SeatFoot.middleZ() + 0.5);
        if (stray)
            return;
        // Its back to the Seat
        turn(PalatineSeat.quarter(Palatine.key(((ServerLevel) level()).getSeed())) * 90);
    }

    private void turn(float yaw)
    {
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    /** The height of the floor under it. */
    private double floor()
    {
        return home == null ? getY() - HANG : home.y;
    }

    /** What somebody at a place stands on: the floor, or the dais. */
    private double under(double x, double z)
    {
        boolean dais = !stray && home != null && Math.abs(x - home.x) < SeatFoot.DAIS + 0.5 && Math.abs(z - home.z) < SeatFoot.DAIS + 0.5;
        return floor() + (dais ? SeatFoot.DAIS_TALL : 0);
    }

    private boolean isOverFloor(Vec3 at, double in)
    {
        return stray || home == null || SeatFoot.floor(at.x - home.x, at.z - home.z, in);
    }

    @Override
    public void tick()
    {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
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

    private double far(Entity entity)
    {
        return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ());
    }

    /** The way to somebody, in degrees to the right of where it faces. */
    private double bearing(Vec3 at)
    {
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(at.x - getX()), at.z - getZ())) - getYRot());
    }

    // Its days

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (home == null)
            settle();
        phaseTicks++;
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        bossEvent.setVisible(isAwake());
        var about = stray ? level.getPlayers(player -> !player.isSpectator() && player.position().distanceTo(home) < 100) : Quickenings.present(level);
        empty = about.stream().noneMatch(LivingEntity::isAlive) ? empty + 1 : 0;
        // Whole, it still throws everyone out and shuts the doors, whether anyone is there to see it
        if (empty > EMPTY_TICKS && phase() != QuickeningPhase.FINISHED)
        {
            discard();
            return;
        }
        double wanted = floor() + (phase() == QuickeningPhase.GAPE ? SUNK : HANG);
        setPos(getX(), getY() + Mth.clamp(wanted - getY(), -SINK, SINK), getZ());
        var foes = about.stream().filter(this::isFoe).toList();
        setTarget(foes.isEmpty() ? null : FightParties.target(this, foes));

        long key = Palatine.key(level.getSeed());
        double along = PalatineBreath.along(key, getX(), getZ()), now = PalatineBreath.seconds(level.getGameTime(), 0);
        if (isAwake() && PalatineBreath.reaches(along, now - 0.05, now))
            breath();
        switch (phase())
        {
            case SLEEP ->
            {
                if (foes.stream().anyMatch(player -> far(player) < WAKE_NEAR))
                    wake();
            }
            case HANG -> hang(level, foes);
            case GAPE ->
            {
                if (phaseTicks >= GAPE_TICKS)
                    shut();
            }
            case FINISHED ->
            {
                if (phaseTicks >= FINISH_TICKS)
                {
                    if (!stray)
                        Quickenings.finish(level);
                    discard();
                }
            }
        }
    }

    private double breathed()
    {
        return PalatineBreath.phase(PalatineBreath.along(Palatine.key(((ServerLevel) level()).getSeed()), getX(), getZ()), PalatineBreath.seconds(level().getGameTime(), 0));
    }

    private void say(SoundEvent sound)
    {
        sound(sound, heart(1), 6);
    }

    public void wake()
    {
        if (phase() != QuickeningPhase.SLEEP)
            return;
        say(VoidHeartSounds.QUICKENING_WAKE);
        rest = REST_TICKS * 2;
        setPhase(QuickeningPhase.HANG);
        if (breathed() < LATEST)
            sprout();
    }

    /** Starts growing its next limb. */
    private void sprout()
    {
        var part = growth.sprout();
        if (part == null || !(level() instanceof ServerLevel level))
            return;
        entityData.set(DATA_LIMBS, growth.packed());
        softLeft = SOFT_HEALTH * (1 + SOFT_PER_MATE * Math.max(0, party.participants().size() - 1));
        softBlow = 0;
        var at = restOf(part);
        soft = makePart(level, part.ordinal(), SOFT_WIDE, SOFT_TALL, new Vec3(getX() + at.x, under(getX() + at.x, getZ() + at.z), getZ() + at.z));
        sound(VoidHeartSounds.QUICKENING_SPROUT, soft.position(), 5);
    }

    private void letGoOfSoft()
    {
        if (soft != null)
            soft.discard();
        soft = null;
    }

    /** A wave of the halls' breath passes: what is soft sets, and the next begins. */
    public void breath()
    {
        if (phase() != QuickeningPhase.HANG && phase() != QuickeningPhase.GAPE)
            return;
        var set = growth.wave();
        letGoOfSoft();
        entityData.set(DATA_LIMBS, growth.packed());
        if (set != null)
            sound(VoidHeartSounds.QUICKENING_SET, position().add(restOf(set)), 6);
        if (growth.isWhole())
            finish();
        else if (phase() == QuickeningPhase.HANG)
            sprout();
    }

    /** The limb it is growing is cut away, and its crystal opens. */
    public void cut()
    {
        var part = growth.cut();
        if (part == null || !(level() instanceof ServerLevel level))
            return;
        var at = position().add(restOf(part));
        letGoOfSoft();
        entityData.set(DATA_LIMBS, growth.packed());
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, floor() + 2, at.z, 60, 1.6, 1.4, 1.6, 0.08);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.SHARD.defaultBlockState()), at.x, floor() + 2, at.z, 60, 1.6, 1.4, 1.6, 0.2);
        sound(VoidHeartSounds.QUICKENING_CUT, at, 6);
        gape();
    }

    public void gape()
    {
        endMove();
        gaped = 0;
        say(VoidHeartSounds.QUICKENING_OPEN);
        setPhase(QuickeningPhase.GAPE);
    }

    private void shut()
    {
        say(VoidHeartSounds.QUICKENING_SHUT);
        rest = REST_TICKS;
        setPhase(QuickeningPhase.HANG);
        if (breathed() < LATEST)
            sprout();
    }

    /** It is whole. */
    public void finish()
    {
        if (phase() == QuickeningPhase.FINISHED)
            return;
        endMove();
        letGoOfSoft();
        int all = 0;
        for (var part : QuickPart.values())
            all = part.with(all, State.HARD);
        entityData.set(DATA_LIMBS, all);
        say(VoidHeartSounds.QUICKENING_WHOLE);
        setPhase(QuickeningPhase.FINISHED);
    }

    /** Has it grow a limb now and keep it, for review. */
    public void keep(QuickPart part)
    {
        if (phase() == QuickeningPhase.SLEEP)
            wake();
        // It would keep another in its place
        if (limb(part) == QuickPart.State.HARD)
            return;
        if (growth.soft() != null && growth.soft() != part)
            growth.cut();
        letGoOfSoft();
        growth.prefer(part);
        growth.sprout();
        growth.wave();
        entityData.set(DATA_LIMBS, growth.packed());
    }

    /** Has it grow a limb now, in place of whatever it was growing, for review. */
    public void grow(QuickPart part)
    {
        if (phase() == QuickeningPhase.SLEEP)
            wake();
        if (growth.soft() == part)
            return;
        growth.cut();
        letGoOfSoft();
        growth.prefer(part);
        sprout();
    }

    // Its moves

    private void hang(ServerLevel level, List<ServerPlayer> foes)
    {
        var move = move();
        if (move == null)
        {
            if (--rest <= 0 && !foes.isEmpty())
                attack(next(growth, last, done, new java.util.Random(random.nextLong())));
            return;
        }
        moveTicks++;
        act(level, move, isHardMove(), foes);
        if (moveTicks >= move.ticks(isHardMove()))
            endMove();
    }

    private void endMove()
    {
        rest = Math.max(12, REST_TICKS - growth.hard() * REST_PER_HARD);
        if (move() != null)
            entityData.set(DATA_MOVE, entityData.get(DATA_MOVE) & -COUNT);
    }

    /** Has it do one of its moves now. */
    public void attack(QuickeningMove move)
    {
        if (phase() == QuickeningPhase.GAPE)
            shut();
        boolean hard = false;
        for (var part : QuickPart.values())
            hard |= part.move() == move && growth.state(part) == State.HARD;
        last = move;
        done++;
        moveTicks = 0;
        if (move == QuickeningMove.SWEEP)
        {
            // From well round to whoever it goes for, so that they see it come
            float start = getTarget() == null ? 90 : (float) bearing(getTarget().position()) - 150;
            entityData.set(DATA_AIM, new Vector3f(start, 0, 0));
        }
        entityData.set(DATA_MOVE, (entityData.get(DATA_MOVE) & -COUNT) + COUNT | move.ordinal() + 1 | (hard ? HARD : 0));
        sound(switch (move)
        {
            case SPLINTERS -> VoidHeartSounds.QUICKENING_SHAKE;
            case CLAW, SWEEP -> VoidHeartSounds.QUICKENING_RAISE;
            case GALE -> VoidHeartSounds.QUICKENING_DRAW;
            case HANDS -> VoidHeartSounds.QUICKENING_REACH;
            case COIL -> VoidHeartSounds.QUICKENING_COIL;
        }, heart(1), 5);
    }

    private static float told(float damage, boolean hard)
    {
        return hard ? damage : damage * SOFT_BLOW;
    }

    private void act(ServerLevel level, QuickeningMove move, boolean hard, List<ServerPlayer> foes)
    {
        switch (move)
        {
            case SPLINTERS ->
            {
                if (QuickeningForms.marks(move, moveTicks, true))
                    marks(level, foes, false, 4 + growth.hard() / 2, 3.4, SPLINTER_DAMAGE);
            }
            case HANDS ->
            {
                if (QuickeningForms.marks(move, moveTicks, hard))
                    marks(level, foes, true, hard ? 5 : 3, 3, told(HAND_DAMAGE, hard));
            }
            case CLAW -> claw(level, hard);
            case GALE -> gale(level, hard, foes);
            case COIL ->
            {
                for (var player : foes)
                {
                    if (coils(moveTicks, hard, far(player)))
                        trip(level, player, told(COIL_DAMAGE, hard), 0.2);
                }
            }
            case SWEEP ->
            {
                if (moveTicks == SWEEP_FROM)
                    say(VoidHeartSounds.QUICKENING_SWEEP);
                for (var player : foes)
                {
                    if (far(player) > SWEEP_NEAR && far(player) < SWEEP_FAR && sweeps(moveTicks, hard, bearing(player.position()) - aim().x))
                        trip(level, player, told(SWEEP_DAMAGE, hard), 0.7);
                }
            }
        }
    }

    /** Something passes along the floor under somebody, unless they are off it. */
    private void trip(ServerLevel level, ServerPlayer player, float damage, double out)
    {
        double over = player.getY() - under(player.getX(), player.getZ());
        if (over < OVER && over > -1.5 && player.hurtServer(level, damageSources().mobAttack(this), damage))
            throwOff(player, position(), out, 0.35);
    }

    private static void throwOff(LivingEntity foe, Vec3 middle, double out, double up)
    {
        var away = foe.position().subtract(middle).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        foe.push(away.x * out, up, away.z * out);
        foe.syncVelocity = true;
    }

    private void marks(ServerLevel level, List<ServerPlayer> foes, boolean hands, int count, double spread, float damage)
    {
        for (var player : foes)
        {
            // The first where they are about to be
            var at = player.position().add(player.getKnownMovement().multiply(1, 0, 1).scale(MARK_TICKS * 0.6));
            for (double[] by : scatter(random.nextLong(), count, spread))
            {
                var mark = new Vec3(at.x + by[0], 0, at.z + by[1]);
                if (!isOverFloor(mark, EDGE))
                    continue;
                mark = new Vec3(mark.x, under(mark.x, mark.z), mark.z);
                if (level.getBlockState(BlockPos.containing(mark.x, mark.y + 0.5, mark.z)).isAir() || !isPlanned(level, BlockPos.containing(mark.x, mark.y + 0.5, mark.z)))
                    QuickeningMark.at(level, this, mark, hands, damage);
            }
        }
    }

    private boolean isPlanned(ServerLevel level, BlockPos pos)
    {
        return !stray && !PalatinePlans.materialAt(Palatine.key(level.getSeed()), pos.getX(), pos.getY(), pos.getZ()).isAir();
    }

    /** Breaks whatever players set where one of its blows lands, so that no wall of theirs outlasts it. */
    void clearAt(ServerLevel level, Vec3 at, int radius)
    {
        if (stray || !level.getGameRules().get(GameRules.MOB_GRIEFING))
            return;
        var middle = BlockPos.containing(at.x, at.y + 0.5, at.z);
        for (var pos : BlockPos.betweenClosed(middle.offset(-radius, 0, -radius), middle.offset(radius, 3, radius)))
        {
            var state = level.getBlockState(pos);
            if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0 && !isPlanned(level, pos))
                level.destroyBlock(pos, true, this);
        }
    }

    private void claw(ServerLevel level, boolean hard)
    {
        if (moveTicks == AIMED)
        {
            var foe = getTarget();
            var way = foe == null ? restOf(QuickPart.CLAW) : foe.position().subtract(position()).multiply(1, 0, 1);
            way = way.lengthSqr() < 0.01 ? restOf(QuickPart.CLAW) : way;
            var at = position().add(way.normalize().scale(reach(way.length())));
            entityData.set(DATA_AIM, new Vec3(at.x, under(at.x, at.z), at.z).toVector3f());
        }
        var mark = aim();
        if (moveTicks == SLAM)
        {
            sound(VoidHeartSounds.QUICKENING_SLAM, mark, 5);
            clearAt(level, mark, 2);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.STONE.defaultBlockState()), mark.x, mark.y + 0.2, mark.z, 60, 1.8, 0.1, 1.8, 0.2);
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(mark, mark).inflate(SLAM_RADIUS + 1, 3, SLAM_RADIUS + 1), this::isFoe))
            {
                if (Math.hypot(foe.getX() - mark.x, foe.getZ() - mark.z) <= SLAM_RADIUS && foe.hurtServer(level, damageSources().mobAttack(this), told(SLAM_DAMAGE, hard)))
                    throwOff(foe, mark, 0.6, 0.4);
            }
        }
        if (!hard || !rakes(moveTicks))
            return;
        if (moveTicks == RAKE_FROM + 1)
            sound(VoidHeartSounds.QUICKENING_SWEEP, mark, 4);
        double reach = Math.hypot(mark.x - getX(), mark.z - getZ()), at = bearing(mark);
        for (var player : level.getPlayers(this::isFoe))
        {
            if (Math.abs(far(player) - reach) < RAKE_HALF && rakesOver(moveTicks, Mth.wrapDegrees(bearing(player.position()) - at)))
                trip(level, player, RAKE_DAMAGE, 0.5);
        }
    }

    private void gale(ServerLevel level, boolean hard, List<ServerPlayer> foes)
    {
        if (moveTicks == GALE_FROM)
            say(VoidHeartSounds.QUICKENING_GALE);
        for (var player : foes)
        {
            double blows = QuickeningForms.gale(moveTicks, hard, far(player));
            if (blows <= 0 || isSheltered(level, player))
                continue;
            if (player.isFallFlying() || player.getAbilities().flying)
                StolenLift.strip(player);
            var away = player.position().subtract(position()).multiply(1, 0, 1);
            PlayerPull.toward(player, player.position().add(away.lengthSqr() < 0.01 ? restOf(QuickPart.ARMS) : away.normalize().scale(10)), GALE_PUSH * blows * (hard ? 1 : 0.8));
            if (moveTicks % GALE_EVERY == 0)
                player.hurtServer(level, damageSources().mobAttack(this), told(GALE_DAMAGE, hard));
        }
    }

    /** Whether something stands between somebody and its beating wings. */
    public boolean isSheltered(ServerLevel level, Player player)
    {
        var eye = player.getEyePosition();
        return level.clip(new ClipContext(new Vec3(getX(), eye.y, getZ()), eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
    }

    /** So many ticks went by where it no longer runs, with nobody before it. */
    void leftBehind(int ticks)
    {
        empty += ticks;
        if (empty <= EMPTY_TICKS)
            return;
        if (phase() == QuickeningPhase.FINISHED && !stray && level() instanceof ServerLevel level)
            Quickenings.finish(level);
        discard();
    }

    // Blows

    private void joins(DamageSource source)
    {
        var by = source.getEntity() instanceof OwnableEntity owned && owned.getOwner() instanceof Player owner ? owner : source.getEntity();
        if (by instanceof ServerPlayer player && !player.isSpectator())
        {
            cutters.add(player.getUUID());
            FightParties.engage(this, player);
        }
    }

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        if (phase() != QuickeningPhase.HANG || soft == null || growth.soft() == null || growth.soft().ordinal() != slot || damage <= 0 || source.getEntity() == this)
            return false;
        // Nothing that shelters where it can't come reaches its limbs either
        if (DisruptionFields.shelters(source.getEntity()) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        boolean graced = tickCount - softStruck < GRACE;
        float told = graced ? damage - softBlow : damage;
        if (told <= 0)
            return false;
        if (!graced)
            softStruck = tickCount;
        softBlow = damage;
        joins(source);
        softLeft -= told;
        sound(sounds().hurt(), soft.position().add(0, 2, 0), 2);
        level.sendParticles(ParticleTypes.SQUID_INK, soft.getX(), soft.getY() + 2, soft.getZ(), 5, 1, 1, 1, 0.04);
        if (softLeft <= 0)
            cut();
        return true;
    }

    /** How much more the limb it is growing takes before it is cut away. */
    public float softLeft()
    {
        return softLeft;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        if (phase() == QuickeningPhase.SLEEP && source.getEntity() instanceof Player)
            wake();
        if (phase() != QuickeningPhase.GAPE)
        {
            // Its crystal rings
            if (source.getEntity() != null)
                sound(VoidHeartSounds.QUICKENING_RING, position().add(0, 4, 0), 2);
            return false;
        }
        // Told in shares of its health, since someone joining the fight on this very blow changes how much it has
        float most = (GAPE_SHARE - gaped) * getMaxHealth(), before = getHealth() / getMaxHealth();
        boolean hurt = super.hurtServer(level, source, Math.min(damage, most));
        if (!hurt)
            return false;
        joins(source);
        gaped += before - getHealth() / getMaxHealth();
        if (isAlive() && gaped >= GAPE_SHARE - 0.5F / getMaxHealth())
            shut();
        return true;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level && dead)
        {
            endMove();
            letGoOfSoft();
            bossEvent.setVisible(false);
            if (!stray)
                Quickenings.fell(level);
        }
    }

    @Override
    protected void fell(ServerLevel level, Set<UUID> fighters)
    {
        var all = new HashSet<>(fighters);
        all.addAll(cutters);
        all.addAll(party.participants());
        PalatineBosses.fell(level.getServer(), PalatineBoss.QUICKENING, all);
    }

    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (deathTime % 3 == 0)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.SHARD.defaultBlockState()), getX(), getY() + TALL * 0.5, getZ(), 24, 2.4, TALL * 0.4, 2.4, 0.1);
        if (deathTime >= DEATH_TICKS && !isRemoved())
        {
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + TALL * 0.4, getZ(), 160, 2, TALL * 0.3, 2, 0.2);
            level.broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (!level().isClientSide())
            letGoOfSoft();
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
}
