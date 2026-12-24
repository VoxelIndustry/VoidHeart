package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.BlightWielder;
import net.voxelindustry.voidheart.common.content.blight.RapierStrikes;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBoss;
import net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.State;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import net.voxelindustry.voidheart.common.content.palatine.keeper.GisantStations;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperGround;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.util.PlayerPull;
import net.voxelindustry.voidheart.common.world.palatine.ForgeHall;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/**
 * Who works the forge under the palatine halls. He hammers on until somebody comes near, then draws the four weapons he made out of the hearth one after
 * another, and each time one has served him a while he goes back to the anvil to better it. Struck hard enough there, the weapon breaks for good; left alone, it
 * comes back improved. With all four broken he fights with his hammer and the arm he was at work on. Never saved: {@link Forges} stands him at his anvil while
 * somebody is in the forge, and a forge left empty has him start over.
 */
public class ForgeMaster extends PalatineKeeper implements PartyBoss, BlightWielder
{
    private static final EntityDataAccessor<Byte>    DATA_PHASE = SynchedEntityData.defineId(ForgeMaster.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>    DATA_HELD  = SynchedEntityData.defineId(ForgeMaster.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_ARMS  = SynchedEntityData.defineId(ForgeMaster.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GAZE  = SynchedEntityData.defineId(ForgeMaster.class, EntityDataSerializers.INT);

    private static final int    HELD_BITS = 7, OUT = 8;
    /** How far out from his middle whatever he works on lies, on the anvil or before him. */
    public static final double  ANVIL_OUT = 3;
    private static final int    CLEAR_TICKS = 10, GAZE_TICKS = 20;
    /** How high over the floor somebody's feet may be and a ring still find them. */
    private static final double RING_HIGH = 0.6;
    private static final double SPREAD = 4;

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    private final FightParty party = new FightParty();
    private final KeeperGround ground;
    private final Set<Entity> struck = new HashSet<>();
    private final Map<UUID, Integer> aloft = new HashMap<>();
    private final List<LivingEntity> raised = new ArrayList<>();

    private @Nullable Vec3 home;
    private float homeYaw;
    private boolean stray;
    private int phaseTicks, empty, uses, attacks, restTicks, shots;
    /** What was struck from him since he came to the anvil, and since he began to draw his threads. */
    private float tempered, cut;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private @Nullable ThrownBlightSpear spear;
    private boolean caught, plunged;
    private double walked;

    /** Client only: when what he does and what he holds changed, by his own tick count, and how far he has walked. */
    private int phaseChanged, heldChanged;
    private float stride, lastStride, pace, lastPace;

    public ForgeMaster(EntityType<? extends ForgeMaster> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, REAP_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) 0);
        builder.define(DATA_HELD, (byte) 0);
        builder.define(DATA_ARMS, 0);
        builder.define(DATA_GAZE, -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key))
            phaseChanged = tickCount;
        else if (DATA_HELD.equals(key))
            heldChanged = tickCount;
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FORGE_MASTER;
    }

    // What he is, on both sides

    public ForgePhase phase()
    {
        return ForgePhase.of(entityData.get(DATA_PHASE));
    }

    private void setPhase(ForgePhase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
        struck.clear();
    }

    public Arsenal arsenal()
    {
        return new Arsenal(entityData.get(DATA_ARMS));
    }

    private void setArsenal(Arsenal arsenal)
    {
        entityData.set(DATA_ARMS, arsenal.packed());
    }

    /** Which of his weapons he has in use, in his hands, thrown or on the anvil, or null. */
    public @Nullable Weapon weapon()
    {
        int held = entityData.get(DATA_HELD) & HELD_BITS;
        return held == 0 ? null : Weapon.values()[Math.min(held, 4) - 1];
    }

    /** Whether that weapon has left his hands. */
    public boolean isOut()
    {
        return (entityData.get(DATA_HELD) & OUT) != 0;
    }

    private void hold(@Nullable Weapon weapon, boolean out)
    {
        entityData.set(DATA_HELD, (byte) ((weapon == null ? 0 : weapon.ordinal() + 1) | (out ? OUT : 0)));
    }

    /** Whether what he has in use came back improved from the anvil. */
    public boolean isWarp()
    {
        return weapon() instanceof Weapon weapon && arsenal().state(weapon) == State.WARP;
    }

    /** Whether every weapon he made is broken, so that he fights with what he works with. */
    public boolean isLast()
    {
        return arsenal().left() == 0;
    }

    public float phaseTime(float partialTicks)
    {
        return level().isClientSide() ? tickCount - phaseChanged + partialTicks : phaseTicks;
    }

    /** Client only: how long he has had what he holds, in ticks. */
    public float heldTime(float partialTicks)
    {
        return tickCount - heldChanged + partialTicks;
    }

    public @Nullable Entity gaze()
    {
        int id = entityData.get(DATA_GAZE);
        return id < 0 ? null : level().getEntity(id);
    }

