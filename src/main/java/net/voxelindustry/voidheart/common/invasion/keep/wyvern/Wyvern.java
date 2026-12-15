package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.FloatingEye;
import net.voxelindustry.voidheart.common.content.mob.Talons;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernTactics.Move;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A keep's Wyvern: an automaton of riveted plates with canvas wings on iron spars, built in a bay of its hangar and ridden by a Fallen Knight. It patrols
 * wide round its keep and makes passes at whoever it finds within its reach, players and their creatures: a strafing run breathing void fire on the ground
 * ahead, a dive that seizes one small enough under open sky and drops them from high up unless struck, or a low pass for its rider's couched lance. Downed,
 * it falls in a spiral, its Knight jumping clear, and breaks apart on the ground, its wreck crumbling a while later as its bay builds it again.
 * <p>
 * It is never saved: its bay, which its keep remembers, sends it out again once its hangar is next loaded. Its rider and its catch ride it, the one on its
 * back and the other in its talons.
 */
public class Wyvern extends FloatingEye implements Talons
{
    // No wider than the two blocks between its hangar's front and the inner wall it climbs up between
    public static final float WIDTH  = 1.8F;
    public static final float HEIGHT = 1.8F;
    /** How far apart the body is tried along a low pass, under a block so none slips between two tries. */
    private static final double SWEEP_STEP = 0.5;

    public enum Phase
    {
        /** In its bay, its frame growing. */
        ASSEMBLING,
        /** Flying out of its bay. */
        LAUNCH,
        PATROL,
        /** Flying to where its next pass starts. */
        LINE_UP,
        BREATH,
        LANCE,
        DIVE,
        CARRY,
        /** Downed and falling. */
        CRASH,
        /** Broken apart on the ground. */
        WRECK
    }

    private static final EntityDataAccessor<Byte>      DATA_PHASE     = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float>     DATA_BUILT     = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer>   DATA_BREATH    = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_BREATH_END = SynchedEntityData.defineId(Wyvern.class, EntityDataSerializers.VECTOR3);

    /** Where its maw is, ahead of and over its feet, along its heading. */
    public static final double MAW_AHEAD  = 2.5;
    public static final double MAW_HEIGHT = 1.3;
    // Where its Knight's feet are set, so its hips sit on the saddle, its legs forward over the plates
    private static final double RIDER_SEAT = 0.76;
    private static final int    EXPERIENCE   = 40;
    private static final double TURN_RATE    = 0.08;
    private static final double RUN_TURN     = 0.18;
    private static final double WALL_REACH   = 2.0;
    private static final float  FACE_DEGREES = 6;
    private static final float  PITCH_MOST   = 30;
    /**
     * Out of its bay it flies level this far, just clear of the hangar's front and short of the inner wall before it, then climbs straight up over the keep's
     * roof, for at most so long. Striking anything overhead as it climbs, it flies on level this much further first.
     */
    private static final double LAUNCH_CLEAR = 6;
    private static final double LAUNCH_BUMP  = 1;
    private static final double LAUNCH_LEAN  = 0.02;
    private static final int    LAUNCH_MOST  = 300;
    private static final double LINED_UP     = 3;
    private static final int    FLAP_EVERY   = 18;
    private static final int    SCREECH_EVERY = 300;
    private static final int    FLOOR_SCAN   = 12;

    private long  keepNode = -1;
    private int   bay      = -1;
    private Vec3  home     = Vec3.ZERO;
    /** Loaded from a save, as only one carrying a creature off is; unsaved. */
    private boolean fromSave;
    private boolean homeSet;
    private float launchYaw;
    private @Nullable Vec3 launchedFrom;
    private double launchClear = LAUNCH_CLEAR;
    private int   phaseTicks;
    private long  restUntil;
    private @Nullable UUID foeId;
    private @Nullable Move move;
    private @Nullable Move lastMove;
    private WyvernFlight.@Nullable Run run;
    private Vec3  dropAt = Vec3.ZERO;
    private boolean struckWithLance;
    private @Nullable DamageSource downedBy;
    private boolean playerDowned;
    private int   crashTicks;

