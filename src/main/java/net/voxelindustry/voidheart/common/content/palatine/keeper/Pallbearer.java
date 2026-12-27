package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * An attendant of the palatine halls still walking its master's funeral: a long body carried high on four clawed legs, a pall hung from its back. It is
 * blind and goes by its ears ({@link HallNoise}): a noise stops it to listen, another sets it on whoever makes them, and whoever keeps still or steps
 * carefully it passes by. It sets a claw down where it last heard them, a stain marking the place first, then rakes the floor back toward itself. A leg
 * struck enough gives way, and it kneels, its mask brought down within reach. Where it finds no way it sinks into the stone and rises further on, unless
 * salt lies by it, and it never sets a claw on salt.
 * <p>
 * Its position is the ground under its middle; its body is carried {@link #height} over it, and its legs and mask are {@link KeeperPart}s.
 */
public class Pallbearer extends PalatineKeeper
{
    public enum Phase
    {
        PROCESSION, WATCH, LISTEN, HUNT, STRIKE, KNEEL, SINK, RISE;

        private static final Phase[] VALUES = values();
    }

    public static final int MASK = PallbearerGait.LEGS;
    public static final int DEATH_TICKS = 50;

    private static final EntityDataAccessor<Byte>  DATA_PHASE  = SynchedEntityData.defineId(Pallbearer.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_HEIGHT = SynchedEntityData.defineId(Pallbearer.class, EntityDataSerializers.FLOAT);

    private static final float  LEG_WIDTH = 2.2F, LEG_TALL = 6.5F, MASK_SIZE = 3.4F;
    private static final double CLIMB = 0.35, SETTLE = 0.45;
    private static final float  NECK_SPEED = 4;

    /** How far ahead it feels for room, how often, and the turns it tries for a way, the least first. */
    private static final double FEEL = 4;
    private static final int    FEEL_TICKS = 5;
    private static final double[] TURNS = { 0, 20, -20, 45, -45, 75, -75, 110, -110, 150, -150, 180 };
    /** Facing further than this from its way it turns where it stands. */
    private static final double TURN_FIRST = 60;
    /** How long going on without coming nearer to a noise counts as finding no way, and how near is near enough. */
    private static final int    NO_NEARER_TICKS = 100;
    private static final double NEAR = 9;
    private static final double REACH_UP = 7;
    private static final int    LOST_TICKS = 200;
    /** Set down further than this from its place, as by a command, it plants its feet afresh. */
    private static final double TORN = 14;

    private static final int    RISE_TRIES = 24;
    private static final double RISE_NEAR = 9, RISE_FAR = 22;
    private static final int    SALT_REACH = 8;
    private static final int    CLAW_SALT = 2;
    private static final double RAKE_RADIUS = 1.9;
    private static final double CLAW_TALL = 3.5;

    private final PallbearerGait gait = new PallbearerGait();
    private final KeeperGround   ground;
    private final @Nullable KeeperPart[] parts = new KeeperPart[PallbearerGait.LEGS + 1];
    private final float[] legHealth = new float[PallbearerGait.LEGS];

    private @Nullable BlockPos home;
    private boolean standing;
    private int     phaseTicks;
    private double  way = Double.NaN;
    private int     blocked;
    private double  nearest = Double.MAX_VALUE;
    private int     sinceNearer;
    private int     clawRest;
    private int     sinkRest;

    private @Nullable Vec3 noise;
    private int noiseAge;

    private int  claw = -1;
    /** Whether the claw's rake met salt or a drop, and so goes no further. */
    private boolean stopped;
    private Vec3 clawFrom = Vec3.ZERO, mark = Vec3.ZERO, rakeTo = Vec3.ZERO;
    private final Set<Entity> struck = new HashSet<>();
    private @Nullable Vec3 riseAt;
    /** Which way it was found to have room to rise there. */
    private float riseYaw;

    /** Client only: when it last changed phase, by its own tick count. */
    public int phaseChangedTick = -1000;
    private float lastHeight = (float) STAND_HEIGHT;

    public Pallbearer(EntityType<? extends Pallbearer> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = EXPERIENCE;
        ground = new KeeperGround(level);
        Arrays.fill(legHealth, LEG_HEALTH);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, CLAW_DAMAGE, PROCESSION_SPEED).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, (byte) Phase.PROCESSION.ordinal());
        builder.define(DATA_HEIGHT, (float) STAND_HEIGHT);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_PHASE.equals(key) && level().isClientSide())
            phaseChangedTick = tickCount;
        if (DATA_HEIGHT.equals(key))
            setBoundingBox(makeBoundingBox(position()));
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PALLBEARER;
    }

    public Phase phase()
    {
        return Phase.VALUES[Mth.clamp(entityData.get(DATA_PHASE), 0, Phase.VALUES.length - 1)];
    }

    /** How high over the ground its back is carried. */
    public float height()
    {
        return entityData.get(DATA_HEIGHT);
    }

    /** Its height as it is drawn between two ticks. */
    public float height(float partialTicks)
    {
        return Mth.lerp(partialTicks, lastHeight, height());
    }

    /** One of its limbs as this side knows it, a leg by {@link PallbearerGait}'s order or the {@link #MASK}, or null if it isn't there. */
    public @Nullable KeeperPart part(int slot)
    {
        var part = parts[slot];
        return part == null || part.isRemoved() ? null : part;
    }

    @Override
    protected void partSeen(KeeperPart part)
    {
        if (part.slot() >= 0 && part.slot() < parts.length)
            parts[part.slot()] = part;
    }

    @Override
    public boolean isCalm()
    {
        return phase() == Phase.PROCESSION || phase() == Phase.WATCH;
    }

    private boolean isAway()
    {
        return phase() == Phase.SINK || phase() == Phase.RISE;
    }

    @Override
    public float presence(float partialTicks)
    {
        if (deathTime > 0)
            return Mth.clamp(1 - (deathTime + partialTicks) / DEATH_TICKS, 0, 1);
        float since = level().isClientSide() ? tickCount - phaseChangedTick + partialTicks : phaseTicks;
        return switch (phase())
        {
            case SINK -> Mth.clamp(1 - since / SINK_TICKS, 0, 1);
            case RISE -> Mth.clamp(since / RISE_TICKS, 0, 1);
            default -> 1;
        };
    }

    @Override
    public Vec3 heart(float partialTicks)
    {
        return getPosition(partialTicks).add(0, height() * 0.7, 0);
    }

    /** Its body's box alone, carried over the ground it stands on. */
    @Override
    protected AABB makeBoundingBox(Vec3 position)
    {
        // Asked for once before its data is there, while it is still being made
        double middle = entityData == null || position == null ? STAND_HEIGHT : height();
        return AABB.ofSize(position.add(0, middle, 0), BODY_WIDTH, BODY_HEIGHT, BODY_WIDTH);
    }

    @Override
    protected BodyRotationControl createBodyControl()
    {
        // Its body faces the way it goes whatever its neck does
        return new BodyRotationControl(this)
        {
            @Override
            public void clientTick()
            {
                yBodyRot = getYRot();
            }
        };
    }

    @Override
    public int getMaxHeadYRot()
    {
        return (int) NECK_TURN;
    }

    @Override
    public void travel(Vec3 input)
    {
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    public void tick()
    {
        lastHeight = height();
        super.tick();
        setBoundingBox(makeBoundingBox(position()));
    }

    private void setPhase(Phase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        phaseTicks = 0;
        blocked = 0;
        sinceNearer = 0;
        nearest = Double.MAX_VALUE;
    }

    @Override
    protected KeeperMask leaves()
    {
        return KeeperMask.PALLBEARER;
    }

    @Override
    public void robbed(Player thief)
    {
        provoke(thief);
    }

    @Override
    protected void calmDown()
    {
        noise = null;
        setTarget(null);
        // A claw already down or a knee is finished with first
        if (phase() == Phase.LISTEN || phase() == Phase.HUNT)
            setPhase(Phase.PROCESSION);
    }

    @Override
    protected void hear(HallNoise loudness, Vec3 at, @Nullable Entity maker)
    {
        if (isDormant())
            return;
        noise = at;
        noiseAge = 0;
        if (isCalm())
        {
            setPhase(Phase.LISTEN);
            sound(VoidHeartSounds.PALLBEARER_LISTEN, maskPlace(), 4);
        }
        else if (phase() == Phase.LISTEN && phaseTicks >= LISTEN_GRACE)
            setPhase(Phase.HUNT);
        if (phase() == Phase.HUNT && maker instanceof LivingEntity living && isFoe(living))
            setTarget(living);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (home == null)
            home = blockPosition();
        if (!standing || gait.lag(0, getX(), getZ(), getYRot()) > TORN && claw != 0)
        {
            gait.stand(getX(), getY(), getZ(), getYRot(), this::footing);
            standing = true;
        }
        phaseTicks++;
        noiseAge++;
        clawRest = Math.max(0, clawRest - 1);
        sinkRest = Math.max(0, sinkRest - 1);

        double fromX = getX(), fromZ = getZ();
        switch (phase())
        {
            case PROCESSION -> procession();
            case WATCH -> watch();
            case LISTEN -> listen();
            case HUNT -> hunt(level);
            case STRIKE -> strike(level);
            case KNEEL -> kneel();
            case SINK -> sink(level);
            case RISE ->
            {
                if (phaseTicks >= RISE_TICKS)
                    setPhase(noise == null ? Phase.PROCESSION : Phase.HUNT);
            }
        }
        if (isRemoved())
            return;
        carry(level, getX() - fromX, getZ() - fromZ);
        if (!isAway() && (tickCount + getId()) % PallbearerPall.CHECK_TICKS == 0)
            PallbearerPall.hang(level, this);
    }

    private double @Nullable [] footing(double x, double y, double z)
    {
        return ground.footing(x, y, z, PallbearerBody.FOOT_SPAN, PallbearerBody.FOOT_STRAY);
    }

    /** Lets its feet follow where it went, its body follow its feet, and sets its limbs where they now are. */
    private void carry(ServerLevel level, double movedX, double movedZ)
    {
        if (!isAway())
        {
            gait.tick(getX(), getY(), getZ(), getYRot(), movedX, movedZ, this::footing);
            for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
            {
                if (gait.landed(leg))
                    sound(sounds().step(), foot(leg), 2.5F);
            }
        }
        double y = getY() + Mth.clamp(gait.ground() - getY(), -CLIMB, CLIMB);
        double wanted = phase() == Phase.KNEEL ? KNEEL_HEIGHT : STAND_HEIGHT;
        if (Math.abs(height() - wanted) > 0.01)
            entityData.set(DATA_HEIGHT, (float) (height() + Mth.clamp(wanted - height(), -SETTLE, SETTLE * 0.6)));
        setPos(getX(), y, getZ());

        for (int slot = 0; slot < parts.length; slot++)
        {
            var at = slot == MASK ? maskPlace().subtract(0, MASK_SIZE / 2, 0) : foot(slot);
            var part = part(slot);
            if (part == null)
                parts[slot] = part = slot == MASK ? makePart(level, slot, MASK_SIZE, MASK_SIZE, at) : makePart(level, slot, LEG_WIDTH, LEG_TALL, at);
            part.setPos(at);
        }
    }

    private Vec3 foot(int leg)
    {
        return new Vec3(gait.x(leg), gait.y(leg), gait.z(leg));
    }

    private Vec3 maskPlace()
    {
        var at = PallbearerBody.mask(getX(), getY(), getZ(), getYRot(), height(), Mth.wrapDegrees(getYHeadRot() - getYRot()));
        return new Vec3(at[0], at[1], at[2]);
    }

    // Its office

    private void procession()
    {
        if (watched() != null)
        {
            setPhase(Phase.WATCH);
            return;
        }
        double wanted = Double.isNaN(way) ? getYRot() : way;
        if (home != null && position().distanceToSqr(Vec3.atCenterOf(home).with(net.minecraft.core.Direction.Axis.Y, getY())) > LEASH * LEASH)
            wanted = yawTo(home.getX() + 0.5, home.getZ() + 0.5);
        go(wanted, PROCESSION_SPEED, PROCESSION_TURN);
        if (blocked > LOST_TICKS && home != null)
            sinkToward(Vec3.atBottomCenterOf(home));
    }

    private void watch()
    {
        var bearer = watched();
        if (bearer == null)
        {
            setPhase(Phase.PROCESSION);
            return;
        }
        getLookControl().setLookAt(bearer, NECK_SPEED, NECK_SPEED);
        // Its body comes round only once its neck can't follow
        double off = Mth.wrapDegrees(yawTo(bearer.getX(), bearer.getZ()) - getYRot());
        if (Math.abs(off) > NECK_TURN)
            turnToward(getYRot() + off, PROCESSION_TURN);
    }

    private void listen()
    {
        if (noise == null || noiseAge > LISTEN_TICKS)
        {
            calmDown();
            return;
        }
        getLookControl().setLookAt(noise.x, noise.y, noise.z, NECK_SPEED, NECK_SPEED);
    }

    // What it does to whoever it hears

    /** Sets it on a place as if it had heard someone there twice, for review. */
    public void setOn(Vec3 place)
    {
        noise = place;
        noiseAge = 0;
        if (isCalm() || phase() == Phase.LISTEN)
            setPhase(Phase.HUNT);
    }

    private void hunt(ServerLevel level)
    {
        if (noise == null || noiseAge > FORGET_TICKS)
        {
            calmDown();
            return;
        }
        getLookControl().setLookAt(noise.x, noise.y, noise.z, NECK_SPEED, NECK_SPEED);
        if (clawRest == 0 && noiseAge <= FRESH_TICKS && raiseClaw(level))
            return;

        double away = Math.hypot(noise.x - getX(), noise.z - getZ());
        boolean onItsLevel = Math.abs(noise.y - getY()) <= REACH_UP;
        if (away > NEAR)
        {
            go(yawTo(noise.x, noise.z), HUNT_SPEED, HUNT_TURN);
            sinceNearer = away < nearest - 1 ? 0 : sinceNearer + 1;
            nearest = sinceNearer == 0 ? away : nearest;
        }
        else
        {
            turnToward(yawTo(noise.x, noise.z), PROCESSION_TURN);
            blocked = onItsLevel ? 0 : blocked + 1;
        }
        if (blocked > BLOCKED_TICKS || sinceNearer > NO_NEARER_TICKS)
            sinkToward(noise);
    }

    /** Lifts the claw best placed to come down where it last heard someone, if any is and no salt keeps it off. */
    private boolean raiseClaw(ServerLevel level)
    {
        int best = -1;
        double least = CLAW_REACH;
        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
        {
            var hip = PallbearerGait.hip(leg, getX(), getZ(), getYRot());
            double reach = Math.hypot(noise.x - hip[0], noise.z - hip[1]);
            if (reach < least && !isSeized(leg) && gait.stands(leg) && gait.othersBear(leg) && gait.stands(PallbearerGait.partner(leg)))
            {
                least = reach;
                best = leg;
            }
        }
        if (best < 0 || Math.abs(noise.y - getY()) > REACH_UP)
            return false;
        var at = markNear(noise);
        if (at == null)
        {
            if (saltNear(level, noise, CLAW_SALT) && tickCount % 20 == 0)
                SaltWard.crackle(level, BlockPos.containing(noise));
            return false;
        }

        claw = best;
        mark = at;
        clawFrom = foot(best);
        var hip = PallbearerGait.hip(best, getX(), getZ(), getYRot());
        var back = new Vec3(hip[0] - mark.x, 0, hip[1] - mark.z);
        if (back.horizontalDistance() < 3)
            back = Vec3.directionFromRotation(0, getYRot() + (PallbearerGait.isFront(best) ? 180 : 0));
        rakeTo = mark.add(back.normalize().scale(RAKE_LENGTH));
        stopped = false;
        struck.clear();
        setPhase(Phase.STRIKE);
        WraithStain.under(level, mark, (float) CLAW_RADIUS, WINDUP_TICKS - 4, HOLD_TICKS + RAKE_TICKS);
        sound(VoidHeartSounds.PALLBEARER_REAR, foot(best), 3);
        return true;
    }

    /** Where a claw may come down nearest a place, clear of salt, or null. */
    private @Nullable Vec3 markNear(Vec3 at)
    {
        for (double ring = 0; ring <= 4; ring += 2)
        {
            for (int turn = 0; turn < (ring == 0 ? 1 : 8); turn++)
            {
                double angle = turn * Math.PI / 4;
                double x = at.x + Math.cos(angle) * ring, z = at.z + Math.sin(angle) * ring;
                double floor = ground.groundNear(x, at.y, z, 4);
                if (!Double.isNaN(floor) && !saltNear(level(), new Vec3(x, floor, z), CLAW_SALT))
                    return new Vec3(x, floor, z);
            }
        }
        return null;
    }

    private void strike(ServerLevel level)
    {
        // Salt laid on its mark while it hung over it turns it away
        if (phaseTicks <= WINDUP_TICKS + SLAM_TICKS && saltNear(level, mark, CLAW_SALT))
        {
            SaltWard.crackle(level, BlockPos.containing(mark));
            drawBack();
            return;
        }
        int past = phaseTicks - WINDUP_TICKS - SLAM_TICKS - HOLD_TICKS;
        var over = mark.add(0, CLAW_LIFT, 0);
        Vec3 at;
        if (phaseTicks <= WINDUP_TICKS)
        {
            // Up and over its mark in the first two thirds, then hung there
            double t = Math.min(1, phaseTicks / (WINDUP_TICKS * 0.66));
            at = clawFrom.lerp(over, t * t * (3 - 2 * t)).add(0, 2 * t * (1 - t), 0);
        }
        else if (past <= -HOLD_TICKS)
        {
            double t = (double) (phaseTicks - WINDUP_TICKS) / SLAM_TICKS;
            at = over.lerp(mark, t * t);
            if (past == -HOLD_TICKS)
                slam(level);
        }
        else if (past <= 0)
            at = mark;
        else
        {
            var to = mark.lerp(rakeTo, Math.min(1, (double) past / RAKE_TICKS));
            double floor = ground.groundNear(to.x, gait.y(claw), to.z, 2);
            // It stops short of salt, and of a drop
            stopped |= Double.isNaN(floor);
            at = stopped ? foot(claw) : new Vec3(to.x, floor, to.z);
            if (past == 1)
                sound(VoidHeartSounds.PALLBEARER_RAKE, at, 2.5F);
            tearUp(level, at, 6);
            hit(level, at, RAKE_RADIUS, RAKE_DAMAGE, rakeTo.subtract(mark).normalize().scale(0.6));
        }
        gait.hold(claw, at.x, at.y, at.z);
        if (past >= RAKE_TICKS)
            drawBack();
    }

    /** Ends its strike, the claw going back under it. */
    private void drawBack()
    {
        dropClaw();
        clawRest = getHealth() < getMaxHealth() / 2 ? HURT_REST_TICKS : REST_TICKS;
        setPhase(noise == null ? Phase.PROCESSION : Phase.HUNT);
    }

    private void slam(ServerLevel level)
    {
        sound(VoidHeartSounds.PALLBEARER_SLAM, mark, 4);
        tearUp(level, mark, 50);
        hit(level, mark, CLAW_RADIUS, CLAW_DAMAGE, Vec3.ZERO);
    }

    private void tearUp(ServerLevel level, Vec3 at, int count)
    {
        var floor = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!floor.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.2, at.z, count, CLAW_RADIUS * 0.4, 0.15, CLAW_RADIUS * 0.4, 0.15);
    }

    /** One strike lands on each foe once, the slam or the rake, whichever reaches them first. */
    private void hit(ServerLevel level, Vec3 at, double radius, float damage, Vec3 shove)
    {
        var box = new AABB(at.x - radius - 1, at.y - 1, at.z - radius - 1, at.x + radius + 1, at.y + CLAW_TALL, at.z + radius + 1);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, box, this::isFoe))
        {
            if (Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) > radius + foe.getBbWidth() / 2 || !struck.add(foe) || !strike(level, foe, damage))
                continue;
            var away = shove.lengthSqr() > 0 ? shove : foe.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.7);
            foe.push(away.x, 0.35, away.z);
            foe.syncVelocity = true;
        }
    }

    private void dropClaw()
    {
        claw = -1;
        gait.release(getX(), getY(), getZ(), getYRot(), this::footing);
    }

    // Its legs and its mask

    /** A leg it stands on can be taken hold of, not its claw as it strikes. */
    @Override
    protected int holdable(int slot)
    {
        return slot == MASK || slot == claw || isAway() || phase() == Phase.KNEEL ? 0 : SEIZED_TICKS;
    }

    @Override
    protected void roused(LivingEntity by)
    {
        provoke(by);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (isAway() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isAlive())
            provoke(source.getEntity());
        return hurt;
    }

    private void provoke(@Nullable Entity by)
    {
        if (by == null || !isFoe(by))
            return;
        noise = by.position();
        noiseAge = 0;
        if (isCalm() || phase() == Phase.LISTEN)
        {
            setPhase(Phase.HUNT);
            sound(VoidHeartSounds.PALLBEARER_LISTEN, maskPlace(), 4);
        }
    }

    @Override
    protected boolean hurtPart(ServerLevel level, DamageSource source, float damage, int slot)
    {
        boolean mask = slot == MASK;
        float share = !mask ? isSeized(slot) ? 1 : LEG_SHARE : phase() == Phase.KNEEL ? KNEEL_MASK_SHARE : MASK_SHARE;
        if (!hurtServer(level, source, damage * share))
            return false;
        if (!mask && isAlive() && phase() != Phase.KNEEL)
        {
            legHealth[slot] -= damage * share / LEG_SHARE;
            if (legHealth[slot] <= 0)
                fallToKnees();
        }
        return true;
    }

    /** Brings it down on its knees, whatever it was doing. */
    public void fallToKnees()
    {
        if (claw >= 0)
            dropClaw();
        setPhase(Phase.KNEEL);
        sound(VoidHeartSounds.PALLBEARER_KNEEL, position(), 4);
    }

    private void kneel()
    {
        if (phaseTicks < KNEEL_TICKS)
            return;
        Arrays.fill(legHealth, LEG_HEALTH);
        setPhase(noise == null ? Phase.PROCESSION : Phase.HUNT);
        noiseAge = Math.min(noiseAge, FRESH_TICKS + 1);
    }

    // Its ways

    private double yawTo(double x, double z)
    {
        return Math.toDegrees(Math.atan2(-(x - getX()), z - getZ()));
    }

    /** Goes as near a heading as there is room for, turning to it first where it lies far off the way it faces. */
    private void go(double wanted, double speed, double turn)
    {
        // Held by a leg, it stands where it is
        if (isSeized())
            return;
        if (Double.isNaN(way) || (tickCount + getId()) % FEEL_TICKS == 0)
            way = wayNear(wanted);
        if (Double.isNaN(way))
        {
            blocked++;
            return;
        }
        blocked = 0;
        double off = turnToward(way, turn);
        if (Math.abs(off) > TURN_FIRST)
            return;
        double step = speed * Math.cos(Math.toRadians(off));
        var to = PallbearerGait.place(getX(), getZ(), getYRot(), step, 0);
        setPos(to[0], getY(), to[1]);
    }

    private double wayNear(double wanted)
    {
        for (double off : TURNS)
        {
            double yaw = wanted + off;
            var ahead = PallbearerGait.place(getX(), getZ(), yaw, FEEL, 0);
            double floor = ground.groundNear(ahead[0], getY(), ahead[1], PallbearerBody.FOOT_SPAN);
            if (PallbearerBody.fits(ground, ahead[0], Double.isNaN(floor) ? getY() : floor, ahead[1], yaw))
                return Mth.wrapDegrees(yaw);
        }
        return Double.NaN;
    }

    /** @return how far off the heading it still faces */
    private double turnToward(double heading, double most)
    {
        double off = Mth.wrapDegrees(heading - getYRot());
        if (isSeized())
            return off;
        float yaw = (float) (getYRot() + Mth.clamp(off, -most, most));
        setYRot(yaw);
        setYBodyRot(yaw);
        return Mth.wrapDegrees(heading - yaw);
    }

    // Through the stone

    /** Begins to sink, to rise again by a place, if it has rested since the last time, no salt holds it and there is room there. */
    public boolean sinkToward(Vec3 place)
    {
        blocked = 0;
        sinceNearer = 0;
        nearest = Double.MAX_VALUE;
        if (sinkRest > 0 || isPinned() || isSeized() || !(level() instanceof ServerLevel level) || saltNear(level, position(), SALT_REACH) || position().distanceTo(place) > SINK_REACH + LEASH)
            return false;
        for (int turn = 0; turn < RISE_TRIES; turn++)
        {
            double angle = random.nextDouble() * Math.PI * 2, off = RISE_NEAR + random.nextDouble() * (RISE_FAR - RISE_NEAR);
            double x = place.x + Math.cos(angle) * off, z = place.z + Math.sin(angle) * off;
            double floor = ground.groundNear(x, place.y, z, PallbearerBody.FOOT_SPAN);
            if (Double.isNaN(floor))
                continue;
            var at = new Vec3(x, floor, z);
            double yaw = Math.toDegrees(Math.atan2(-(place.x - x), place.z - z));
            if (!PallbearerBody.fits(ground, x, floor, z, yaw) || saltNear(level, at, SALT_REACH))
                continue;
            riseAt = at;
            riseYaw = (float) yaw;
            sinkRest = SINK_REST;
            setPhase(Phase.SINK);
            WraithStain.under(level, position(), 7, SINK_TICKS / 2, SINK_TICKS / 2);
            sound(VoidHeartSounds.PALLBEARER_SINK, position(), 3);
            return true;
        }
        return false;
    }

    private void sink(ServerLevel level)
    {
        if (phaseTicks < SINK_TICKS || riseAt == null)
            return;
        setPos(riseAt);
        float yaw = riseYaw;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        way = Double.NaN;
        gait.stand(getX(), getY(), getZ(), yaw, this::footing);
        setPhase(Phase.RISE);
        riseAt = null;
        WraithStain.under(level, position(), 7, RISE_TICKS / 2, RISE_TICKS / 2);
        sound(VoidHeartSounds.PALLBEARER_SINK, position(), 3);
    }

    @Override
    public boolean isPickable()
    {
        return !isAway() && super.isPickable();
    }

    @Override
    public boolean canBeHitByProjectile()
    {
        return !isAway() && super.canBeHitByProjectile();
    }

    /** It goes back into the stone rather than falling over. */
    @Override
    protected void tickDeath()
    {
        if (deathTime == 0 && level() instanceof ServerLevel level)
            WraithStain.under(level, position(), 8, DEATH_TICKS / 3, DEATH_TICKS);
        deathTime++;
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    @Override
    protected float getSoundVolume()
    {
        return 3;
    }

    /** Sets what it holds its procession round. */
    public void setHome(BlockPos home)
    {
        this.home = home.immutable();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.storeNullable("Home", BlockPos.CODEC, home);
        for (int leg = 0; leg < legHealth.length; leg++)
            output.putFloat("Leg" + leg, legHealth[leg]);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        home = input.read("Home", BlockPos.CODEC).orElse(null);
        for (int leg = 0; leg < legHealth.length; leg++)
            legHealth[leg] = input.getFloatOr("Leg" + leg, LEG_HEALTH);
    }
}