    public float stride(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastStride, stride);
    }

    public float pace(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastPace, pace);
    }

    /** Where the rings he sends out now start: from the anvil he hammers on, or from under him. */
    public Vec3 ringsFrom(float partialTicks)
    {
        var at = getPosition(partialTicks);
        return phase() == ForgePhase.TEMPER ? at.add(Vec3.directionFromRotation(0, getYRot(partialTicks)).scale(ANVIL_OUT)) : at;
    }

    /** How many open punctures of his somebody carries, each a thread he may draw. */
    public int threads(Entity entity)
    {
        return RapierStrikes.of(entity).woundOf(getUUID()).open(level().getGameTime());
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
        float time = phaseTime(partialTicks);
        // Gone into the hole and out of it again, or through a seam to behind whom he goes for
        if (phase() == ForgePhase.PLUNGE)
            return time < SINK_TICKS + 2 ? Mth.clamp(1 - time / SINK_TICKS, 0, 1) : Mth.clamp((time - SINK_TICKS - 3) / 4, 0, 1);
        if (phase() == ForgePhase.LUNGE && isWarp() && time >= LUNGE_EACH && time < LUNGE_EACH * LUNGES)
        {
            float into = time % LUNGE_EACH;
            return into < SEAM_AT ? Mth.clamp((SEAM_AT - into) / 3, 0, 1) : Mth.clamp((into - SEAM_AT - 3) / 3, 0, 1);
        }
        return 1;
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, TALL * 0.6, 0);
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
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        return hurtServer(level, source, damage);
    }

    // The spear he throws

    @Override
    public boolean preysOn(LivingEntity living)
    {
        return isFoe(living);
    }

    @Override
    public float spearDamage()
    {
        return PIKE_DAMAGE;
    }

    @Override
    public float crush(boolean warp)
    {
        return warp ? WARP_CRUSH : CRUSH;
    }

    @Override
    public float burst()
    {
        return BURST_MOST;
    }

    @Override
    public double drag()
    {
        return HOLE_DRAG;
    }

    // His days

    @Override
    public void tick()
    {
        super.tick();
        yBodyRot = yHeadRot = getYRot();
        if (!level().isClientSide())
            return;
        lastStride = stride;
        lastPace = pace;
        double moved = phase() == ForgePhase.STRIDE || phase() == ForgePhase.FLURRY ? Math.hypot(getX() - xo, getZ() - zo) : 0;
        stride += moved < 1.5 ? (float) moved : 0;
        pace = Mth.lerp(0.3F, pace, moved < 1.5 ? (float) Mth.clamp(moved / STRIDE, 0, 1) : 0);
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

    private void face(@Nullable LivingEntity foe)
    {
        face(foe, TURN);
    }

    private void face(@Nullable LivingEntity foe, float speed)
    {
        if (foe != null)
            turn(Mth.approachDegrees(getYRot(), bearing(foe.position()), speed));
    }

    private float bearing(Vec3 at)
    {
        return (float) Math.toDegrees(Math.atan2(-(at.x - getX()), at.z - getZ()));
    }

    private Vec3 ahead()
    {
        return Vec3.directionFromRotation(0, getYRot());
    }

    private double far(Entity entity)
    {
        return Math.hypot(entity.getX() - getX(), entity.getZ() - getZ());
    }

    private void settle()
    {
        stray = level().dimension() != VoidPalatine.WORLD_KEY || !ForgeHall.holds(getX(), getY(), getZ());
        home = stray ? position() : anvilSpot();
        homeYaw = stray ? getYRot() : 0;
        setPos(home);
        turn(homeYaw);
    }

    /** Where he stands to work: over the anvil from the door, the hearth at his back. */
    static Vec3 anvilSpot()
    {
        return new Vec3(ForgeHall.middleX() + 0.5, ForgeHall.FLOOR, ForgeHall.middleZ() + ForgeHall.ANVIL_Z - ANVIL_OUT + 0.5);
    }

    private boolean isHere(Entity entity)
    {
        return stray ? home != null && entity.position().distanceTo(home) < STRAY : ForgeHall.holds(entity.getX(), entity.getY(), entity.getZ());
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (home == null)
            settle();
        phaseTicks++;
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        empty = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && isHere(player)).isEmpty() ? empty + 1 : 0;
        if (empty > EMPTY_TICKS)
        {
            discard();
            return;
        }
        var present = level.getPlayers(player -> isFoe(player) && isHere(player));
        gaze(present);
        if (tickCount % CLEAR_TICKS == 0)
            clearGround(level);
        if (phase() != ForgePhase.WORK)
            bringDown(level, present);
        rings(level, present);
        act(level, present, getTarget());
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
        if (tickCount % GAZE_TICKS != 1 && getTarget() instanceof ServerPlayer player && present.contains(player))
            return;
        var sorted = new ArrayList<>(present);
        sorted.sort(Comparator.comparingDouble(this::far));
        var target = FightParties.target(this, sorted);
        setTarget(target);
        entityData.set(DATA_GAZE, target == null ? -1 : target.getId());
    }

    /** Whatever players set in his way he takes down: all that the hall itself doesn't have there. */
    private void clearGround(ServerLevel level)
    {
        if (stray || phase() == ForgePhase.WORK || !level.getGameRules().get(GameRules.MOB_GRIEFING))
            return;
        long key = Palatine.key(level.getSeed());
        var box = getBoundingBox().inflate(1.4, 0, 1.4);
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
        {
            var state = level.getBlockState(pos);
            if (!state.isAir() && state.getDestroySpeed(level, pos) >= 0 && PalatinePlans.materialAt(key, pos.getX(), pos.getY(), pos.getZ()).isAir())
                level.destroyBlock(pos, true, this);
        }
    }

    /** Whoever keeps to the air too long is shot a bolt, which ties them to the floor. */
    private void bringDown(ServerLevel level, List<ServerPlayer> present)
    {
        for (var player : present)
        {
            boolean up = !player.onGround() && player.getY() > getY() + ALOFT && phase() != ForgePhase.RETURN && phase() != ForgePhase.SMITE;
            int ticks = up ? aloft.getOrDefault(player.getUUID(), 0) + 1 : Math.min(0, aloft.getOrDefault(player.getUUID(), 0) + 1);
            if (ticks >= ALOFT_TICKS)
            {
                loose(level, player);
                ticks = -ALOFT_REST;
            }
            aloft.put(player.getUUID(), ticks);
        }
    }

    private void rings(ServerLevel level, List<ServerPlayer> present)
    {
        var rings = StrokeRings.of(phase());
        if (rings == StrokeRings.NONE)
            return;
        var middle = ringsFrom(1);
        for (var player : present)
        {
            if (player.getY() > middle.y + RING_HIGH || player.getY() < middle.y - 1 || !rings.passes(phaseTicks, Math.hypot(player.getX() - middle.x, player.getZ() - middle.z)))
                continue;
            if (player.hurtServer(level, damageSources().mobAttack(this), RING_DAMAGE))
                throwOff(player, middle, 0.35, 0.4);
        }
    }

    private static void throwOff(LivingEntity foe, Vec3 middle, double out, double up)
    {
        var away = foe.position().subtract(middle).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        foe.push(away.x * out, up, away.z * out);
        foe.syncVelocity = true;
    }

    private void act(ServerLevel level, List<ServerPlayer> present, @Nullable LivingEntity foe)
    {
        switch (phase())
        {
            case WORK -> work(level, present);
            case TAKE -> take(level);
            case STRIDE -> stride(foe);
            case RETURN ->
            {
                leapOver(level, LEAP_WINDUP, LEAP_TICKS);
                if (phaseTicks >= LEAP_WINDUP + LEAP_TICKS + 4)
                    temper();
            }
            case TEMPER -> temper(level);
            case SHATTER ->
            {
                if (phaseTicks >= SHATTER_TICKS)
                    armOrLast();
            }
            case LUNGE -> lunge(level, foe);
            case UNSEAM -> unseam(level, present);
            case REAP ->
            {
                if (phaseTicks < REAP_WINDUP - 6)
                    face(foe);
                reap(level, REAP_WINDUP);
                if (phaseTicks >= REAP_WINDUP + REAP_TICKS + REAP_REST)
                    rest();
            }
            case GATHER -> gather(level, present, foe);
            case RAISE -> raise(level);
            case THROW -> throwPike(level, foe);
            case STOMP -> stomp(level);
            case PLUNGE -> plunge(level);
            case VOLLEY -> volley(level, present, foe);
            case CINCH -> cinch(level);
            case SMITE -> smite(level, foe);
            case GRASP -> grasp(level, foe);
            case FLURRY -> flurry(level, foe);
            case FALTER ->
            {
                if (phaseTicks >= FALTER_TICKS)
                    rest();
            }
        }
    }

    // At his anvil

    private void work(ServerLevel level, List<ServerPlayer> present)
    {
        if (phaseTicks % WORK_EVERY == WORK_BLOW)
            blow(level, 2);
        if (present.stream().anyMatch(player -> far(player) < WAKE_NEAR))
            wake();
    }

    /** He looks up from his work, and takes the first of his weapons. */
    public void wake()
    {
        if (phase() != ForgePhase.WORK)
            return;
        sound(VoidHeartSounds.FORGE_MASTER_WAKE, position(), 5);
        armOrLast();
    }

    private void armOrLast()
    {
        uses = attacks = 0;
        if (isLast())
        {
            hold(null, false);
            rest();
            return;
        }
        setPhase(ForgePhase.TAKE);
    }

    private void take(ServerLevel level)
    {
        // He turns to the hearth and back
        float there = homeYaw + 180;
        if (phaseTicks <= 8)
            turn(Mth.rotLerp(phaseTicks / 8F, homeYaw, there));
        else if (phaseTicks > TAKE_DRAWN + 2)
            turn(Mth.rotLerp(Math.min(1, (phaseTicks - TAKE_DRAWN - 2) / 10F), there, homeYaw));
        if (phaseTicks == TAKE_DRAWN)
        {
            hold(arsenal().next(), false);
            sound(VoidHeartSounds.FORGE_MASTER_DRAW, position(), 4);
            var at = position().add(Vec3.directionFromRotation(0, there).scale(3)).add(0, 2, 0);
            level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.08);
        }
        if (phaseTicks >= TAKE_TICKS)
            rest();
    }

    /** One blow of his hammer on what lies on the anvil. */
    private void blow(ServerLevel level, float loud)
    {
        var face = position().add(ahead().scale(ANVIL_OUT)).add(0, ForgeHall.ANVIL_TALL, 0);
        sound(VoidHeartSounds.FORGE_MASTER_STROKE, face, loud);
        level.sendParticles(ParticleTypes.CRIT, face.x, face.y + 0.2, face.z, 16, 0.4, 0.1, 0.4, 0.5);
        level.sendParticles(ParticleTypes.SQUID_INK, face.x, face.y + 0.2, face.z, 6, 0.4, 0.1, 0.4, 0.06);
    }

    /** He goes back to the anvil with what he holds. */
    public void goBack()
    {
        dismiss();
        if (home == null)
            settle();
        hold(weapon(), false);
        from = position();
        to = home;
        setPhase(ForgePhase.RETURN);
        turn(from.distanceTo(to) < 1 ? homeYaw : bearing(to));
        sound(VoidHeartSounds.FORGE_MASTER_RAISE, position(), 4);
    }

    private void temper()
    {
        setPos(to);
        turn(homeYaw);
        tempered = 0;
        setPhase(ForgePhase.TEMPER);
    }

    private void temper(ServerLevel level)
    {
        turn(homeYaw);
        var weapon = weapon();
        if (weapon == null)
        {
            rest();
            return;
        }
        if (StrokeRings.of(ForgePhase.TEMPER).strikes(phaseTicks))
        {
            blow(level, 5);
            var middle = ringsFrom(1);
            for (var player : level.getPlayers(this::isFoe))
            {
                if (Math.hypot(player.getX() - middle.x, player.getZ() - middle.z) < ANVIL_REACH && player.getY() > middle.y + RING_HIGH && player.getY() < middle.y + 4
                        && player.hurtServer(level, damageSources().mobAttack(this), ANVIL_DAMAGE))
                    throwOff(player, position(), 0.9, 0.4);
            }
        }
        if (tempered >= getMaxHealth() * BREAKS_AT)
            shatter(level);
        else if (phaseTicks >= TEMPER_TICKS)
        {
            setArsenal(arsenal().tempered(weapon));
            uses = 0;
            sound(VoidHeartSounds.FORGE_MASTER_QUENCH, position(), 5);
            rest();
        }
    }

    /** What lies on his anvil breaks for good. */
    public void shatter(ServerLevel level)
    {
        var weapon = weapon();
        if (weapon == null)
            return;
        setArsenal(arsenal().with(weapon, State.BROKEN));
        hold(null, false);
        setPhase(ForgePhase.SHATTER);
        var face = position().add(ahead().scale(ANVIL_OUT)).add(0, ForgeHall.ANVIL_TALL + 0.3, 0);
        sound(VoidHeartSounds.FORGE_MASTER_BREAK, face, 6);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.SHARD.defaultBlockState()), face.x, face.y, face.z, 80, 1, 0.3, 0.4, 0.2);
        level.sendParticles(ParticleTypes.SQUID_INK, face.x, face.y, face.z, 30, 1, 0.3, 0.4, 0.12);
    }

    // Between two attacks

    private void rest()
    {
        restTicks = REST_TICKS;
        setPhase(ForgePhase.STRIDE);
    }

    private void stride(@Nullable LivingEntity foe)
    {
        restTicks = Math.max(0, restTicks - 1);
        if (weapon() != null && isSpent())
        {
            goBack();
            return;
        }
        if (foe == null)
            return;
        face(foe);
        double far = far(foe);
        if (far > keepsTo())
            step(foe.position(), STRIDE);
        if (restTicks > 0 || phaseTicks < 6)
            return;
        var next = next(far);
        if (next != null)
            attack(next);
    }

    /** Whether what he holds has served its while, or he is as worn as he may be before it breaks. */
    private boolean isSpent()
    {
        return uses >= uses(weapon()) || getHealth() <= getMaxHealth() * arsenal().floor() + 0.05F;
    }

    private static int uses(@Nullable Weapon weapon)
    {
        return weapon == null ? Integer.MAX_VALUE : switch (weapon)
        {
            case NEEDLE, REPEATER -> 3;
            case SCYTHE -> 5;
            case PIKE -> 2;
        };
    }

    private double keepsTo()
    {
        var weapon = weapon();
        return weapon == null ? 3.5 : switch (weapon)
        {
            case NEEDLE -> 7;
            case SCYTHE -> 5.5;
            case PIKE -> 9;
            case REPEATER -> 13;
        };
    }

    private boolean step(Vec3 toward, double speed)
    {
        var step = GisantStations.step(ground, getX(), getY(), getZ(), toward.x, toward.z, speed);
        if (step == null)
            return false;
        walked += Math.hypot(step[0] - getX(), step[2] - getZ());
        setPos(step[0], step[1], step[2]);
        if (walked > 2.4)
        {
            walked = 0;
            sound(sounds().step(), position(), 2);
        }
        return true;
    }

    private @Nullable ForgePhase next(double far)
    {
        var weapon = weapon();
        if (weapon == null)
        {
            if (attacks >= LAST_ATTACKS)
            {
                attacks = 0;
                return ForgePhase.FALTER;
            }
            if (far < FLURRY_REACH)
                return random.nextInt(3) == 0 ? ForgePhase.SMITE : ForgePhase.FLURRY;
            return far < GRASP_LONG && random.nextBoolean() ? ForgePhase.GRASP : phaseTicks > 14 ? ForgePhase.SMITE : null;
        }
        return switch (weapon)
        {
            case NEEDLE -> far < LUNGE_FAR + 2 ? ForgePhase.LUNGE : null;
            case SCYTHE ->
            {
                raised.removeIf(wraith -> !wraith.isAlive());
                if (uses % 3 == 1 && raised.isEmpty())
                    yield ForgePhase.RAISE;
                if (isWarp() && far < GATHER_REACH && (far > REAP_REACH - 1 || uses % 2 == 0))
                    yield ForgePhase.GATHER;
                yield far < REAP_REACH - 1.5 ? ForgePhase.REAP : null;
            }
            case PIKE -> ForgePhase.THROW;
            case REPEATER -> ForgePhase.VOLLEY;
        };
    }

    /** Has him work one of his attacks now. */
    public void attack(ForgePhase phase)
    {
        if (phase != ForgePhase.FALTER)
        {
            uses++;
            attacks++;
        }
        shots = 0;
        cut = 0;
        caught = plunged = false;
        setPhase(phase);
        sound(phase == ForgePhase.FALTER ? VoidHeartSounds.FORGE_MASTER_BREAK : VoidHeartSounds.FORGE_MASTER_RAISE, position(), 3);
    }

    private boolean clear(ServerLevel level, LivingEntity foe)
    {
        return level.clip(new ClipContext(position().add(0, 2.5, 0), foe.position().add(0, foe.getBbHeight() / 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    private List<LivingEntity> foes(ServerLevel level, double reach)
    {
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 2, reach), entity -> isFoe(entity) && !struck.contains(entity));
    }

    private double round(Entity foe)
    {
        return Mth.wrapDegrees(bearing(foe.position()) - getYRot());
    }

    // The needle

    private void lunge(ServerLevel level, @Nullable LivingEntity foe)
    {
        int into = (phaseTicks - 1) % LUNGE_EACH, thrust = (phaseTicks - 1) / LUNGE_EACH;
        if (thrust >= LUNGES)
        {
            boolean threaded = level.getPlayers(player -> isFoe(player) && isHere(player)).stream().anyMatch(player -> threads(player) > 0);
            if (threaded)
                unseamNow();
            else
                rest();
            return;
        }
        if (into == 0)
            struck.clear();
        if (isWarp() && thrust > 0 && into == SEAM_AT && foe != null)
            seam(level, foe);
        // A thrust carries him past whoever it finds, so he must come right round for the next
        if (into < LUNGE_WINDUP - 4)
            face(foe, LUNGE_TURN);
        if (into == LUNGE_WINDUP)
            sound(VoidHeartSounds.FORGE_MASTER_THRUST, position(), 3);
        if (into < LUNGE_WINDUP || into >= LUNGE_WINDUP + LUNGE_TICKS)
            return;
        var was = position();
        for (int n = 0; n < 4; n++)
        {
            var on = position().add(ahead());
            // Straight on or not at all, his thrust never turned aside
            double floor = GisantStations.footing(ground, getX() + ahead().x * LUNGE_FAR / LUNGE_TICKS / 4, getY(), getZ() + ahead().z * LUNGE_FAR / LUNGE_TICKS / 4);
            if (Double.isNaN(floor) || !step(on, LUNGE_FAR / LUNGE_TICKS / 4))
                break;
        }
        var ahead = ahead();
        double went = position().subtract(was).horizontalDistance();
        for (var living : foes(level, 6))
        {
            var way = living.position().subtract(was);
            double along = way.x * ahead.x + way.z * ahead.z, across = Math.abs(-way.x * ahead.z + way.z * ahead.x);
            if (along < -0.5 || along > went + 4.5 || across > LUNGE_HALF || Math.abs(way.y) > 3 || !clear(level, living))
                continue;
            struck.add(living);
            if (living.hurtServer(level, damageSources().mobAttack(this), LUNGE_DAMAGE))
                RapierStrikes.puncture(level, living, getUUID(), RapierStrikes.anySlit(random), false);
        }
    }

    /** He steps through a seam to behind whom he goes for. */
    private void seam(ServerLevel level, LivingEntity foe)
    {
        var back = Vec3.directionFromRotation(0, foe.getYRot());
        for (int turn : new int[] { 0, 40, -40, 80, -80, 120, -120 })
        {
            var at = foe.position().subtract(back.yRot(turn * Mth.DEG_TO_RAD).scale(SEAM_BEHIND));
            double floor = GisantStations.footing(ground, at.x, foe.getY(), at.z);
            if (Double.isNaN(floor) || !stray && !ForgeHall.isFloor(at.x, floor, at.z))
                continue;
            inkAt(level, position());
            setPos(at.x, floor, at.z);
            turn(bearing(foe.position()));
            inkAt(level, position());
            sound(VoidHeartSounds.FORGE_MASTER_SEAM, position(), 3);
            return;
        }
    }

    private void inkAt(ServerLevel level, Vec3 at)
    {
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 2.5, at.z, 40, 0.7, 1.4, 0.7, 0.04);
    }

    private void unseamNow()
    {
        cut = 0;
        setPhase(ForgePhase.UNSEAM);
        sound(VoidHeartSounds.FORGE_MASTER_THREAD, position(), 4);
    }

    private void unseam(ServerLevel level, List<ServerPlayer> present)
    {
        var threaded = present.stream().filter(player -> threads(player) > 0).toList();
        if (cut >= UNSEAM_CUT || threaded.isEmpty())
        {
            threaded.forEach(player -> RapierStrikes.close(player, getUUID()));
            if (cut >= UNSEAM_CUT)
                sound(VoidHeartSounds.FORGE_MASTER_SNAP, position(), 3);
            rest();
            return;
        }
        if (phaseTicks < UNSEAM_TICKS - 4)
            return;
        for (var player : threaded)
        {
            int threads = threads(player);
            RapierStrikes.close(player, getUUID());
            // Far enough off, or behind a pier, the thread gives before they do
            if (distanceTo(player) > UNSEAM_REACH || !clear(level, player))
                continue;
            if (player.hurtServer(level, damageSources().source(RapierStrikes.UNSEAMING, this), UNSEAM_DAMAGE * threads))
                throwOff(player, player.position().add(player.position().subtract(position())), 0.8, 0.35);
        }
        sound(VoidHeartSounds.FORGE_MASTER_THRUST, position(), 4);
        rest();
    }

    // The scythe

    private void reap(ServerLevel level, int windup)
    {
        if (phaseTicks == windup)
            sound(VoidHeartSounds.FORGE_MASTER_SWEEP, position(), 4);
        for (var foe : foes(level, REAP_REACH))
        {
            double far = far(foe);
            // Close in to him one is under its shaft
            if (far > REAP_REACH || far < REAP_INSIDE || foe.getY() > getY() + 3.5 || !ForgeForms.reaps(phase(), phaseTicks, round(foe)) || !clear(level, foe))
                continue;
            struck.add(foe);
            if (foe.hurtServer(level, damageSources().mobAttack(this), REAP_DAMAGE))
                throwOff(foe, position(), 0.7, 0.35);
        }
    }

    private void gather(ServerLevel level, List<ServerPlayer> present, @Nullable LivingEntity foe)
    {
        if (phaseTicks < 14)
            face(foe);
        if (phaseTicks == 8)
            sound(VoidHeartSounds.FORGE_MASTER_THREAD, position(), 5);
        if (phaseTicks >= 8 && phaseTicks < GATHER_WINDUP)
        {
            for (var player : present)
            {
                if (far(player) < GATHER_REACH && far(player) > 1.6 && Math.abs(player.getY() - getY()) < 6)
                    PlayerPull.toward(player, position(), GATHER_PULL);
            }
        }
        reap(level, GATHER_WINDUP);
        if (phaseTicks >= GATHER_WINDUP + GATHER_TICKS + GATHER_REST)
            rest();
    }

    private void raise(ServerLevel level)
    {
        if (phaseTicks == RAISE_AT)
        {
            sound(VoidHeartSounds.FORGE_MASTER_STROKE, position(), 3);
            int count = Math.min(RAISED_MOST, 1 + Math.max(1, party.participants().size()));
            for (int n = 0; n < count; n++)
                raiseOne(level, getYRot() + (n % 2 == 0 ? 1 : -1) * (60 + 40 * (n / 2)));
        }
        if (phaseTicks >= RAISE_TICKS)
            rest();
    }

    private void raiseOne(ServerLevel level, float bearing)
    {
        var at = position().add(Vec3.directionFromRotation(0, bearing).scale(SPREAD));
        double floor = GisantStations.footing(ground, at.x, getY(), at.z);
        var wraith = Double.isNaN(floor) ? null : VoidHeartEntities.WRAITH.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (wraith == null)
            return;
        wraith.snapTo(at.x, floor, at.z, getYRot(), 0);
        wraith.finalizeSpawn(level, level.getCurrentDifficultyAt(wraith.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        wraith.setTarget(getTarget());
        level.addFreshEntity(wraith);
        raised.add(wraith);
        WraithStain.under(level, wraith.position(), 1.3F, 6, 20);
    }

    /** What he raised goes with the scythe, and his spear and his bolts with him. */
    private void dismiss()
    {
        for (var wraith : raised)
        {
            if (wraith.isAlive() && wraith.level() instanceof ServerLevel level)
            {
                level.sendParticles(ParticleTypes.SQUID_INK, wraith.getX(), wraith.getY() + 1, wraith.getZ(), 16, 0.3, 0.6, 0.3, 0.03);
                wraith.discard();
            }
        }
        raised.clear();
        if (spear != null)
            spear.discard();
        spear = null;
        if (level() instanceof ServerLevel level)
            bolts(level).forEach(bolt -> bolt.snap(level));
    }

    // The pike

    private void throwPike(ServerLevel level, @Nullable LivingEntity foe)
    {
        if (phaseTicks < THROW_WINDUP)
            face(foe);
        if (phaseTicks == THROW_WINDUP)
        {
            var hand = position().add(ahead().scale(2)).add(0, 4, 0);
            var at = foe == null ? position().add(ahead().scale(12)) : foe.position().add(0, 0.4, 0);
            var thrown = new ThrownBlightSpear(level, this, new ItemStack(isWarp() ? VoidHeartItems.WARP_BLIGHT_SPEAR : VoidHeartItems.VOID_BLIGHT_SPEAR));
            thrown.pickup = AbstractArrow.Pickup.DISALLOWED;
            thrown.setPos(hand);
            double ticks = at.distanceTo(hand) / THROW_SPEED;
            var way = at.subtract(hand).normalize().scale(THROW_SPEED);
            // An arrow falls a twentieth of a block a tick faster each tick
            thrown.shoot(way.x, way.y + 0.025 * ticks, way.z, (float) way.add(0, 0.025 * ticks, 0).length(), 0);
            level.addFreshEntity(thrown);
            spear = thrown;
            hold(Weapon.PIKE, true);
            sound(VoidHeartSounds.FORGE_MASTER_THRUST, position(), 4);
        }
        if (phaseTicks < THROW_TICKS)
            return;
        if (!isWarp() || spear == null)
            setPhase(ForgePhase.STOMP);
        else if (spear.isHoleOpen() && spear.holeAge(0) >= FALLS_AT)
        {
            setPhase(ForgePhase.PLUNGE);
            sound(VoidHeartSounds.FORGE_MASTER_SEAM, position(), 4);
        }
        else if (phaseTicks > THROW_WAIT || spear.isRemoved())
            setPhase(ForgePhase.STOMP);
    }

    private void stomp(ServerLevel level)
    {
        if (StrokeRings.of(ForgePhase.STOMP).strikes(phaseTicks))
        {
            sound(VoidHeartSounds.FORGE_MASTER_STOMP, position(), 4);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.STONE.defaultBlockState()), getX(), getY() + 0.1, getZ(), 40, 1.4, 0.1, 1.4, 0.1);
        }
        boolean back = spear == null || spear.isRemoved();
        int rung = STOMP_FIRST + STOMP_EVERY * (STOMPS - 1) + (int) (RING_REACH / RING_SPEED);
        if (back && isOut())
            hold(Weapon.PIKE, false);
        if (back && phaseTicks >= rung || phaseTicks > STOMP_MOST)
        {
            catchPike();
            rest();
        }
    }

    private void catchPike()
    {
        if (spear != null)
            spear.discard();
        spear = null;
        if (weapon() == Weapon.PIKE)
            hold(Weapon.PIKE, false);
    }

    private void plunge(ServerLevel level)
    {
        if (phaseTicks == 1)
            WraithStain.under(level, position(), 2, SINK_TICKS, 10);
        if (!plunged && phaseTicks >= SINK_TICKS)
        {
            plunged = true;
            if (spear != null && spear.isHoleOpen())
            {
                var hole = spear.holeCenter();
                for (double lower = 0; lower <= 4; lower += 0.5)
                {
                    double floor = GisantStations.footing(ground, hole.x, hole.y - lower, hole.z);
                    if (Double.isNaN(floor))
                        continue;
                    setPos(hole.x, floor, hole.z);
                    break;
                }
                spear.fallenThrough(this);
                sound(VoidHeartSounds.FORGE_MASTER_SEAM, position(), 5);
            }
        }
        if (phaseTicks == SINK_TICKS + 10)
            catchPike();
        if (phaseTicks >= PLUNGE_TICKS)
            rest();
    }

    // The repeater

    private void volley(ServerLevel level, List<ServerPlayer> present, @Nullable LivingEntity foe)
    {
        int count = VOLLEY_BOLTS + Math.min(4, Math.max(0, present.size() - 1));
        LivingEntity aimed = present.isEmpty() ? foe : present.get(shots % present.size());
        face(aimed);
        if (phaseTicks >= VOLLEY_WINDUP && (phaseTicks - VOLLEY_WINDUP) % VOLLEY_EVERY == 0 && shots < count)
        {
            shots++;
            if (aimed != null)
                loose(level, aimed);
        }
        if (phaseTicks < VOLLEY_WINDUP + VOLLEY_EVERY * count + VOLLEY_REST)
            return;
        if (isWarp() && bolts(level).stream().anyMatch(bolt -> bolt.held() != null))
            setPhase(ForgePhase.CINCH);
        else
            rest();
    }

    private List<ForgeBolt> bolts(ServerLevel level)
    {
        // However far off: one may hold somebody at the far side of the hall from him
        return List.copyOf(level.getEntities(ForgeContent.BOLT, bolt -> bolt.getOwner() == this));
    }

    private void loose(ServerLevel level, LivingEntity at)
    {
        var hand = position().add(ahead().scale(2.6)).add(0, 3, 0);
        var middle = at.getBoundingBox().getCenter();
        // A little ahead of whoever keeps going
        var known = at instanceof ServerPlayer player ? player.getKnownMovement() : at.getDeltaMovement();
        middle = middle.add(known.multiply(1, 0, 1).scale(middle.distanceTo(hand) / BOLT_SPEED * 0.6));
        level.addFreshEntity(new ForgeBolt(level, this, hand, middle.subtract(hand).normalize().scale(BOLT_SPEED)));
        sound(VoidHeartSounds.FORGE_MASTER_LOOSE, hand, 3);
    }

    private void cinch(ServerLevel level)
    {
        if (phaseTicks == CINCH_AT)
        {
            sound(VoidHeartSounds.FORGE_MASTER_THREAD, position(), 5);
            bolts(level).forEach(ForgeBolt::reel);
        }
        if (phaseTicks >= CINCH_TICKS)
            rest();
    }

    // His hammer, and the arm he was making

    private void leapOver(ServerLevel level, int windup, int ticks)
    {
        if (phaseTicks <= windup || phaseTicks > windup + ticks)
            return;
        double t = (double) (phaseTicks - windup) / ticks;
        var at = from.lerp(to, t);
        setPos(at.x, at.y + ForgeForms.leap(t) * Math.min(1, from.distanceTo(to) / 6), at.z);
        if (phaseTicks == windup + ticks)
        {
            sound(VoidHeartSounds.FORGE_MASTER_STOMP, position(), 4);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, PalatineContent.STONE.defaultBlockState()), getX(), getY() + 0.1, getZ(), 50, 1.6, 0.1, 1.6, 0.1);
        }
    }

    private void smite(ServerLevel level, @Nullable LivingEntity foe)
    {
        if (phaseTicks < LEAP_WINDUP - 1)
            face(foe);
        if (phaseTicks == LEAP_WINDUP - 1)
        {
            from = to = position();
            if (foe != null)
            {
                // Down on where they stand, or as near it as he has room for
                for (double back = 0; back <= 6; back += 0.5)
                {
                    var at = foe.position().add(position().subtract(foe.position()).multiply(1, 0, 1).normalize().scale(back));
                    double floor = GisantStations.footing(ground, at.x, getY(), at.z);
                    if (Double.isNaN(floor))
                        continue;
                    to = new Vec3(at.x, floor, at.z);
                    break;
                }
            }
            WraithStain.under(level, to, (float) SMITE_RADIUS, LEAP_TICKS, 12);
        }
        leapOver(level, LEAP_WINDUP, LEAP_TICKS);
        if (phaseTicks == SMITE_LAND)
        {
            for (var living : foes(level, SMITE_RADIUS + 1))
            {
                if (far(living) > SMITE_RADIUS || living.getY() > getY() + 3)
                    continue;
                struck.add(living);
                if (living.hurtServer(level, damageSources().mobAttack(this), SMITE_DAMAGE))
                    throwOff(living, position(), 0.8, 0.5);
            }
        }
        if (phaseTicks >= SMITE_TICKS)
            rest();
    }

    private void grasp(ServerLevel level, @Nullable LivingEntity foe)
    {
        if (phaseTicks < GRASP_WINDUP - 6)
            face(foe);
        if (phaseTicks == GRASP_WINDUP - 6)
        {
            for (double far = 2.5; far <= GRASP_LONG; far += GRASP_HALF * 1.5)
                WraithStain.under(level, position().add(ahead().scale(far)), (float) GRASP_HALF, 6, GRASP_TICKS + 4);
        }
        if (phaseTicks == GRASP_WINDUP)
            sound(VoidHeartSounds.FORGE_MASTER_THRUST, position(), 4);
        if (phaseTicks > GRASP_WINDUP && phaseTicks <= GRASP_WINDUP + GRASP_TICKS)
        {
            double out = GRASP_LONG * ForgeForms.grasp(phaseTicks);
            var ahead = ahead();
            for (var living : foes(level, GRASP_LONG))
            {
                var way = living.position().subtract(position());
                double along = way.x * ahead.x + way.z * ahead.z, across = Math.abs(-way.x * ahead.z + way.z * ahead.x);
                if (along < 0 || along > out || across > GRASP_HALF || Math.abs(way.y) > 3 || !clear(level, living))
                    continue;
                struck.add(living);
                if (!living.hurtServer(level, damageSources().mobAttack(this), GRASP_DAMAGE))
                    continue;
                caught = true;
                var back = position().subtract(living.position()).multiply(1, 0, 1);
                double pull = Math.max(0, back.length() - 3) * 0.13;
                back = back.normalize().scale(pull);
                living.setDeltaMovement(back.x, 0.38, back.z);
                living.syncVelocity = true;
            }
        }
        if (phaseTicks < GRASP_WINDUP + GRASP_TICKS + GRASP_REST)
            return;
        if (caught)
            setPhase(ForgePhase.FLURRY);
        else
            rest();
    }

    private void flurry(ServerLevel level, @Nullable LivingEntity foe)
    {
        int into = (phaseTicks - 1) % FLURRY_EACH, blow = (phaseTicks - 1) / FLURRY_EACH;
        if (blow >= FLURRY_BLOWS)
        {
            if (phaseTicks >= FLURRY_BLOWS * FLURRY_EACH + FLURRY_REST)
                rest();
            return;
        }
        if (into == 0)
            struck.clear();
        if (into < FLURRY_BLOW - 3)
        {
            face(foe);
            if (foe != null && far(foe) > 3)
                step(foe.position(), STRIDE);
        }
        if (into != FLURRY_BLOW)
            return;
        sound(blow == FLURRY_BLOWS - 1 ? VoidHeartSounds.FORGE_MASTER_STOMP : VoidHeartSounds.FORGE_MASTER_SWEEP, position(), 3);
        for (var living : foes(level, FLURRY_REACH))
        {
            if (far(living) > FLURRY_REACH || living.getY() > getY() + 4 || far(living) > 1.2 && Math.abs(round(living)) > FLURRY_HALF || !clear(level, living))
                continue;
            struck.add(living);
            if (living.hurtServer(level, damageSources().mobAttack(this), FLURRY_DAMAGE))
                throwOff(living, position(), 0.25, 0.15);
        }
    }

    // Blows

    private float share()
    {
        return switch (phase())
        {
            case WORK -> WORK_SHARE;
            case TEMPER -> TEMPER_SHARE;
            case SHATTER -> SHATTER_SHARE;
            case FALTER -> FALTER_SHARE;
            default -> 1;
        };
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        // Whoever joins with this blow is counted first, as they change how much health he has
        if (source.getEntity() instanceof ServerPlayer player && !player.isSpectator())
            FightParties.engage(this, player);
        float told = damage * share(), least = getMaxHealth() * arsenal().floor();
        boolean hurt = super.hurtServer(level, source, least <= 0 ? told : Math.max(0.01F, Math.min(told, getHealth() - least + 0.01F)));
        if (!hurt)
            return false;
        if (phase() == ForgePhase.WORK && source.getEntity() != null)
            wake();
        tempered += phase() == ForgePhase.TEMPER ? told : 0;
        cut += told;
        return true;
    }

    /** Skips to where all his weapons are broken. */
    public void lastNow()
    {
        dismiss();
        for (var weapon : Weapon.values())
            setArsenal(arsenal().with(weapon, State.BROKEN));
        setHealth(Math.min(getHealth(), getMaxHealth() * FLOORS[1]));
        armOrLast();
    }

    /** Puts one of his weapons in his hands, as good as new or improved. */
    public void arm(Weapon weapon, boolean warp)
    {
        dismiss();
        uses = 0;
        setArsenal(arsenal().with(weapon, warp ? State.WARP : State.WHOLE));
        setHealth(Math.max(getHealth(), getMaxHealth() * Math.min(1, arsenal().floor() + 0.1F)));
        hold(weapon, false);
        rest();
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel && dead)
        {
            dismiss();
            bossEvent.setVisible(false);
        }
    }

    @Override
    protected void fell(ServerLevel level, Set<UUID> fighters)
    {
        var all = new HashSet<>(fighters);
        all.addAll(party.participants());
        PalatineBosses.fell(level.getServer(), PalatineBoss.FORGE_MASTER, all);
        // Felled in the air, he sinks to his floor first
        PalatineBosses.leave(level, PalatineBoss.FORGE_MASTER, new Vec3(getX(), home == null ? getY() : Math.min(home.y, getY()), getZ()), getYRot(), DEATH_TICKS);
    }

    @Override
    protected void tickDeath()
    {
        deathTime++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (home != null && getY() > home.y)
            setPos(getX(), Math.max(home.y, getY() - 0.4), getZ());
        if (deathTime % 2 == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + TALL * 0.4, getZ(), 8, 0.9, TALL * 0.25, 0.9, 0.03);
        if (deathTime >= DEATH_TICKS && !isRemoved())
        {
            level.broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (!level().isClientSide())
            dismiss();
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