    public Wyvern(EntityType<? extends Wyvern> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return eyeAttributes(WyvernBalance.HEALTH, 8, WyvernBalance.PATROL_SPEED)
                .add(Attributes.ARMOR, WyvernBalance.ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, WyvernBalance.SIGHT * 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.PATROL.ordinal());
        builder.define(DATA_BUILT, 1F);
        builder.define(DATA_BREATH, 0);
        builder.define(DATA_BREATH_END, new Vector3f());
    }

    @Override
    protected void registerGoals()
    {
        // It picks its own passes from on high
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.WYVERN;
    }

    // State --------------------------------------------------------------------------------------------------------------

    /**
     * Ties it to a keep and a bay of its hangar, round which it patrols, and from which it flies out facing a way.
     *
     * @param home the keep's tear, at its base
     */
    public void serve(long keepNode, int bay, Vec3 home, float launchYaw)
    {
        this.keepNode = keepNode;
        this.bay = bay;
        this.home = home;
        homeSet = true;
        this.launchYaw = launchYaw;
    }

    public long keepNode()
    {
        return keepNode;
    }

    public int bay()
    {
        return bay;
    }

    public Vec3 home()
    {
        return home;
    }

    public Phase phase()
    {
        return Phase.values()[entityData.get(DATA_PHASE)];
    }

