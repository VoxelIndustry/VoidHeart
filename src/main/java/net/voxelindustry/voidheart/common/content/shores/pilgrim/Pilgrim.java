package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.MusterState;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A pilgrim on its throne. It never walks: it hangs in the air before its seat until someone strikes it, then a veil of black blood falls over its hall's
 * way in and it drifts between stations in the hall. It raises its left hand before every move it makes, which each pilgrim makes its own. Its eleven chest
 * runes are its life ({@link PilgrimRunes}): each eleventh of its health breaks one dark in a gout of blood, black blood pools where it hangs faster with
 * each, and every few its muster stands up out of the blood. Whoever keeps to its side too long it drives off, and once enough runes are broken a second
 * move follows each at once. If nobody is left alive in its hall the fight lays itself out again; when it falls, its muster's
 * risen sink back into the blood, the veil lifts, everyone who fought it is owed its relic and its dominion goes quiet until it re-forms.
 */
public abstract class Pilgrim extends VoidMonster implements PartyBoss
{
    private static final EntityDataAccessor<Boolean> DATA_AWAKE  = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BROKEN = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte>    DATA_MOVE   = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.BYTE);
    /** Whom its raised hand points at, an entity id, or -1. */
    private static final EntityDataAccessor<Integer> DATA_AIM    = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_HALL_LOW  = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<BlockPos> DATA_HALL_HIGH = SynchedEntityData.defineId(Pilgrim.class, EntityDataSerializers.BLOCK_POS);

    private static final int BROKE_LONG_AGO = 100000;

    /** No move. */
    public static final byte RESTING   = 0;
    /** How long its left hand is raised before every move takes effect. */
    public static final int  TELEGRAPH = 25;

    /** What its blows and its rites, blood and tide among them, hurt as: both cut through a Void Armor's frame, and no armour turns a rite. */
    public static final ResourceKey<DamageType> BLOW = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "pilgrim_blow"));
    public static final ResourceKey<DamageType> RITE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "pilgrim_rite"));

    public static final double HEALTH          = 1800;
    /** The health every one of them stood at before they were strengthened, when saves didn't say. */
    private static final double HEALTH_BEFORE  = 660;
    public static final double HEALTH_PER_MATE = 0.5;
    private static final double ARMOR          = 12;
    private static final double TOUGHNESS     = 4;
    private static final int    EXPERIENCE    = 250;

    /** How fast it drifts between stations, how quickly it gets going and how near a station counts as there. */
    private static final double DRIFT       = 0.07;
    private static final double DRIFT_PUSH  = 0.012;
    private static final double DRAG        = 0.85;
    private static final double AT_STATION  = 0.4;
    /** How long it keeps to a station with no rune breaking before it drifts to another. */
    private static final int    DRIFT_EVERY = 20 * 20;
    /** How far a turn toward whom it faces goes each tick, in degrees. */
    private static final float  TURN        = 5;

    /** How far over or under it a fighter may stand and still be at its side. */
    private static final double BESIDE_HIGH = 6;

    private static final int  HALL_CHECK  = 20;
    /** How long the fight keeps the blood in its hall from drying after its last tick. */
    private static final int  HOLD_BLOOD  = 40;
    public static final int   DEATH_TICKS = 70;
    /** How many of the places blood pooled under it it remembers, where its muster may rise. */
    private static final int  POOLS_KEPT  = 48;

    /** Black blood, and how much gouts from the chest when a rune breaks. */
    public static final int  BLOOD     = 0x1A0E10;
    private static final int GOUT      = 60;
    /** What marks one of its muster risen from the blood, so it sinks back with it. */
    public static final String RISEN_TAG = "voidheart_risen";
    /** How far from its hall's middle its risen keep. */
    private static final int  RISEN_HOME = 40;

    private final ServerBossEvent bossEvent;
    private final FightParty      fightParty = new FightParty();

    private int  dominion  = -1;
    private int  station;
    private long stationSince;
    private int  moveTicks;
    private long restUntil;
    private long lastPool;
    /** The next course of the veil to fall, or -1 once it has. */
    private int  veilCourse = -1;
    private final Deque<BlockPos> pools = new ArrayDeque<>();
    /** Whom a move started by a review command acts on until it is done, rather than whom it would pick. */
    private @Nullable LivingEntity forcedOn;
    /** Whether its next move follows the last without a rest, and whether its last drove off whoever kept to its side. */
    private boolean second;
    private boolean droveOff;
    /** How long each fighter has kept to its side. */
    private final Map<UUID, Integer> beside = new HashMap<>();

    /** On the client, how long it has been at its move, counted from when it saw it start. */
    private int moveAge;
    /** On the client, when each of its runes broke in its own ticks, in the order they broke, long ago for those broken before it was seen. */
    private final int[] brokeAt = new int[PilgrimRunes.RUNES];
    private int         seenBroken;

    protected Pilgrim(EntityType<? extends Pilgrim> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setNoGravity(true);
        setPersistenceRequired();
        bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
        bossEvent.setVisible(false);
    }

    public static AttributeSupplier.Builder createAttributes(double health)
    {
        return attributes(health, 0, 0.2)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    /** Which of the pilgrims it is. */
    public abstract ShoresPilgrim kind();

    /** Picks its next move by how far its pattern has grown. */
    protected abstract byte chooseMove(ServerLevel level, int step, LivingEntity target);

    /** Picks the move that follows another at once once enough runes have broken. */
    protected byte chooseSecond(ServerLevel level, int step, LivingEntity target)
    {
        return chooseMove(level, step, target);
    }

    /** Its move that drives off whoever keeps to its side. */
    protected abstract byte chooseClose(ServerLevel level, LivingEntity target);

    /** How much health it has with one fighter in its hall. */
    protected double health()
    {
        return HEALTH;
    }

    /** What a blow of its own hurts as, struck by itself or through something it sent. */
    DamageSource blow(@Nullable Entity through)
    {
        return damageSources().source(BLOW, through == null ? this : through, this);
    }

    /** What its blood, or the tide it calls, hurts as. */
    DamageSource rite(@Nullable Entity through)
    {
        return damageSources().source(RITE, through == null ? this : through, this);
    }

    /** Whom a move is aimed at: its target first, then others in its hall, more of them the more there are. */
    List<LivingEntity> aims(ServerLevel level, @Nullable LivingEntity target)
    {
        var aims = new ArrayList<LivingEntity>();
        if (target != null)
            aims.add(target);
        var citadel = citadel();
        if (citadel == null)
            return aims;
        var fighters = fightersIn(level, citadel, false);
        int most = PilgrimRunes.aims(fighters.size());
        Collections.shuffle(fighters, new java.util.Random(random.nextLong()));
        for (var fighter : fighters)
            if (aims.size() < most && fighter != target)
                aims.add(fighter);
        return aims;
    }

    /** Whether a fighter stands at its side. */
    boolean atSide(Entity fighter)
    {
        return Math.hypot(fighter.getX() - getX(), fighter.getZ() - getZ()) <= PilgrimRunes.BESIDE && Math.abs(fighter.getY() - getY()) <= BESIDE_HIGH;
    }

    /** Starts its move that drives off whoever keeps to its side now, as a review command does. */
    public void driveOff(ServerLevel level, LivingEntity target)
    {
        startMove(chooseClose(level, target), target);
    }

    /**
     * Works a move a tick, shown for {@link #TELEGRAPH} ticks first, by its raised left hand unless {@link #pointsWhile} says otherwise.
     *
     * @param ticks how long it has been at the move, from 1
     * @return whether the move is done
     */
    protected abstract boolean tickMove(ServerLevel level, byte move, int ticks, @Nullable LivingEntity target);

    /** Starts a move on a target now, whatever it was at, as a review command does. */
    public void startMove(byte move, LivingEntity target)
    {
        moveTicks = 0;
        forcedOn = target;
        entityData.set(DATA_MOVE, move, true);
        entityData.set(DATA_AIM, target.getId());
    }

    private @Nullable LivingEntity actsOn(@Nullable LivingEntity target)
    {
        return forcedOn != null && forcedOn.isAlive() && forcedOn.level() == level() ? forcedOn : target;
    }

    /** On each side, a move started or ended, or the same move started again. */
    protected void moveSeen(byte move)
    {
    }

    /** Puts away whatever its moves left in its hall, as the fight lays itself out again or it falls. */
    protected void clearMoves(ServerLevel level)
    {
    }

    /** Whether it raises its left hand at whom it acts on through a move's telegraph, rather than showing it some other way. */
    public boolean pointsWhile(byte move)
    {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_AWAKE, false);
        builder.define(DATA_BROKEN, 0);
        builder.define(DATA_MOVE, RESTING);
        builder.define(DATA_AIM, -1);
        builder.define(DATA_HALL_LOW, BlockPos.ZERO);
        builder.define(DATA_HALL_HIGH, BlockPos.ZERO);
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    @Override
    public double healthPerMate()
    {
        return HEALTH_PER_MATE;
    }

    /** Stands it in a dominion's hall. */
    public void setDominion(int dominion)
    {
        this.dominion = dominion;
    }

    public int dominion()
    {
        return dominion;
    }

    public boolean isAwake()
    {
        return entityData.get(DATA_AWAKE);
    }

    /** How many of its runes have broken. */
    public int broken()
    {
        return entityData.get(DATA_BROKEN);
    }

    public byte move()
    {
        return entityData.get(DATA_MOVE);
    }

    /** Whom its raised hand points at, if anyone. */
    public @Nullable Entity aimedAt()
    {
        int id = entityData.get(DATA_AIM);
        return id < 0 ? null : level().getEntity(id);
    }

    /** Whether the client knows its hall yet. */
    public boolean hallKnown()
    {
        return !entityData.get(DATA_HALL_HIGH).equals(BlockPos.ZERO);
    }

    /** Its hall's open inside's corner low in x, y and z, y its floor's top; and {@link #hallHigh} its far corner, both inclusive, synced for the client. */
    public BlockPos hallLow()
    {
        return entityData.get(DATA_HALL_LOW);
    }

    public BlockPos hallHigh()
    {
        return entityData.get(DATA_HALL_HIGH);
    }

    /** How long it has been at its move, counted on each side from when the move changed. */
    public int moveAge()
    {
        return moveAge;
    }

    /** A place before it and to its right, up from its feet, in blocks, as its right hand holds what it carries. */
    public Vec3 inRightHand(double ahead, double right, double up)
    {
        float radians = getYRot() * Mth.DEG_TO_RAD;
        double aheadX = -Mth.sin(radians), aheadZ = Mth.cos(radians);
        // Its right, a quarter turn from ahead
        double rightX = -aheadZ, rightZ = aheadX;
        return new Vec3(getX() + aheadX * ahead + rightX * right, getY() + up, getZ() + aheadZ * ahead + rightZ * right);
    }

    protected @Nullable ShoresCitadel citadel()
    {
        if (dominion < 0 || !(level() instanceof ServerLevel level))
            return null;
        return ShoresPlan.of(level.getSeed()).citadel(dominion);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_MOVE.equals(accessor))
        {
            moveAge = 0;
            moveSeen(move());
        }
        if (DATA_BROKEN.equals(accessor))
        {
            int broken = broken();
            for (int rune = seenBroken; rune < broken; rune++)
                brokeAt[rune] = tickCount < 2 ? -BROKE_LONG_AGO : tickCount;
            seenBroken = broken;
        }
    }

    /** On the client, how long ago the rune that broke in that order broke, in ticks, or -1 if it is whole. */
    public float sinceBroke(int order, float partialTicks)
    {
        if (order >= seenBroken)
            return -1;
        return tickCount - brokeAt[order] + partialTicks;
    }

    @Override
    public void tick()
    {
        super.tick();
        moveAge++;
    }

    /** It never rests, so its hall lays itself out again however far its fighters have gone. */
    @Override
    protected boolean restsUnwatched()
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public void push(Entity entity)
    {
    }

    @Override
    protected void doPush(Entity entity)
    {
    }

    @Override
    public boolean isPickable()
    {
        return !isRemoved();
    }

    /** It hangs where it drifts, with no gravity and nothing but its own drift to move it. */
    @Override
    public void travel(Vec3 input)
    {
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(DRAG));
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        var citadel = citadel();
        if (citadel == null)
            return;
        var stations = citadel.stations();
        long now = level.getGameTime();
        int[] hall = citadel.hall();
        entityData.set(DATA_HALL_LOW, new BlockPos(hall[0], hall[1], hall[2]));
        entityData.set(DATA_HALL_HIGH, new BlockPos(hall[3], hall[4], hall[5]));
        if (!isAwake())
        {
            station = 0;
            drift(stations.getFirst());
            turnTo(0);
            return;
        }

        PilgrimHalls.fighting(dominion, now + HOLD_BLOOD);
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        if (veilCourse >= 0 && now % BloodVeilBlock.COURSE_TICKS == 0)
        {
            var wayIn = citadel.wayIn();
            BloodVeilBlock.fallCourse(level, wayIn, veilCourse);
            veilCourse = veilCourse + 1 < BloodVeilBlock.courses(wayIn) ? veilCourse + 1 : -1;
        }
        if (now % HALL_CHECK == 0 && fightersIn(level, citadel, true).isEmpty())
        {
            layOut(level);
            return;
        }

        int broken = PilgrimRunes.broken(getHealth(), getMaxHealth());
        if (broken > broken() && broken < PilgrimRunes.RUNES)
            runesBreak(level, citadel, broken(), broken);
        tickFight(level, citadel);

        var target = getTarget();
        if (now % 10 == 0 || target == null || !target.isAlive() || !citadel.inHall(target.getX(), target.getY(), target.getZ()))
            target = pickTarget(level, citadel);

        if (now - lastPool >= PilgrimRunes.poolEvery(broken()))
        {
            lastPool = now;
            bleed(level, citadel);
        }

        var fighters = fightersIn(level, citadel, false);
        beside.keySet().removeIf(id -> fighters.stream().noneMatch(fighter -> fighter.getUUID().equals(id)));
        for (var fighter : fighters)
            beside.put(fighter.getUUID(), PilgrimRunes.beside(beside.getOrDefault(fighter.getUUID(), 0), atSide(fighter)));

        byte move = move();
        if (move != RESTING)
        {
            moveTicks++;
            if (tickMove(level, move, moveTicks, actsOn(target)))
            {
                // A move called for review stands alone
                second = !second && forcedOn == null && PilgrimRunes.chains(broken());
                forcedOn = null;
                entityData.set(DATA_MOVE, RESTING);
                entityData.set(DATA_AIM, -1);
                restUntil = second ? now : now + PilgrimRunes.rest(broken());
            }
        }
        else if (now >= restUntil && target != null)
            startNext(level, target, fighters, now);

        if (move() == RESTING && now - stationSince > DRIFT_EVERY)
            driftOn(stations, now);
        drift(stations.get(Math.min(station, stations.size() - 1)));
        var aimed = aimedAt();
        var facing = aimed != null ? aimed : target;
        if (facing != null)
            turnTo((float) (Mth.atan2(facing.getZ() - getZ(), facing.getX() - getX()) * Mth.RAD_TO_DEG) - 90);
    }

    /** Turns to its next move: one that drives off whoever has kept to its side too long, never twice running, or the next of its pattern. */
    private void startNext(ServerLevel level, LivingEntity target, List<Player> fighters, long now)
    {
        byte next = RESTING;
        LivingEntity at = target;
        if (!droveOff)
        {
            for (var fighter : fighters)
                if (atSide(fighter) && beside.getOrDefault(fighter.getUUID(), 0) >= PilgrimRunes.LINGERS)
                {
                    at = fighter;
                    next = chooseClose(level, fighter);
                    break;
                }
        }
        droveOff = next != RESTING;
        if (droveOff)
            beside.clear();
        else
        {
            int step = PilgrimRunes.step(broken());
            next = second ? chooseSecond(level, step, target) : chooseMove(level, step, target);
        }
        if (next == RESTING)
        {
            // Nothing to follow with, so it rests after all
            if (second)
                restUntil = now + PilgrimRunes.rest(broken());
            second = false;
            return;
        }
        moveTicks = 0;
        entityData.set(DATA_MOVE, next);
        entityData.set(DATA_AIM, at.getId());
    }

    /** Players alive in its hall, nearest first; with {@code all}, creative ones too, who keep the fight going but are never set upon. */
    protected List<Player> fightersIn(ServerLevel level, ShoresCitadel citadel, boolean all)
    {
        var fighters = new ArrayList<Player>();
        for (var player : level.players())
        {
            if (player.isSpectator() || !player.isAlive() || !all && player.isCreative())
                continue;
            if (citadel.inHall(player.getX(), player.getY(), player.getZ()))
                fighters.add(player);
        }
        fighters.sort((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)));
        return fighters;
    }

    private @Nullable LivingEntity pickTarget(ServerLevel level, ShoresCitadel citadel)
    {
        var target = FightParties.target(this, fightersIn(level, citadel, false));
        setTarget(target);
        return target;
    }

    /** Moves on to another station than the one it keeps to. */
    private void driftOn(List<double[]> stations, long now)
    {
        if (stations.size() > 1)
        {
            int next = random.nextInt(stations.size() - 1);
            station = next >= station ? next + 1 : next;
        }
        stationSince = now;
    }

    private void drift(double[] to)
    {
        var toward = new Vec3(to[0] - getX(), to[1] - getY(), to[2] - getZ());
        double distance = toward.length();
        if (distance < AT_STATION)
        {
            setDeltaMovement(getDeltaMovement().scale(0.5));
            return;
        }
        var pushed = getDeltaMovement().add(toward.scale(DRIFT_PUSH / distance));
        if (pushed.length() > DRIFT)
            pushed = pushed.normalize().scale(DRIFT);
        setDeltaMovement(pushed);
    }

    private void turnTo(float yaw)
    {
        float turned = Mth.approachDegrees(getYRot(), yaw, TURN);
        setYRot(turned);
        yBodyRot = turned;
        yHeadRot = turned;
    }

    /** Black blood pools on the floor under it. */
    private void bleed(ServerLevel level, ShoresCitadel citadel)
    {
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        var floor = floorUnder(level, citadel, getX() + (random.nextDouble() - 0.5) * 1.6, getZ() + (random.nextDouble() - 0.5) * 1.6);
        if (floor == null)
            return;
        var state = pool.placed(level, floor);
        if (state == null || !level.getBlockState(floor).canBeReplaced())
            return;
        level.setBlock(floor, state, BlackBloodPoolBlock.UPDATE_ALL);
        remember(floor);
    }

    /** Where blood lies on the floor of its hall under a place, the block over the first floor it finds, or null if none is there or it is taken. */
    protected @Nullable BlockPos floorUnder(ServerLevel level, ShoresCitadel citadel, double x, double z)
    {
        int[] hall = citadel.hall();
        var cursor = BlockPos.containing(x, getY() + 1, z).mutable();
        if (!citadel.inHall(cursor.getX() + 0.5, hall[1], cursor.getZ() + 0.5))
            return null;
        for (int y = cursor.getY(); y >= hall[1]; y--)
        {
            cursor.setY(y);
            var below = cursor.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
            {
                var state = level.getBlockState(cursor);
                return state.isAir() || state.is(ShoresContent.BLACK_BLOOD_POOL) || state.is(ShoresContent.COIN_DRIFT) ? cursor.immutable() : null;
            }
        }
        return null;
    }

    /** Keeps where blood pooled, for its muster to rise from. */
    protected void remember(BlockPos pool)
    {
        pools.remove(pool);
        pools.addLast(pool);
        while (pools.size() > POOLS_KEPT)
            pools.removeFirst();
    }

    private void runesBreak(ServerLevel level, ShoresCitadel citadel, int from, int to)
    {
        entityData.set(DATA_BROKEN, to);
        var chest = position().add(0, getBbHeight() * 0.62, 0);
        level.sendParticles(new DustParticleOptions(BLOOD, 2.2F), chest.x, chest.y, chest.z, GOUT * (to - from), 0.35, 0.4, 0.35, 0.12);
        level.playSound(null, chest.x, chest.y, chest.z, VoidHeartSounds.PILGRIM_RUNE_BREAK, SoundSource.HOSTILE, 2.5F, 0.8F + random.nextFloat() * 0.2F);
        for (int wave = PilgrimRunes.wavesBetween(from, to); wave > 0; wave--)
            raiseMuster(level, citadel);
        driftOn(citadel.stations(), level.getGameTime());
        runesBroken(level, citadel, to);
    }

    /** What its kind does each tick of a fight beside its moves. */
    protected void tickFight(ServerLevel level, ShoresCitadel citadel)
    {
    }

    /** What its kind does once its runes have broken down to so many. */
    protected void runesBroken(ServerLevel level, ShoresCitadel citadel, int broken)
    {
    }

    /** Its muster stands up out of the blood pooled in its hall, as many as its kilns and pens allow. */
    private void raiseMuster(ServerLevel level, ShoresCitadel citadel)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var army = plan.army(dominion);
        if (army == null)
            return;
        var muster = MusterState.get(level.getServer());
        int captives = army.captives().size();
        int size = PilgrimRunes.hallWave(muster.kilnsStanding(dominion), muster.captivesLeft(dominion, captives));
        if (size <= 0)
            return;
        var spots = riseSpots(level, citadel, size);
        muster.take(dominion, spots.size(), captives);
        int[] hall = citadel.hall();
        var middle = new BlockPos((hall[0] + hall[3]) / 2, hall[1], (hall[2] + hall[5]) / 2);
        for (var spot : spots)
        {
            var taken = VoidHeartEntities.TAKEN.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (taken == null)
                continue;
            taken.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, random.nextFloat() * 360, 0);
            taken.setPersistenceRequired();
            taken.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.MOB_SUMMONED, null);
            taken.addTag(RISEN_TAG);
            taken.setHomeTo(middle, RISEN_HOME);
            taken.rise();
            level.addFreshEntity(taken);
        }
        if (!spots.isEmpty())
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.PILGRIM_MUSTER, SoundSource.HOSTILE, 3, 1);
    }

    /** Where its muster rises: the blood pooled in its hall first, clear of its fighters, then any open floor of the nave about them. */
    private List<BlockPos> riseSpots(ServerLevel level, ShoresCitadel citadel, int count)
    {
        var fighters = fightersIn(level, citadel, true);
        var spots = new ArrayList<BlockPos>();
        var pooled = new ArrayList<>(pools);
        Collections.shuffle(pooled, new java.util.Random(random.nextLong()));
        for (var pool : pooled)
        {
            if (spots.size() >= count)
                break;
            if (level.getBlockState(pool).is(ShoresContent.BLACK_BLOOD_POOL) && standsAt(level, pool, fighters, spots))
                spots.add(pool);
        }
        int[] hall = citadel.hall();
        for (int tries = 0; spots.size() < count && tries < count * 20; tries++)
        {
            var near = fighters.isEmpty() ? this : fighters.get(random.nextInt(fighters.size()));
            double angle = random.nextDouble() * Math.PI * 2;
            double reach = 3 + random.nextDouble() * 5;
            var floor = floorUnder(level, citadel, near.getX() + Math.cos(angle) * reach, near.getZ() + Math.sin(angle) * reach);
            if (floor != null && floor.getY() == hall[1] && standsAt(level, floor, fighters, spots))
                spots.add(floor);
        }
        return spots;
    }

    private static boolean standsAt(ServerLevel level, BlockPos spot, List<Player> fighters, List<BlockPos> taken)
    {
        for (int up = 0; up < 3; up++)
        {
            var at = spot.above(up);
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty())
                return false;
        }
        for (var fighter : fighters)
        {
            if (fighter.distanceToSqr(Vec3.atBottomCenterOf(spot)) < 2.5 * 2.5)
                return false;
        }
        for (var other : taken)
        {
            if (other.distSqr(spot) < 2)
                return false;
        }
        return true;
    }

    /** Its muster's risen in its hall sink back into the blood. */
    private void sinkRisen(ServerLevel level, ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        for (var taken : level.getEntitiesOfClass(Taken.class, box, risen -> risen.entityTags().contains(RISEN_TAG)))
            taken.sink();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean byPlayer = source.getEntity() instanceof Player player && !player.isSpectator();
        if (!byPlayer && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isDeadOrDying())
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && byPlayer && !isAwake())
            wake(level);
        return hurt;
    }

    /** Struck, it wakes: the veil falls over its hall's way in and the fight begins. */
    public void wake(ServerLevel level)
    {
        if (isAwake())
            return;
        entityData.set(DATA_AWAKE, true);
        bossEvent.setVisible(true);
        veilCourse = 0;
        long now = level.getGameTime();
        restUntil = now + TELEGRAPH;
        stationSince = now;
        lastPool = now;
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.PILGRIM_WAKE, SoundSource.HOSTILE, 4, 1);
    }

    /** The fight lays itself out again: its runes whole, back before its throne, its hall's blood and risen gone, the veil lifted. */
    public void layOut(ServerLevel level)
    {
        var citadel = citadel();
        entityData.set(DATA_AWAKE, false);
        forcedOn = null;
        second = false;
        droveOff = false;
        beside.clear();
        entityData.set(DATA_MOVE, RESTING);
        entityData.set(DATA_AIM, -1);
        entityData.set(DATA_BROKEN, 0);
        setTarget(null);
        bossEvent.setVisible(false);
        fightParty.reset();
        FightParties.rescale(this);
        setHealth(getMaxHealth());
        veilCourse = -1;
        pools.clear();
        clearMoves(level);
        if (citadel == null)
            return;
        PilgrimHalls.fighting(dominion, Long.MIN_VALUE);
        var throne = citadel.stations().getFirst();
        snapTo(throne[0], throne[1], throne[2], 0, 0);
        setDeltaMovement(Vec3.ZERO);
        station = 0;
        BloodVeilBlock.lift(level, citadel.wayIn());
        sinkRisen(level, citadel);
        clearBlood(level, citadel);
    }

    /** Clears the blood off its hall's floor and dais. */
    private static void clearBlood(ServerLevel level, ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = hall[0]; x <= hall[3]; x++)
            for (int z = hall[2]; z <= hall[5]; z++)
                for (int y = hall[1]; y <= hall[1] + ShoresCitadel.DAIS_RISE + 1; y++)
                {
                    cursor.set(x, y, z);
                    if (level.getBlockState(cursor).is(ShoresContent.BLACK_BLOOD_POOL))
                        level.removeBlock(cursor, false);
                }
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (!(level() instanceof ServerLevel level))
            return;
        bossEvent.setVisible(false);
        clearMoves(level);
        var citadel = citadel();
        if (citadel == null)
            return;
        var server = level.getServer();
        PilgrimHalls.fighting(dominion, Long.MIN_VALUE);
        PilgrimState.get(server).fall(dominion, kind(), level.getGameTime(), fightParty.participants());
        BloodVeilBlock.lift(level, citadel.wayIn());
        sinkRisen(level, citadel);
        MusterWaves.recall(level, dominion);
        ShoresClocks.get(server).sync(server);
        for (var fighter : fightersIn(level, citadel, true))
            fighter.sendSystemMessage(Component.translatable("entity.voidheart.pilgrim.fell", getDisplayName()));
    }

    /** It comes apart into black blood before it is gone. */
    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (level() instanceof ServerLevel level && deathTime % 3 == 0)
            level.sendParticles(new DustParticleOptions(BLOOD, 2), getX(), getY() + getBbHeight() * (1 - deathTime / (float) DEATH_TICKS), getZ(), 14,
                    getBbWidth() * 0.5, 0.3, getBbWidth() * 0.5, 0.05);
        if (deathTime >= DEATH_TICKS && !isRemoved())
        {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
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

    public boolean isBossBarShownTo(ServerPlayer player)
    {
        return bossEvent.isVisible() && bossEvent.getPlayers().contains(player);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source)
    {
        return false;
    }

    @Override
    public boolean fireImmune()
    {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("fight_party", FightParty.CODEC, fightParty);
        output.putInt("dominion", dominion);
        output.putBoolean("awake", isAwake());
        output.putInt("broken", broken());
        output.putInt("station", station);
        output.putInt("veil_course", veilCourse);
        output.putDouble("stood_at", health());
    }

    /**
     * Brings one saved when it was weaker up to what it is now, as hurt as it was.
     *
     * @param stoodAt the health it stood at whole when it was saved
     */
    private void rebuild(double stoodAt)
    {
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health == null || stoodAt == health())
            return;
        // One nobody had fought yet was saved without its max health, only the health it had
        health.setBaseValue(stoodAt);
        float share = Math.min(1, getHealth() / getMaxHealth());
        health.setBaseValue(health());
        setHealth(getMaxHealth() * share);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        rebuild(input.getDoubleOr("stood_at", HEALTH_BEFORE));
        input.read("fight_party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
        dominion = input.getIntOr("dominion", -1);
        entityData.set(DATA_AWAKE, input.getBooleanOr("awake", false));
        entityData.set(DATA_BROKEN, input.getIntOr("broken", 0));
        station = input.getIntOr("station", 0);
        veilCourse = input.getIntOr("veil_course", -1);
        bossEvent.setVisible(isAwake());
        if (hasCustomName())
            bossEvent.setName(getDisplayName());
    }
}
