package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * The Mycosis Hell's Cap Mother: a swollen, villager-shaped host under a burning cap as wide as a door. It throws burning spores from its cap that take
 * root round its foe as sprouts, each bursting into a flash of burning spores eight seconds after it lands, and sows faster and more as it is hurt. A sprout
 * dies to one blow or a step, so the fight is weeding under pressure; hurt, it stoops to eat a ripe one to heal. Its own slam is slow and heavy. Its cap
 * burns, so it takes no harm from fire and sets off a puffball's cloud it walks into, but the spores' flash, its own sprouts' among them, hurts it as it
 * hurts anything.
 */
public class CapMother extends VoidMonster
{
    public static final float WIDTH = 1.0F;
    public static final float HEIGHT = 2.3F;

    public enum Action
    {
        NONE(0),
        SOW(CapSowing.SOW_TICKS),
        SLAM(CapSowing.SLAM_TICKS),
        STOOP(CapSowing.STOOP_TICKS);

        public final int ticks;

        Action(int ticks)
        {
            this.ticks = ticks;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(CapMother.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_TICKS = SynchedEntityData.defineId(CapMother.class, EntityDataSerializers.INT);

    public static final int HEALTH = 120;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.2;
    private static final double FOLLOW_RANGE = 28;
    private static final int EXPERIENCE = 25;
    /** It closes on its foe to this distance, then lets its slam do the rest. */
    private static final double CHASE_STOP = 2.0;
    /** How far round it its standing sprouts are counted. */
    private static final double SPROUT_COUNT_REACH = 24;
    /** Where on its cap the spores leave, over its feet. */
    private static final double CAP_HEIGHT = 2.0;
    /** Its cap's rim, round the middle, for the flames along it. */
    private static final double CAP_RIM = 0.65;
    private static final int FLOOR_UP = 2;
    private static final int FLOOR_DOWN = 3;

    private int sowCooldown;
    private int slamCooldown;
    private @Nullable CapSprout feeding;

    public CapMother(EntityType<? extends CapMother> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, CapSowing.SLAM_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ACTION, Action.NONE.ordinal());
        builder.define(DATA_ACTION_TICKS, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new FeedGoal());
        goalSelector.addGoal(3, new SlamGoal());
        goalSelector.addGoal(4, new ChaseGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.CAP_MOTHER;
    }

    // State ------------------------------------------------------------------------------------------------------------------------------------------------

    public Action action()
    {
        int ordinal = entityData.get(DATA_ACTION);
        return ordinal >= 0 && ordinal < Action.values().length ? Action.values()[ordinal] : Action.NONE;
    }

    public int actionTicks()
    {
        return entityData.get(DATA_ACTION_TICKS);
    }

    public void setAction(Action action)
    {
        entityData.set(DATA_ACTION, action.ordinal());
        entityData.set(DATA_ACTION_TICKS, 0);
    }

    /** Puts it partway into an action, for commands and tests. */
    public void setAction(Action action, int ticks)
    {
        entityData.set(DATA_ACTION, action.ordinal());
        entityData.set(DATA_ACTION_TICKS, ticks);
    }

    public float healthShare()
    {
        return getHealth() / getMaxHealth();
    }

    /** Sets how long until its next volley, for tests. */
    public void setSowCooldown(int ticks)
    {
        sowCooldown = ticks;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("SowCooldown", sowCooldown);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        sowCooldown = input.getIntOr("SowCooldown", 0);
    }

    // Its burning cap --------------------------------------------------------------------------------------------------------------------------------------

    /** Its cap burns, so a puffball's cloud it walks into flashes as it would on any burning creature. */
    @Override
    public boolean isOnFire()
    {
        return isAlive();
    }

    @Override
    public boolean displayFireAnimation()
    {
        return false;
    }

    /** Fire never harms it, but the spores' flash is no fire it is proof against. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        if (source.is(MycosisContent.SPORE_FLASH))
            return isRemoved() || isInvulnerable() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        return super.isInvulnerableTo(level, source);
    }

    // Ticking ----------------------------------------------------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level().isClientSide())
            clientEffects();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (sowCooldown > 0)
            sowCooldown--;
        if (slamCooldown > 0)
            slamCooldown--;

        var action = action();
        if (action != Action.NONE)
        {
            int ticks = actionTicks() + 1;
            entityData.set(DATA_ACTION_TICKS, ticks);
            switch (action)
            {
                case SOW ->
                {
                    if (ticks == CapSowing.SOW_THROW)
                        sow(level);
                }
                case SLAM ->
                {
                    if (ticks == CapSowing.SLAM_WINDUP)
                        slam(level);
                }
                case STOOP ->
                {
                    if (ticks == CapSowing.STOOP_BITE)
                        bite(level);
                }
                default ->
                {
                }
            }
            if (ticks >= action.ticks)
                setAction(Action.NONE);
            return;
        }

        var foe = getTarget();
        if (sowCooldown <= 0 && foe != null && foe.isAlive() && distanceTo(foe) <= CapSowing.SOW_RANGE && hasLineOfSight(foe))
        {
            sowCooldown = CapSowing.interval(healthShare());
            if (CapSowing.thrown(healthShare(), standingSprouts(level)) > 0)
            {
                setAction(Action.SOW);
                playSound(VoidHeartSounds.CAP_MOTHER_SOW, 1.5F, 0.9F + random.nextFloat() * 0.2F);
            }
        }
    }

    private int standingSprouts(ServerLevel level)
    {
        return level.getEntitiesOfClass(CapSprout.class, getBoundingBox().inflate(SPROUT_COUNT_REACH), sprout -> sprout.sowedBy(getUUID())).size();
    }

    /** Throws a volley of spores from its cap, spread round its foe. */
    public void sow(ServerLevel level)
    {
        var foe = getTarget();
        if (foe == null || !foe.isAlive())
            return;
        int count = CapSowing.thrown(healthShare(), standingSprouts(level));
        double turn = random.nextDouble();
        var cap = cap();
        for (int i = 0; i < count; i++)
        {
            double[] offset = CapSowing.landing(i, count, turn, random.nextDouble());
            var spot = floorNear(level, foe.getX() + offset[0], foe.getY(), foe.getZ() + offset[1]);
            if (spot == null)
                continue;
            level.addFreshEntity(new CapSpore(level, this, cap, spot));
        }
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, cap.x, cap.y, cap.z, 24, 0.6, 0.15, 0.6, 0.05);
        level.sendParticles(ParticleTypes.FLAME, cap.x, cap.y, cap.z, 10, 0.5, 0.1, 0.5, 0.03);
    }

    /** A floor near a spot, from a little over it to a little under, with room for a sprout on it. */
    public static @Nullable Vec3 floorNear(ServerLevel level, double x, double y, double z)
    {
        var column = BlockPos.containing(x, y, z);
        for (int up = FLOOR_UP; up >= -FLOOR_DOWN; up--)
        {
            var pos = column.above(up);
            var below = pos.below();
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
                return new Vec3(x, pos.getY(), z);
        }
        return null;
    }

    public Vec3 cap()
    {
        return new Vec3(getX(), getY() + CAP_HEIGHT, getZ());
    }

    /** Brings its arms down: the players and its foe before it take the blow and are thrown off their feet. */
    public void slam(ServerLevel level)
    {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double facingX = -Mth.sin(yaw), facingZ = Mth.cos(yaw);
        var foe = getTarget();
        var source = damageSources().mobAttack(this);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(CapSowing.SLAM_REACH, 1, CapSowing.SLAM_REACH),
                living -> living != this && living.isAlive() && (living instanceof Player player ? !player.isSpectator() && !player.isCreative()
                                                                                                    : living == foe)))
        {
            double dx = living.getX() - getX(), dz = living.getZ() - getZ();
            if (!CapSowing.slams(dx, dz, facingX, facingZ) || Math.abs(living.getY() - getY()) > 1.5)
                continue;
            if (!living.hurtServer(level, source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE)))
                continue;
            double distance = Math.max(0.3, Math.sqrt(dx * dx + dz * dz));
            living.push(dx / distance * CapSowing.SLAM_SHOVE, CapSowing.SLAM_LIFT, dz / distance * CapSowing.SLAM_SHOVE);
            living.needsSync = true;
        }
        var front = position().add(facingX * 1.4, 0, facingZ * 1.4);
        var floor = level.getBlockState(BlockPos.containing(front).below());
        if (!floor.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), front.x, front.y + 0.1, front.z, 40, 0.8, 0.1, 0.8, 0.15);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, front.x, front.y + 0.3, front.z, 16, 0.8, 0.2, 0.8, 0.03);
        playSound(VoidHeartSounds.CAP_MOTHER_SLAM, 1.6F, 0.8F + random.nextFloat() * 0.15F);
    }

    /** Eats the ripe sprout it stooped over, if it still stands within reach. */
    private void bite(ServerLevel level)
    {
        var sprout = feeding;
        feeding = null;
        if (sprout == null || sprout.isRemoved() || !sprout.isAlive() || sprout.distanceTo(this) > CapSowing.FEED_REACH + 0.8)
            return;
        sprout.wither(level, false);
        heal(CapSowing.FEED_HEAL);
        playSound(VoidHeartSounds.CAP_MOTHER_EAT, 1.2F, 0.75F + random.nextFloat() * 0.1F);
        var mouth = position().add(getLookAngle().scale(0.6)).add(0, 1.2, 0);
        level.sendParticles(ParticleTypes.HEART, mouth.x, mouth.y + 0.4, mouth.z, 2, 0.2, 0.1, 0.2, 0);
    }

    private void clientEffects()
    {
        if (!isAlive())
            return;
        // Flames lick along the rim of its cap, and smoke rises off it
        double angle = random.nextDouble() * Math.PI * 2;
        double rim = CAP_RIM * (0.75 + random.nextDouble() * 0.25);
        double x = getX() + Math.cos(angle) * rim, z = getZ() + Math.sin(angle) * rim;
        double y = getY() + CAP_HEIGHT - 0.1 + random.nextDouble() * 0.15;
        level().addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.015, 0);
        if (random.nextInt(5) == 0)
            level().addParticle(ParticleTypes.SMOKE, getX() + (random.nextDouble() - 0.5) * 0.6, getY() + CAP_HEIGHT + 0.3, getZ() + (random.nextDouble() - 0.5) * 0.6,
                    0, 0.03, 0);
        if (action() == Action.SOW && actionTicks() < CapSowing.SOW_THROW)
            level().addParticle(ParticleTypes.CRIMSON_SPORE, x, y, z, 0, 0.04, 0);
    }

    // Goals ------------------------------------------------------------------------------------------------------------------------------------------------

    /** Hurt, it walks to the nearest ripe sprout and stoops to eat it. */
    private class FeedGoal extends Goal
    {
        private int repath;

        FeedGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (action() != Action.NONE || !CapSowing.hungry(getHealth(), getMaxHealth()))
                return false;
            feeding = level().getEntitiesOfClass(CapSprout.class, getBoundingBox().inflate(CapSowing.FEED_SEEK), CapSprout::isRipe).stream()
                    .filter(sprout -> sprout.distanceTo(CapMother.this) <= CapSowing.FEED_SEEK)
                    .min(Comparator.comparingDouble(sprout -> sprout.distanceToSqr(CapMother.this)))
                    .orElse(null);
            return feeding != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            if (action() == Action.STOOP)
                return true;
            return feeding != null && feeding.isAlive() && !feeding.isRemoved() && feeding.isRipe();
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void stop()
        {
            if (action() != Action.STOOP)
                feeding = null;
            getNavigation().stop();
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
            var sprout = feeding;
            if (sprout == null || action() == Action.STOOP)
                return;
            getLookControl().setLookAt(sprout);
            if (distanceTo(sprout) <= CapSowing.FEED_REACH)
            {
                if (action() == Action.NONE)
                {
                    getNavigation().stop();
                    setAction(Action.STOOP);
                }
                return;
            }
            if (--repath <= 0)
            {
                repath = 10;
                getNavigation().moveTo(sprout, 1.0);
            }
        }
    }

    /** With its foe close before it, it raises its arms and brings them down. */
    private class SlamGoal extends Goal
    {
        SlamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var foe = getTarget();
            if (action() != Action.NONE || slamCooldown > 0 || foe == null || !foe.isAlive())
                return false;
            double dx = foe.getX() - getX(), dz = foe.getZ() - getZ();
            return dx * dx + dz * dz <= CapSowing.SLAM_START * CapSowing.SLAM_START && Math.abs(foe.getY() - getY()) < 2;
        }

        @Override
        public boolean canContinueToUse()
        {
            return action() == Action.SLAM;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            setAction(Action.SLAM);
            playSound(VoidHeartSounds.CAP_MOTHER_RAISE, 1.3F, 0.85F + random.nextFloat() * 0.1F);
        }

        @Override
        public void stop()
        {
            slamCooldown = CapSowing.SLAM_COOLDOWN;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick() // java_guard: ok, an extra tick only turns or moves it
        {
            var foe = getTarget();
            // It turns on its foe while its arms rise, and holds where they come down
            if (foe != null && actionTicks() < CapSowing.SLAM_WINDUP - 4)
            {
                getLookControl().setLookAt(foe, 30, 30);
                float yaw = (float) (Mth.atan2(foe.getZ() - getZ(), foe.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
                setYRot(Mth.approachDegrees(getYRot(), yaw, 12));
                yBodyRot = getYRot();
                yHeadRot = getYRot();
            }
        }
    }

    /** It plods after its foe. */
    private class ChaseGoal extends Goal
    {
        private int repath;

        ChaseGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var foe = getTarget();
            return foe != null && foe.isAlive() && action() != Action.SLAM && action() != Action.STOOP;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void stop()
        {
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
            var foe = getTarget();
            if (foe == null)
                return;
            getLookControl().setLookAt(foe, 30, 30);
            if (distanceTo(foe) <= CHASE_STOP)
            {
                getNavigation().stop();
                return;
            }
            if (--repath <= 0)
            {
                repath = 10;
                getNavigation().moveTo(foe, 1.0);
            }
        }
    }
}