    void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
    }

    /** How whole it stands in its bay, from 0 to 1. */
    public float built()
    {
        return entityData.get(DATA_BUILT);
    }

    /** Stands it in its bay, built so far, to grow there. */
    public void assemble(float built)
    {
        entityData.set(DATA_BUILT, Mth.clamp(built, 0, 1));
        if (phase() != Phase.ASSEMBLING)
            setPhase(Phase.ASSEMBLING);
    }

    /** Sends it out of its bay whole. */
    public void launch()
    {
        entityData.set(DATA_BUILT, 1F);
        setYRot(launchYaw);
        yBodyRot = launchYaw;
        yHeadRot = launchYaw;
        launchedFrom = position();
        launchClear = LAUNCH_CLEAR;
        setPhase(Phase.LAUNCH);
        playSound(VoidHeartSounds.WYVERN_SCREECH, 4, 0.9F);
    }

    /** How long its breath has charged and fired, from 1, or 0 when it isn't breathing. */
    public int breathTicks()
    {
        return entityData.get(DATA_BREATH);
    }

    public boolean isBreathing()
    {
        int ticks = breathTicks();
        return VoidFireBeam.isFiring(ticks) && !VoidFireBeam.isOver(ticks);
    }

    public Vec3 breathEnd()
    {
        var end = entityData.get(DATA_BREATH_END);
        return new Vec3(end.x(), end.y(), end.z());
    }

    /** Where its breath leaves its maw, at a partial tick. */
    public Vec3 maw(float partialTicks)
    {
        var heading = Vec3.directionFromRotation(0, getViewYRot(partialTicks));
        return getPosition(partialTicks).add(heading.scale(MAW_AHEAD)).add(0, MAW_HEIGHT, 0);
    }

    public boolean isDowned()
    {
        var phase = phase();
        return phase == Phase.CRASH || phase == Phase.WRECK;
    }

    /** Its Knight, while it rides it. */
    public @Nullable FallenKnight rider()
    {
        for (var passenger : getPassengers())
        {
            if (passenger instanceof FallenKnight knight)
                return knight;
        }
        return null;
    }

    /** What it holds in its talons. */
    public @Nullable LivingEntity carried()
    {
        for (var passenger : getPassengers())
        {
            if (passenger instanceof LivingEntity living && holdsInTalons(living))
                return living;
        }
        return null;
    }

    /** Sets a Knight on its back, who rides it until it is downed. */
    public void mount(FallenKnight knight)
    {
        knight.setNoAi(true);
        knight.startRiding(this, true, true);
    }

    // Riding -------------------------------------------------------------------------------------------------------------

    @Override
    public boolean holdsInTalons(Entity passenger)
    {
        return !(passenger instanceof KeepTroop);
    }

    /** Nothing climbs onto it: its Knight is set there and its catch seized, both by a forced ride. */
    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return false;
    }

    @Override
    public boolean hasExactlyOnePlayerPassenger()
    {
        return false;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger()
    {
        return null;
    }

    /** Its Knight sits on its back, its catch hangs under its legs. */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale)
    {
        if (!holdsInTalons(passenger))
            return new Vec3(0, RIDER_SEAT, -0.15);
        return new Vec3(0, -passenger.getBbHeight() - 0.05 + passenger.getVehicleAttachmentPoint(this).y, 0.35);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
    {
        return passenger.position();
    }

    @Override
    public float getPickRadius()
    {
        return phase() == Phase.CARRY ? 0.5F : 0;
    }

    @Override
    public boolean canBePickedFromInside()
    {
        return phase() == Phase.CARRY;
    }

    // Blows --------------------------------------------------------------------------------------------------------------

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        return phase() == Phase.ASSEMBLING || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (isDowned())
            return false;
        boolean hurt = super.hurtServer(level, source, amount);
        // A blow while it carries someone makes it let go, wherever it is
        if (hurt && phase() == Phase.CARRY && (source.getEntity() != null || source.getDirectEntity() != null))
            letGo(level);
        if (hurt && source.getEntity() instanceof LivingEntity striker && foe(striker) && (phase() == Phase.PATROL || phase() == Phase.LAUNCH))
            restUntil = 0;
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel server)
        {
            if (carried() != null)
                letGo(server);
            downedBy = source;
            playerDowned = lastHurtByPlayerMemoryTime > 0;
            entityData.set(DATA_BREATH, 0);
            setJawsOpen(false);
            KeepWyverns.downed(server, this);
            playSound(VoidHeartSounds.WYVERN_SCREECH, 5, 0.6F);
        }
        super.die(source);
        if (level() instanceof ServerLevel)
            setPhase(Phase.CRASH);
    }

    /** Its loot falls with its wreck, not from where it was downed in the air. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source)
    {
        if (phase() == Phase.WRECK)
            super.dropAllDeathLoot(level, source);
    }

    @Override
    protected void tickDeath()
    {
        deathTime = Math.min(deathTime + 1, 19);
        if (!(level() instanceof ServerLevel level) || isRemoved())
            return;
        if (phase() == Phase.WRECK)
        {
            if (++crashTicks >= WyvernBalance.WRECK_TICKS)
                crumble(level);
            return;
        }
        if (phase() != Phase.CRASH)
            setPhase(Phase.CRASH);
        var motion = WyvernFlight.crash(getDeltaMovement(), crashTicks++);
        setDeltaMovement(motion);
        face(motion, 20);
        if (crashTicks % 2 == 0)
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + HEIGHT * 0.6, getZ(), 3, 0.5, 0.3, 0.5, 0.02);
        if (crashTicks % 4 == 0)
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + HEIGHT * 0.5, getZ(), 1, 0.4, 0.2, 0.4, 0);
        double above = aboveGround();
        if (rider() != null && above <= WyvernBalance.JUMP_CLEAR)
            jumpClear(level);
        if (onGround() || verticalCollision || horizontalCollision && crashTicks > 10 || crashTicks > WyvernBalance.CRASH_MOST)
            impact(level);
    }

    /** It strikes the ground and breaks apart: its loot falls, its Knight is thrown clear, and it lies as a wreck. */
    private void impact(ServerLevel level)
    {
        if (rider() != null)
            jumpClear(level);
        setDeltaMovement(Vec3.ZERO);
        setXRot(0);
        setPhase(Phase.WRECK);
        crashTicks = 0;
        var center = getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 2, 0.6, 0.3, 0.6, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 30, 1.4, 0.5, 1.4, 0.04);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), center.x, center.y, center.z, 40, 1.2, 0.4, 1.2, 0.2);
        var under = level.getBlockState(blockPosition().below());
        if (!under.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), center.x, getY(), center.z, 40, 1.6, 0.1, 1.6, 0.25);
        playSound(VoidHeartSounds.WYVERN_CRASH, 4, 0.8F);
        if (downedBy != null)
        {
            if (playerDowned)
                lastHurtByPlayerMemoryTime = Math.max(lastHurtByPlayerMemoryTime, 100);
            dropAllDeathLoot(level, downedBy);
        }
    }

    /** Its wreck goes to rust and ash, dropping nothing more. */
    private void crumble(ServerLevel level)
    {
        var center = getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.ASH, center.x, center.y, center.z, 60, 1.4, 0.4, 1.4, 0.02);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RAW_IRON_BLOCK.defaultBlockState()), center.x, center.y, center.z, 30, 1.4, 0.3, 1.4, 0.1);
        level.playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.4F, 0.5F);
        remove(RemovalReason.KILLED);
    }

    /** Its Knight leaps from its back and fights on afoot, then keeps to its hangar. */
    private void jumpClear(ServerLevel level)
    {
        var knight = rider();
        if (knight == null)
            return;
        knight.stopRiding();
        knight.setNoAi(false);
        knight.resetFallDistance();
        var side = Vec3.directionFromRotation(0, getYRot() + 90).scale(0.5);
        knight.setDeltaMovement(side.x, 0.4, side.z);
        knight.needsSync = true;
        KeepWyverns.dismounted(level, this, knight, downedBy != null && downedBy.getEntity() instanceof LivingEntity downer ? downer : getTarget());
    }

    private double aboveGround()
    {
        var pos = BlockPos.containing(getX(), getY() + 0.5, getZ()).mutable();
        for (int down = 0; down < FLOOR_SCAN; down++)
        {
            pos.move(0, -1, 0);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty())
                return getY() - (pos.getY() + shape.max(Direction.Axis.Y));
        }
        return FLOOR_SCAN;
    }

    // Ticking ------------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (!homeSet)
        {
            home = position().subtract(0, WyvernBalance.PATROL_HEIGHT, 0);
            homeSet = true;
        }
        phaseTicks++;
        switch (phase())
        {
            case ASSEMBLING -> setDeltaMovement(Vec3.ZERO);
            case LAUNCH -> launching();
            case PATROL -> patrol(level);
            case LINE_UP -> lineUp(level);
            case BREATH -> breathe(level);
            case LANCE -> lance(level);
            case DIVE -> dive(level);
            case CARRY -> carry(level);
            default ->
            {
            }
        }
        if (phase() != Phase.ASSEMBLING && (tickCount + getId()) % FLAP_EVERY == 0)
            playSound(VoidHeartSounds.WYVERN_FLAP, 3, 0.8F + random.nextFloat() * 0.2F);
        if (phase() == Phase.PATROL && (tickCount + getId()) % SCREECH_EVERY == 0)
            playSound(VoidHeartSounds.WYVERN_SCREECH, 5, 0.9F + random.nextFloat() * 0.2F);
    }

    private void launching()
    {
        var out = Vec3.directionFromRotation(0, launchYaw);
        if (launchedFrom == null)
            launchedFrom = position();
        double gone = position().subtract(launchedFrom).horizontalDistance();
        if (gone >= launchClear && verticalCollision && !onGround())
            launchClear = gone + LAUNCH_BUMP;
        boolean clear = gone >= launchClear;
        var wanted = clear ? new Vec3(out.x * LAUNCH_LEAN, 1, out.z * LAUNCH_LEAN) : new Vec3(out.x, 0.02, out.z);
        fly(wanted.normalize().scale(WyvernBalance.PATROL_SPEED), clear ? RUN_TURN : TURN_RATE, false);
        if (getY() >= home.y + WyvernBalance.PATROL_HEIGHT - LAUNCH_CLEAR || phaseTicks > LAUNCH_MOST)
            setPhase(Phase.PATROL);
    }

    private void patrol(ServerLevel level)
    {
        if (carried() != null)
        {
            letGo(level);
            return;
        }
        var toward = WyvernFlight.patrol(home, getUUID().getLeastSignificantBits(), level.getGameTime()).subtract(position());
        fly(toward.normalize().scale(WyvernBalance.PATROL_SPEED), TURN_RATE, true);
        if (level.getGameTime() < restUntil || (tickCount + getId()) % WyvernBalance.LOOK_EVERY != 0)
            return;
        var foe = spot(level);
        if (foe != null)
            goFor(level, foe);
    }

    /** Whoever struck it last if still a foe, else the nearest foe in sight below it within its keep's reach. */
    private @Nullable LivingEntity spot(ServerLevel level)
    {
        if (getLastHurtByMob() != null && foe(getLastHurtByMob()) && getSensing().hasLineOfSight(getLastHurtByMob()))
            return getLastHurtByMob();
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        double sight = WyvernBalance.SIGHT;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(sight, sight * 1.5, sight), this::foe))
        {
            double distance = living.distanceToSqr(this);
            if (distance < nearest && getSensing().hasLineOfSight(living))
            {
                nearest = distance;
                best = living;
            }
        }
        return best;
    }

    /** Whether it goes for a creature: a player in survival, or a player's creature or pet, within its keep's reach. */
    public boolean foe(LivingEntity living)
    {
        if (!living.isAlive() || living.isSpectator() || living == this || living.getVehicle() == this)
            return false;
        boolean mine = living instanceof Player player ? !player.isCreative()
                : living instanceof OwnableEntity owned && owned.getOwnerReference() != null;
        return mine && WyvernFlight.inReach(home, living.position()) && canAttack(living);
    }

    /** Picks a pass at a foe and flies to where it starts. */
    public void goFor(ServerLevel level, LivingEntity foe)
    {
        foeId = foe.getUUID();
        setTarget(foe);
        move = WyvernTactics.choose(rider() != null, snatchable(level, foe), lowClear(level, foe), lastMove, random.nextDouble());
        run = switch (move)
        {
            case BREATH -> WyvernFlight.strafe(foe.position(), position());
            case LANCE -> WyvernFlight.lance(foe.position(), position());
            case SNATCH -> null;
        };
        setPhase(move == Move.SNATCH ? Phase.DIVE : Phase.LINE_UP);
        if (move == Move.SNATCH)
            playSound(VoidHeartSounds.WYVERN_SCREECH, 5, 1.2F);
    }

    /** Makes this pass at a foe now, if it is open to it, for commands and tests; tells whether it set out. */
    public boolean forcePass(ServerLevel level, LivingEntity foe, Move wanted)
    {
        if (wanted == Move.SNATCH && !snatchable(level, foe) || wanted == Move.LANCE && (rider() == null || !lowClear(level, foe)))
            return false;
        lastMove = null;
        foeId = foe.getUUID();
        setTarget(foe);
        move = wanted;
        run = switch (wanted)
        {
            case BREATH -> WyvernFlight.strafe(foe.position(), position());
            case LANCE -> WyvernFlight.lance(foe.position(), position());
            case SNATCH -> null;
        };
        setPhase(wanted == Move.SNATCH ? Phase.DIVE : Phase.LINE_UP);
        return true;
    }

    private @Nullable LivingEntity foe(ServerLevel level)
    {
        return foeId != null && level.getEntity(foeId) instanceof LivingEntity living && foe(living) ? living : null;
    }

    /** Whether a foe is small enough to seize and stands on the ground with open sky over it. */
    boolean snatchable(ServerLevel level, LivingEntity foe)
    {
        if (!foe.onGround() || foe.isPassenger() || foe.isVehicle() || foe.getBbWidth() > WyvernBalance.SEIZES_WIDTH
            || foe.getBbHeight() > WyvernBalance.SEIZES_HEIGHT)
            return false;
        var top = foe.getEyePosition();
        var sky = top.add(0, WyvernBalance.OPEN_SKY, 0);
        return level.clip(new ClipContext(top, sky, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, foe)).getType() == HitResult.Type.MISS;
    }

    /** Whether the way of a low pass over a foe is clear of the ground and walls for the whole body, not only its middle. */
    boolean lowClear(ServerLevel level, LivingEntity foe)
    {
        var pass = WyvernFlight.lance(foe.position(), position());
        var mid = foe.position().add(0, WyvernBalance.LANCE_HEIGHT, 0);
        return swept(level, pass.start(), mid) && swept(level, mid, pass.end());
    }

    /** Whether the body, its feet moved from one point to the other, meets no block on the way. */
    private boolean swept(ServerLevel level, Vec3 from, Vec3 to)
    {
        var way = to.subtract(from);
        int steps = Math.max(1, Mth.ceil(way.length() / SWEEP_STEP));
        for (int i = 0; i <= steps; i++)
        {
            var at = from.add(way.scale((double) i / steps));
            if (!level.noBlockCollision(this, new AABB(at.x - WIDTH * 0.5, at.y, at.z - WIDTH * 0.5, at.x + WIDTH * 0.5, at.y + HEIGHT, at.z + WIDTH * 0.5)))
                return false;
        }
        return true;
    }

    private void lineUp(ServerLevel level)
    {
        var foe = foe(level);
        if (foe == null || run == null || phaseTicks > WyvernBalance.LINE_UP_TICKS)
        {
            pullOut(level);
            return;
        }
        var toward = run.start().subtract(position());
        if (move == Move.BREATH && breathTicks() == 0 && toward.length() < WyvernBalance.RUN_SPEED * VoidFireBeam.CHARGE_TICKS)
            startBreath();
        // A breath spent while still lining up ends the pass, as one spent on the run does
        if (move == Move.BREATH && breathTicks() > 0 && breathTick(level))
        {
            pullOut(level);
            return;
        }
        if (toward.length() < LINED_UP)
        {
            struckWithLance = false;
            setPhase(move == Move.LANCE ? Phase.LANCE : Phase.BREATH);
            if (move == Move.LANCE)
                playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 2, 0.6F);
            return;
        }
        fly(toward.normalize().scale(WyvernBalance.PATROL_SPEED * 1.2), TURN_RATE * 1.5, true);
    }

    private void startBreath()
    {
        entityData.set(DATA_BREATH, 1);
        setJawsOpen(true);
        playSound(VoidHeartSounds.DRAGOON_CHARGE, 3, 0.7F);
    }

    private void breathe(ServerLevel level)
    {
        if (run == null || phaseTicks > WyvernBalance.RUN_TICKS)
        {
            pullOut(level);
            return;
        }
        if (breathTicks() == 0)
            startBreath();
        boolean breathed = breathTick(level);
        var toward = run.end().subtract(position());
        if (breathed || toward.length() < LINED_UP)
        {
            pullOut(level);
            return;
        }
        fly(toward.normalize().scale(WyvernBalance.RUN_SPEED), RUN_TURN, false);
    }

    /**
     * Its breath a tick on: charging in its throat, then pouring from its maw onto the ground ahead of it.
     *
     * @return whether it has just run out
     */
    private boolean breathTick(ServerLevel level)
    {
        int ticks = breathTicks() + 1;
        entityData.set(DATA_BREATH, ticks);
        if (VoidFireBeam.isOver(ticks))
        {
            entityData.set(DATA_BREATH, 0);
            setJawsOpen(false);
            return true;
        }
        if (!VoidFireBeam.isFiring(ticks))
            return false;
        if (ticks == VoidFireBeam.CHARGE_TICKS + 1)
            playSound(VoidHeartSounds.DRAGOON_BEAM, 4, 0.7F);
        var from = maw(1);
        var heading = run != null ? run.heading() : Vec3.directionFromRotation(0, getYRot());
        double ground = run != null ? run.start().y - WyvernBalance.BREATH_HEIGHT : getY() - WyvernBalance.BREATH_HEIGHT;
        var aim = WyvernFlight.breathAim(position(), heading, ground).subtract(from);
        var end = VoidFireBeam.end(level, this, from, aim.normalize(), WyvernBalance.BREATH_RANGE);
        entityData.set(DATA_BREATH_END, new Vector3f((float) end.x, (float) end.y, (float) end.z));
        if (VoidFireBeam.burnsAt(ticks))
            VoidFireBeam.burnLiving(level, this, from, end, this::foe);
        return false;
    }

    private void lance(ServerLevel level)
    {
        var knight = rider();
        if (run == null || knight == null || phaseTicks > WyvernBalance.RUN_TICKS)
        {
            pullOut(level);
            return;
        }
        var heading = run.heading();
        var toward = run.end().subtract(position());
        if (toward.length() < LINED_UP)
        {
            pullOut(level);
            return;
        }
        fly(toward.normalize().scale(WyvernBalance.RUN_SPEED * 1.15), RUN_TURN, false);
        if (struckWithLance)
            return;
        var tip = position().add(heading.scale(2.2)).add(0, HEIGHT * 0.6, 0);
        var foe = foe(level);
        if (foe != null && foe.getBoundingBox().inflate(0.4).distanceToSqr(tip) <= WyvernBalance.LANCE_REACH * WyvernBalance.LANCE_REACH)
        {
            struckWithLance = true;
            knight.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
            if (foe.hurtServer(level, damageSources().mobAttack(knight), WyvernBalance.LANCE_DAMAGE))
                foe.knockback(WyvernBalance.LANCE_THROW, -heading.x, -heading.z, damageSources().mobAttack(knight), WyvernBalance.LANCE_DAMAGE);
            playSound(SoundEvents.TRIDENT_HIT, 2, 0.6F);
            playSound(SoundEvents.GOAT_RAM_IMPACT, 2, 0.7F);
        }
    }

    private void dive(ServerLevel level)
    {
        var foe = foe(level);
        if (foe == null || phaseTicks > WyvernBalance.RUN_TICKS || !snatchable(level, foe) && foe.distanceTo(this) > WyvernBalance.GRAB_REACH * 3)
        {
            pullOut(level);
            return;
        }
        var aim = foe.position().add(0, foe.getBbHeight() + 0.3, 0);
        var toward = aim.subtract(position());
        if (toward.length() <= WyvernBalance.GRAB_REACH)
        {
            seize(level, foe);
            return;
        }
        fly(toward.normalize().scale(WyvernBalance.DIVE_SPEED), RUN_TURN * 1.5, false);
    }

    private void seize(ServerLevel level, LivingEntity foe)
    {
        // Something that mounted on the way down is out of reach of the talons
        if (foe.isPassenger() || foe.isVehicle())
        {
            pullOut(level);
            return;
        }
        foe.hurtServer(level, damageSources().mobAttack(this), WyvernBalance.GRAB_DAMAGE);
        if (!foe.isAlive() || !foe.startRiding(this, true, true))
        {
            pullOut(level);
            return;
        }
        playSound(VoidHeartSounds.WYVERN_SCREECH, 5, 1.3F);
        playSound(SoundEvents.CHAIN_PLACE, 2, 0.6F);
        dropAt = WyvernFlight.dropPoint(foe.position(), home).add(0, foe.getBbHeight() + 0.05, 0);
        setPhase(Phase.CARRY);
    }

    private void carry(ServerLevel level)
    {
        if (carried() == null)
        {
            pullOut(level);
            return;
        }
        var toward = dropAt.subtract(position());
        if (toward.length() < LINED_UP || phaseTicks > WyvernBalance.RUN_TICKS * 2)
        {
            letGo(level);
            return;
        }
        fly(toward.normalize().scale(WyvernBalance.CARRY_SPEED), TURN_RATE * 1.5, true);
    }

    /** Opens its talons: its catch falls from where it hangs. */
    public void letGo(ServerLevel level)
    {
        var held = carried();
        if (held != null)
        {
            held.stopRiding();
            held.setDeltaMovement(getDeltaMovement().multiply(0.5, 0, 0.5));
            held.needsSync = true;
            if (held instanceof ServerPlayer player)
            {
                player.connection.send(new ClientboundSetPassengersPacket(this));
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
            }
            playSound(VoidHeartSounds.WYVERN_SCREECH, 4, 1.1F);
        }
        if (phase() == Phase.CARRY)
            pullOut(level);
    }

    /** Ends a pass and climbs back to its patrol, resting a while before it looks again. */
    private void pullOut(ServerLevel level)
    {
        if (breathTicks() > 0)
        {
            entityData.set(DATA_BREATH, 0);
            setJawsOpen(false);
        }
        lastMove = move;
        move = null;
        run = null;
        foeId = null;
        setTarget(null);
        restUntil = level.getGameTime() + WyvernBalance.PASS_REST;
        setPhase(Phase.PATROL);
    }

    private void fly(Vec3 wanted, double turnRate, boolean avoidWalls)
    {
        if (avoidWalls)
            wanted = wanted.add(wallPush(WALL_REACH).scale(WyvernBalance.PATROL_SPEED * 0.5));
        steer(wanted, turnRate);
        face(getDeltaMovement(), FACE_DEGREES);
    }

    private void face(Vec3 motion, float degrees)
    {
        if (motion.lengthSqr() < 1.0E-4)
            return;
        double across = motion.horizontalDistance();
        if (across > 0.02)
            setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(motion.z, motion.x) * Mth.RAD_TO_DEG) - 90, degrees));
        float pitch = Mth.clamp((float) (-Mth.atan2(motion.y, across) * Mth.RAD_TO_DEG), -PITCH_MOST, PITCH_MOST);
        setXRot(Mth.approachDegrees(getXRot(), pitch, degrees));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (!level().isClientSide())
            return;
        int ticks = breathTicks();
        if (ticks == 0)
            return;
        var from = maw(1);
        if (isBreathing())
            VoidFireBeam.firing(level(), random, from, breathEnd(), ticks);
        else if (!VoidFireBeam.isFiring(ticks))
            VoidFireBeam.charging(level(), random, from, Vec3.directionFromRotation(getXRot(), getYRot()), ticks);
    }

    /**
     * Never kept itself, its bay sending it out again, but saved while it carries off someone's creature, so that creature is kept with it and set
     * down when it next loads.
     */
    @Override
    public boolean shouldBeSaved()
    {
        for (var passenger : getPassengers())
        {
            if (!(passenger instanceof FallenKnight))
                return true;
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        fromSave = true;
    }

    @Override
    public void tick()
    {
        if (fromSave && level() instanceof ServerLevel level)
        {
            setDown(level);
            return;
        }
        super.tick();
    }

    /** Loaded from a save with a creature in its talons: sets it on the ground below and goes, its Knight with it. */
    private void setDown(ServerLevel level)
    {
        for (var passenger : List.copyOf(getPassengers()))
        {
            passenger.stopRiding();
            if (passenger instanceof FallenKnight)
            {
                passenger.discard();
                continue;
            }
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, passenger.getBlockX(), passenger.getBlockZ());
            passenger.teleportTo(passenger.getX(), Math.min(passenger.getY(), ground), passenger.getZ());
            passenger.resetFallDistance();
        }
        discard();
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < 192 * 192;
    }
}
