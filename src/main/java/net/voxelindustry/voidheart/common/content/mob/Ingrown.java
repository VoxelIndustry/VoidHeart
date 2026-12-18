package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.content.daedalus.RidgeRaising;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Writhing's warden: a citizen fused at the waist into a slab of the living stone, which it drags after it. Slow, and long in the arm. Its slam raises
 * a ridge of living stone along the floor toward its foe ({@link IngrownRidge}), throwing whatever stands on that line up against the stone, which swallows
 * as the walls do. The walls never swallow the Ingrown itself.
 */
public class Ingrown extends VoidMonster
{
    public static final ResourceKey<DamageType> RIDGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "ingrown_ridge"));
    public static final float LASH_DAMAGE = 14;
    /** Ticks it stays bent over the floor after the slam lands, once the ridge has risen. */
    public static final int RECOVER_TICKS = 14;

    private static final EntityDataAccessor<Integer> DATA_SLAM = SynchedEntityData.defineId(Ingrown.class, EntityDataSerializers.INT);

    private static final int    EXPERIENCE       = 90;
    private static final double SPEED            = 0.2;
    private static final double HEALTH           = 230;
    private static final double ARMOR            = 8;
    private static final double SIGHT_RANGE      = 32;
    /** How much further its arms reach than a mob's of its size. */
    private static final double LASH_REACH       = 0.8;
    private static final int    SLAM_COOLDOWN    = 140;
    /** Ticks after it notices a foe before it may first slam, so the first sight of it is the drag, not the ridge. */
    private static final int    FIRST_SLAM_DELAY = 40;
    private static final double SLAM_MIN_RANGE   = 3.5;
    private static final double SLAM_MAX_RANGE   = 11;
    private static final double SLAM_MAX_RISE    = 1.5;
    /** A ridge shorter than this wouldn't reach past its own arms. */
    private static final int    SLAM_MIN_CELLS   = 3;
    private static final int    RIPPLE_EVERY     = 2;
    /** How far it hauls its slab round toward the line each tick of the tell, in degrees, so it faces it well before the slam lands. */
    private static final float  SLAM_TURN        = 18;

    private int slamCooldown = FIRST_SLAM_DELAY;

    public Ingrown(EntityType<? extends Ingrown> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, LASH_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE);
    }

    /** Ticks into its slam, counting the tell, or 0 when it isn't slamming. */
    public int slamTicks()
    {
        return entityData.get(DATA_SLAM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SLAM, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new SlamGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.INGROWN;
    }

    @Override
    protected AABB getAttackBoundingBox(double horizontalExpansion)
    {
        return super.getAttackBoundingBox(horizontalExpansion + LASH_REACH);
    }

    /**
     * While it slams, its slab turns with its yaw, which the slam sets along the line, on the clients too, which would otherwise only bring the body
     * round to the head a while after it stops.
     */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (slamTicks() > 0)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), SLAM_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            slamCooldown = Math.max(slamCooldown, FIRST_SLAM_DELAY);
        else if (slamCooldown > 0)
            slamCooldown--;
    }

    /**
     * Arms the slam for its next tick, whatever the cooldown, so it starts there if a ridge can rise toward the target: for review.
     *
     * @return whether it was armed
     */
    public boolean slamNow()
    {
        var target = getTarget();
        if (target == null || slamTicks() > 0)
            return false;
        slamCooldown = 0;
        return true;
    }

    private final class SlamGoal extends Goal
    {
        private @Nullable RidgeRaising ridge;
        private Vec3 from = Vec3.ZERO;
        private Vec3 toward = Vec3.ZERO;

        private SlamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (slamCooldown > 0 || target == null || !target.isAlive() || !onGround() || !getSensing().hasLineOfSight(target))
                return false;
            double distance = distanceTo(target);
            if (distance < SLAM_MIN_RANGE || distance > SLAM_MAX_RANGE || Math.abs(target.getY() - getY()) > SLAM_MAX_RISE)
                return false;
            from = position();
            toward = target.position();
            var level = (ServerLevel) level();
            var cells = IngrownRidge.line(from.x, from.z, getBlockY(), toward.x, toward.z, RidgeRaising.ground(level));
            if (cells.size() < SLAM_MIN_CELLS)
                return false;
            ridge = new RidgeRaising(level, cells, from, toward, creature -> creature != Ingrown.this, this::thrown, pos -> {});
            return true;
        }

        @Override
        public boolean canContinueToUse()
        {
            return slamTicks() > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            entityData.set(DATA_SLAM, 1);
            playSound(VoidHeartSounds.INGROWN_GATHER, 1.6F, 1);
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_SLAM, 0);
            slamCooldown = SLAM_COOLDOWN;
            ridge = null;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a slam already over must not start another past its cooldown
            if (slamTicks() == 0)
                return;
            getNavigation().stop();
            getLookControl().setLookAt(toward.x, toward.y + 1, toward.z, 30, 30);
            // The body would only follow the head slowly, and the slam comes down along the line
            float facing = (float) Math.toDegrees(Math.atan2(toward.z - from.z, toward.x - from.x)) - 90;
            setYRot(Mth.approachDegrees(getYRot(), facing, SLAM_TURN));
            int ticks = slamTicks() + 1;

            if (ridge == null)
            {
                entityData.set(DATA_SLAM, 0);
                return;
            }
            if (ticks <= IngrownRidge.WINDUP)
            {
                if (ticks % RIPPLE_EVERY == 0)
                    ridge.ripple(ticks, IngrownRidge.WINDUP);
            }
            else
            {
                int landed = ticks - IngrownRidge.WINDUP - 1;
                if (landed == 0)
                    playSound(VoidHeartSounds.INGROWN_SLAM, 2, 1);
                ridge.land(landed);
            }
            boolean done = ticks > IngrownRidge.WINDUP + IngrownRidge.duration(ridge.cells()) + RECOVER_TICKS;
            entityData.set(DATA_SLAM, done ? 0 : ticks);
        }

        private void thrown(LivingEntity creature, double[] velocity)
        {
            creature.hurtServer((ServerLevel) level(), damageSources().source(RIDGE_DAMAGE, Ingrown.this), IngrownRidge.DAMAGE);
            creature.setDeltaMovement(velocity[0], velocity[1], velocity[2]);
            // Only a velocity marked so reaches a player's own client, which moves them, even when the blow itself was refused
            creature.syncVelocity = true;
            creature.needsSync = true;
        }
    }
}
