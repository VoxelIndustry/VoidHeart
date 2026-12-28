package net.voxelindustry.voidheart.common.content.shores.natives;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The last of a fallen world, bound inside its wreck: a hulk of that world's stuff with pieces of the wreck grown through it and a chain hanging from each
 * fist. It never leaves its wreck's bounds and turns on anyone in them, players and the army alike; only the Gleaners, natives of the wrecks as it is,
 * it leaves be. Its blow binds whoever it lands on to it a while, hauling them back in if they try to get away, so it can't be kept off from beyond its
 * bounds; with nobody to fight it mends.
 */
public class Wreckbound extends VoidMonster
{
    private static final EntityDataAccessor<Byte>    DATA_ORIGIN = SynchedEntityData.defineId(Wreckbound.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_BOUND  = SynchedEntityData.defineId(Wreckbound.class, EntityDataSerializers.INT);

    private static final int    EXPERIENCE = 20;
    private static final double HEALTH     = 90;
    private static final double DAMAGE     = 12;
    private static final double SPEED      = 0.24;
    private static final double ARMOR      = 10;
    private static final double TOUGHNESS  = 2;
    private static final double KNOCKBACK  = 0.8;
    private static final double CHASE_SPEED = 1.1;

    /** How far past its wreck's box it may step, and how far past it it still sees someone to turn on. */
    public static final int    SLACK = 1;
    public static final int    SIGHT = 4;
    private static final double EDGE = 1.0E-3;
    /** How long its blow binds, how much rope it gives before it hauls them in, how hard, and how far a binding stretches before it snaps. */
    public static final int    BIND_TICKS = 4 * 20;
    public static final double BIND_SLACK = 3;
    public static final double HAUL       = 0.16;
    public static final double SNAP       = 16;
    /** How much it mends, and how often, with nobody to fight. */
    public static final float  MEND       = 2;
    public static final int    MEND_EVERY = 20;

    private TakenOrigin origin = TakenOrigin.OVERWORLD;
    /** Its wreck's box, west, north, east and south, inclusive, or null for one with no wreck. */
    private int @Nullable [] bounds;
    private @Nullable BlockPos home;
    private long boundUntil;

    public Wreckbound(EntityType<? extends Wreckbound> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, TOUGHNESS)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK);
    }

    /** Binds it to a wreck: its world, its bounds and where it goes back to. */
    public void bindTo(ShoresWreck wreck, BlockPos home)
    {
        setOrigin(TakenOrigin.ofWreck(wreck));
        bounds = new int[] { wreck.minX(), wreck.minZ(), wreck.maxX(), wreck.maxZ() };
        this.home = home;
    }

    public void setOrigin(TakenOrigin origin)
    {
        this.origin = origin;
        entityData.set(DATA_ORIGIN, (byte) origin.ordinal());
    }

    public TakenOrigin origin()
    {
        return TakenOrigin.byIndex(entityData.get(DATA_ORIGIN));
    }

    public @Nullable BlockPos home()
    {
        return home;
    }

    /** Whether a place lies within its wreck's box, widened by some blocks. */
    public boolean inBounds(Vec3 at, double widen)
    {
        if (bounds == null)
            return home == null || home.distToCenterSqr(at) < (8 + widen) * (8 + widen);
        return at.x >= bounds[0] - widen && at.x < bounds[2] + 1 + widen && at.z >= bounds[1] - widen && at.z < bounds[3] + 1 + widen;
    }

    /** Whoever it has bound, as this side sees them. */
    public @Nullable Entity bound()
    {
        int id = entityData.get(DATA_BOUND);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ORIGIN, (byte) 0);
        builder.define(DATA_BOUND, -1);
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(7);
        goalSelector.addGoal(2, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(3, new GoHomeGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, (target, level) -> inBounds(target.position(), SIGHT)));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, true,
                (target, level) -> target instanceof ArmyMob && inBounds(target.position(), SIGHT)));
        addCreatureTargets(true, target -> inBounds(target.position(), SIGHT));
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        var target = getTarget();
        var bound = bound();
        if (target != null && (!target.isAlive() || target instanceof Player player && (player.isCreative() || player.isSpectator())
                || target != bound && !inBounds(target.position(), SIGHT)))
        {
            setTarget(null);
            target = null;
        }
        // It never steps out of its wreck: at the edge it stands and waits
        if (!inBounds(position(), SLACK) && home != null)
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1);
        if (bound != null)
            haul(level, bound);
        if (target == null && tickCount % MEND_EVERY == 0 && getHealth() < getMaxHealth())
        {
            heal(MEND);
            level.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.4, getZ(), 6, 0.4, 0.6, 0.4, 0);
        }
    }

    /** Hauls whoever it bound back within its rope, until the binding lapses or snaps. */
    private void haul(ServerLevel level, Entity bound)
    {
        double distance = bound.distanceTo(this);
        if (!bound.isAlive() || level.getGameTime() > boundUntil || distance > SNAP || bound instanceof Player player && (player.isCreative() || player.isSpectator()))
        {
            unbind(level);
            return;
        }
        if (distance <= BIND_SLACK)
            return;
        var toward = position().subtract(bound.position()).multiply(1, 0, 1).normalize().scale(HAUL);
        bound.setDeltaMovement(toward.x, Math.max(bound.getDeltaMovement().y, 0.02), toward.z);
        if (bound instanceof ServerPlayer player)
            player.syncVelocity = true;
        else
            bound.needsSync = true;
    }

    private void unbind(ServerLevel level)
    {
        if (entityData.get(DATA_BOUND) < 0)
            return;
        entityData.set(DATA_BOUND, -1);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WRECKBOUND_LOOSE, SoundSource.HOSTILE, 0.8F, 1);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target.isAlive())
        {
            entityData.set(DATA_BOUND, target.getId());
            boundUntil = level.getGameTime() + BIND_TICKS;
            level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.WRECKBOUND_BIND, SoundSource.HOSTILE, 1, 1);
        }
        return hit;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        super.setTarget(target);
        if (target == null && level() instanceof ServerLevel level && bound() instanceof LivingEntity)
            unbind(level);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.WRECKBOUND;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putString("origin", origin.id());
        if (home != null)
            output.store("home", BlockPos.CODEC, home);
        if (bounds != null)
            output.putIntArray("bounds", bounds);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        var id = input.getStringOr("origin", TakenOrigin.OVERWORLD.id());
        for (var one : TakenOrigin.values())
        {
            if (one.id().equals(id))
                setOrigin(one);
        }
        home = input.read("home", BlockPos.CODEC).orElse(null);
        bounds = input.getIntArray("bounds").filter(read -> read.length == 4).orElse(null);
    }

    @Override
    public boolean isResting()
    {
        return getHealth() >= getMaxHealth() && super.isResting();
    }

    /** Nothing carries it out of its wreck, though it may always step back in. */
    @Override
    public void move(MoverType type, Vec3 delta)
    {
        if (bounds != null && type == MoverType.SELF)
            delta = new Vec3(keptIn(getX(), delta.x, bounds[0] - SLACK, bounds[2] + 1 + SLACK), delta.y,
                    keptIn(getZ(), delta.z, bounds[1] - SLACK, bounds[3] + 1 + SLACK));
        super.move(type, delta);
    }

    private static double keptIn(double at, double step, double low, double high)
    {
        if (step < 0 && at + step < low)
            return Math.min(0, low - at);
        if (step > 0 && at + step >= high)
            return Math.max(0, high - EDGE - at);
        return step;
    }

    /** Back to where it stood in its wreck once it has nobody to fight. */
    private final class GoHomeGoal extends Goal
    {
        GoHomeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return getTarget() == null && home != null && home.distToCenterSqr(position()) > 4;
        }

        @Override
        public boolean canContinueToUse()
        {
            return getTarget() == null && home.distToCenterSqr(position()) > 1 && !getNavigation().isDone();
        }

        @Override
        public void start()
        {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.9);
        }
    }
}
