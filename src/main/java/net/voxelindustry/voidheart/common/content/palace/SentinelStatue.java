package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

/**
 * A sandstone guard of the Palace, gilt at its seams, that only moves while no one is looking at it. Seen by any player within {@link SentinelGaze#RANGE}
 * with nothing in the way, it stops dead where it is, turned as it was, and does nothing at all until every eye is off it; then it crosses the room fast and
 * strikes. Its steps are a faint scrape; it grinds aloud as it halts from a run.
 */
public class SentinelStatue extends Automaton
{
    private static final EntityDataAccessor<Boolean> DATA_STILL = SynchedEntityData.defineId(SentinelStatue.class, EntityDataSerializers.BOOLEAN);

    private static final int EXPERIENCE = 15;
    private static final double SPEED = 0.38;
    private static final double FOLLOW_RANGE = 40;
    /** It only grinds halting when it moved this recently, so one stood still since it was last seen halts in silence. */
    private static final int GRIND_AFTER_MOVING_TICKS = 6;
    private static final double MOVED_SQR = 1.0E-4;

    private float stillYaw;
    private float stillPitch;
    private int lastMoved = -GRIND_AFTER_MOVING_TICKS;

    public SentinelStatue(EntityType<? extends SentinelStatue> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(40, 7, SPEED)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    public boolean isStill()
    {
        return entityData.get(DATA_STILL);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STILL, false);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        addPlayerTarget(true);
    }

    @Override
    public void tick()
    {
        if (!level().isClientSide())
            setStill(isWatched());
        // The level sets the old position to the current one before each tick, so the step is measured across this tick
        double fromX = getX();
        double fromZ = getZ();
        super.tick();
        double dx = getX() - fromX;
        double dz = getZ() - fromZ;
        if (dx * dx + dz * dz > MOVED_SQR)
            lastMoved = tickCount;
        // The pose it was caught in is only known to the server, which keeps sending it; a client holds what it was last sent
        if (isStill())
        {
            if (level().isClientSide())
                holdPose(getYRot(), getXRot());
            else
                holdPose(stillYaw, stillPitch);
        }
    }

    private void setStill(boolean still)
    {
        if (still == isStill())
            return;
        entityData.set(DATA_STILL, still);
        if (!still)
            return;

        stillYaw = getYRot();
        stillPitch = getXRot();
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (tickCount - lastMoved <= GRIND_AFTER_MOVING_TICKS)
            level().playSound(null, getX(), getY(), getZ(), PalaceSounds.SENTINEL_GRIND, SoundSource.HOSTILE, 1, 0.85F + random.nextFloat() * 0.2F);
    }

    /** Turned as it was when it was caught, head and body, so it never so much as follows anyone with its eyes. */
    private void holdPose(float yaw, float pitch)
    {
        setYRot(yaw);
        setXRot(pitch);
        yRotO = yaw;
        xRotO = pitch;
        setYBodyRot(yaw);
        yBodyRotO = yaw;
        setYHeadRot(yaw);
        yHeadRotO = yaw;
        var motion = getDeltaMovement();
        if (motion.x != 0 || motion.z != 0)
            setDeltaMovement(0, motion.y, 0);
    }

    /**
     * @return whether a player who isn't spectating takes it in with nothing solid between them, looking at its head or its middle
     */
    private boolean isWatched()
    {
        if (isDormant())
            return false;
        var head = new Vec3(getX(), getEyeY(), getZ());
        var middle = new Vec3(getX(), getY(0.5), getZ());
        for (var player : level().players())
        {
            if (player.isSpectator() || !player.isAlive())
                continue;
            var eye = player.getEyePosition();
            var look = player.getViewVector(1);
            if (SentinelGaze.takesIn(eye, look, head) && canSee(player, eye, head)
                    || SentinelGaze.takesIn(eye, look, middle) && canSee(player, eye, middle))
                return true;
        }
        return false;
    }

    /** Through glass and bars too, as an eye does. */
    private boolean canSee(Player player, Vec3 eye, Vec3 point)
    {
        return level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /** Seen, it neither moves nor thinks, so nothing it planned carries on under a watcher's eyes. */
    @Override
    protected boolean isImmobile()
    {
        return super.isImmobile() || isStill();
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        return !isStill() && super.doHurtTarget(level, target);
    }

    @Override
    public boolean isPushable()
    {
        return !isStill() && super.isPushable();
    }

    @Override
    public void playAmbientSound()
    {
        if (!isStill())
            super.playAmbientSound();
    }

    @Override
    protected MobSounds sounds()
    {
        return PalaceSounds.SENTINEL;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("Still", isStill());
        output.putFloat("StillYaw", stillYaw);
        output.putFloat("StillPitch", stillPitch);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_STILL, input.getBooleanOr("Still", false));
        stillYaw = input.getFloatOr("StillYaw", getYRot());
        stillPitch = input.getFloatOr("StillPitch", getXRot());
    }
}
