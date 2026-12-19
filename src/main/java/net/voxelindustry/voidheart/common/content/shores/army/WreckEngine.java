package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

import java.util.EnumSet;

/**
 * A siege hulk of wreck pieces, the blocks of taken worlds lashed into a hull on four stumps with two long arms ending in fists of stone, a green rune
 * set in its open back driving it. Slow, and slower still to turn, it heaves both fists up and slams them down on whoever comes near
 * ({@link SlamGoal}), and tears pieces off itself to hurl at whoever keeps away ({@link HurlGoal}). A blow on the rune behind it lands double.
 */
public class WreckEngine extends ArmyMob
{
    private static final EntityDataAccessor<Byte> DATA_ACT = SynchedEntityData.defineId(WreckEngine.class, EntityDataSerializers.BYTE);

    public static final byte IDLE = 0, HEAVING = 1, SLAMMING = 2, WINDING = 3, HURLING = 4;

    private static final int    EXPERIENCE = 40;
    private static final double HEALTH     = 200;
    private static final double DAMAGE     = 18;
    private static final double SPEED      = 0.17;
    private static final double ARMOR      = 16;
    private static final double TOUGHNESS  = 4;

    /** Degrees it turns at most in a tick, so it can be got round. */
    public static final float TURN = 5;
    /** How far behind it a blow must come from to find its rune, as the dot of its facing with the way to the blow, and how much more that blow does. */
    public static final double BEHIND      = -0.3;
    public static final float  BEHIND_HURT = 2;

    /** How near someone must be for it to slam, how long it heaves before, how far ahead of it the fists land, how wide they strike, and its rest. */
    public static final double SLAM_REACH = 3.5;
    public static final int    HEAVE      = 24;
    private static final int   SLAM_HOLD  = 10;
    private static final double SLAM_AHEAD = 1.6;
    public static final double SLAM_RADIUS = 2.6;
    private static final double SLAM_THROW = 1.1, SLAM_LIFT = 0.45;
    public static final int    SLAM_REST  = 3 * 20;
    /** How long it winds up to hurl, and its rest after; how far someone must keep for it is {@link HurlArc}'s. */
    public static final int    WIND       = 20;
    private static final int   HURL_HOLD  = 8;
    public static final int    HURL_REST  = 5 * 20;
    private static final double CHASE     = 1.0;
    /** How square it must face whoever it hurls at before it winds up. */
    public static final float  HURL_AIM   = 30;

    private static final int RUNE_GREEN = 0x5FD889;

    private long lastSlam = Long.MIN_VALUE / 2;
    private long lastHurl = Long.MIN_VALUE / 2;
    private int  actTicks;
    /** When this side last saw its act change, so the client times its swings from what it was sent. */
    private int  actSince;
    private byte shownAct = IDLE, priorAct = IDLE;

    public WreckEngine(EntityType<? extends WreckEngine> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, IDLE);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        addArmyGoals(1, 4);
        goalSelector.addGoal(2, new SlamGoal());
        goalSelector.addGoal(3, new HurlGoal());
        goalSelector.addGoal(5, new ApproachGoal());
        addPlayerTarget(true);
    }

    public byte act()
    {
        return entityData.get(DATA_ACT);
    }

    private void act(byte act)
    {
        entityData.set(DATA_ACT, act);
        actTicks = 0;
    }

    /** What it did before its act last changed, so a swing can settle back from where it ended. */
    public byte priorAct()
    {
        return priorAct;
    }

    /** Ticks since its act last changed, as this side saw it. */
    public float actAge(float partialTicks)
    {
        return tickCount - actSince + partialTicks;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key))
        {
            priorAct = shownAct;
            shownAct = act();
            actSince = tickCount;
        }
    }

    /** How far off its facing a place lies, in degrees either way. */
    public float offFacing(Vec3 at)
    {
        float toward = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        return Math.abs(Mth.wrapDegrees(toward - yBodyRot));
    }

    /** Turns its hull toward a place, as fast as it can. */
    private void turnToward(Vec3 at)
    {
        float toward = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90;
        yBodyRot += Mth.clamp(Mth.wrapDegrees(toward - yBodyRot), -TURN, TURN);
        setYRot(yBodyRot);
    }

    /** Whether a blow coming from a place finds the rune in its open back. */
    public boolean fromBehind(Vec3 from)
    {
        var away = from.subtract(position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4)
            return false;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        var facing = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        return away.normalize().dot(facing) < BEHIND;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        var from = source.getSourcePosition();
        if (from != null && fromBehind(from))
        {
            damage *= BEHIND_HURT;
            var rune = position().add(0, getBbHeight() * 0.55, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(-getBbWidth() * 0.5));
            level.sendParticles(new DustParticleOptions(RUNE_GREEN, 1.4F), rune.x, rune.y, rune.z, 14, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, rune.x, rune.y, rune.z, VoidHeartSounds.WRECK_ENGINE_RUNE, SoundSource.HOSTILE, 1, 1);
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void tick()
    {
        float before = getYRot();
        float bodyBefore = yBodyRot;
        super.tick();
        if (level().isClientSide())
            return;
        // Slow to turn, its body and its walk alike
        setYRot(before + Mth.clamp(Mth.wrapDegrees(getYRot() - before), -TURN, TURN));
        yBodyRot = bodyBefore + Mth.clamp(Mth.wrapDegrees(yBodyRot - bodyBefore), -TURN, TURN);
        actTicks++;
    }

    @Override
    public int getMaxHeadYRot()
    {
        return 25;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.WRECK_ENGINE;
    }

    /** Toward whoever it fights until it is near enough to slam, then round to face them. */
    private final class ApproachGoal extends Goal
    {
        private int repath;

        ApproachGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && act() == IDLE;
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, TURN, 30);
            if (distanceToSqr(target) <= SLAM_REACH * SLAM_REACH * 0.6)
            {
                getNavigation().stop();
                turnToward(target.position());
                repath = 0;
                return;
            }
            if (--repath > 0)
                return;
            repath = 10;
            getNavigation().moveTo(target, CHASE);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Heaves both fists up, then brings them down on the ground before it. */
    private final class SlamGoal extends Goal
    {
        SlamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && level().getGameTime() - lastSlam >= SLAM_REST && distanceToSqr(target) <= SLAM_REACH * SLAM_REACH
                   && act() == IDLE;
        }

        @Override
        public boolean canContinueToUse()
        {
            return act() == HEAVING || act() == SLAMMING && actTicks < SLAM_HOLD;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            act(HEAVING);
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WRECK_ENGINE_HEAVE, SoundSource.HOSTILE, 1.2F, 1);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, it only slams while heaving, which keeps it going
        {
            var target = getTarget();
            if (target != null && act() == HEAVING)
            {
                getLookControl().setLookAt(target, TURN, 30);
                turnToward(target.position());
            }
            if (act() == HEAVING && actTicks >= HEAVE && level() instanceof ServerLevel level)
                slam(level);
        }

        @Override
        public void stop()
        {
            lastSlam = level().getGameTime();
            act(IDLE);
        }

        private void slam(ServerLevel level)
        {
            act(SLAMMING);
            var at = position().add(Vec3.directionFromRotation(0, yBodyRot).scale(SLAM_AHEAD));
            var box = new AABB(at, at).inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS).move(0, 0.5, 0);
            var source = level.damageSources().mobAttack(WreckEngine.this);
            for (var living : level.getEntitiesOfClass(LivingEntity.class, box, living -> living.isAlive() && !(living instanceof ArmyMob)))
            {
                double dx = living.getX() - at.x, dz = living.getZ() - at.z;
                if (dx * dx + dz * dz > SLAM_RADIUS * SLAM_RADIUS || living.isSpectator() || living instanceof Player player && player.isCreative())
                    continue;
                if (living.hurtServer(level, source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE)))
                {
                    var away = new Vec3(dx, 0, dz);
                    away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, yBodyRot) : away.normalize();
                    living.push(away.x * SLAM_THROW, SLAM_LIFT, away.z * SLAM_THROW);
                    living.syncVelocity = true;
                }
            }
            var floor = level.getBlockState(BlockPos.containing(at.x, getY() - 0.5, at.z));
            if (!floor.isAir())
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, getY() + 0.1, at.z, 50, SLAM_RADIUS * 0.4, 0.1,
                        SLAM_RADIUS * 0.4, 0.2);
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, getY() + 0.3, at.z, 2, 0.5, 0, 0.5, 0);
            level.playSound(null, at.x, getY(), at.z, VoidHeartSounds.WRECK_ENGINE_SLAM, SoundSource.HOSTILE, 1.6F, 1);
        }
    }

    /** Winds an arm back, then hurls a piece of itself at whoever keeps away. */
    private final class HurlGoal extends Goal
    {
        HurlGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (target == null || !target.isAlive() || act() != IDLE || level().getGameTime() - lastHurl < HURL_REST)
                return false;
            double distance = distanceToSqr(target);
            return distance >= HurlArc.REACH_LEAST * HurlArc.REACH_LEAST && distance <= HurlArc.REACH_MOST * HurlArc.REACH_MOST && hasLineOfSight(target)
                   && offFacing(target.position()) <= HURL_AIM;
        }

        @Override
        public boolean canContinueToUse()
        {
            var target = getTarget();
            return act() == WINDING && target != null && target.isAlive() || act() == HURLING && actTicks < HURL_HOLD;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            act(WINDING);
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
            var target = getTarget();
            if (target != null && act() == WINDING)
            {
                getLookControl().setLookAt(target, TURN, 30);
                turnToward(target.position());
            }
            if (act() == WINDING && actTicks >= WIND && target != null && level() instanceof ServerLevel level)
            {
                act(HURLING);
                var hands = position().add(0, getBbHeight() * 0.9, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.6));
                WreckDebris.hurl(level, WreckEngine.this, hands, target.position().add(target.getDeltaMovement().scale(WIND / 2.0)));
                level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WRECK_ENGINE_HURL, SoundSource.HOSTILE, 1.2F, 1);
            }
        }

        @Override
        public void stop()
        {
            lastHurl = level().getGameTime();
            act(IDLE);
        }
    }
}
