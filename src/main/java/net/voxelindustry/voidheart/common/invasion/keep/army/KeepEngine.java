package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

/**
 * An engine of a keep's walls: built where its post stands, it never moves, turns only on its pivot and lays on whoever it can reach from there, players or
 * the creatures they made, flying ones included, and with none of those in reach their pets. Its keep builds it again a while after it is wrecked, as it
 * mans a fallen post ({@link KeepGarrisons}).
 */
public abstract class KeepEngine extends VoidMonster
{
    private static final int LOOK_EVERY = 10;

    private @Nullable BlockPos post;
    private float              postYaw;

    protected KeepEngine(EntityType<? extends KeepEngine> type, Level level)
    {
        super(type, level);
        // It lays its own pitch, which the usual look control would level every tick
        lookControl = new LookControl(this)
        {
            @Override
            protected boolean resetXRotOnTick()
            {
                return false;
            }

            @Override
            public void tick()
            {
            }
        };
    }

    protected static AttributeSupplier.Builder engineAttributes(double health, double armor)
    {
        return attributes(health, 0, 0)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void registerGoals()
    {
        // Its whole mind is its laying, run each tick by the engine itself
    }

    /** Builds it at a post, facing a way at rest. */
    public void setPost(BlockPos post, float yaw)
    {
        this.post = post.immutable();
        this.postYaw = yaw;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    public float postYaw()
    {
        return postYaw;
    }

    /** How high over its feet it turns, and how far before that pivot its shot leaves it. */
    protected abstract double pivotHeight();

    protected abstract double muzzleAhead();

    /** Where its shot leaves it, at this partial tick. */
    public Vec3 muzzle(float partialTicks)
    {
        var pivot = getPosition(partialTicks).add(0, pivotHeight(), 0);
        return pivot.add(Vec3.directionFromRotation(getViewXRot(partialTicks), getViewYRot(partialTicks)).scale(muzzleAhead()));
    }

    /** Where its shot would leave it once turned toward a place, so whether it bears is judged as it will shoot. */
    public Vec3 muzzleToward(Vec3 at)
    {
        var pivot = position().add(0, pivotHeight(), 0);
        var toward = at.subtract(pivot);
        return toward.lengthSqr() < 1e-6 ? pivot : pivot.add(toward.normalize().scale(muzzleAhead()));
    }

    protected abstract double range();

    protected abstract double down();

    protected abstract double up();

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (post != null && distanceToSqr(Vec3.atBottomCenterOf(post)) > 0.25)
            snapTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, getYRot(), getXRot());
        var target = getTarget();
        if (target != null && !canLayOn(level, target))
            setTarget(null);
        if ((getTarget() == null || huntsPetForWantOfPlayer()) && tickCount % LOOK_EVERY == 0)
        {
            var foe = nearestFoe(level, living -> isFoe(living) && !isPet(living));
            if (foe == null && getTarget() == null)
                foe = nearestFoe(level, this::isFoe);
            if (foe != null || getTarget() == null)
                setTarget(foe);
        }
        work(level, getTarget());
    }

    /** Its laying and shooting this tick, on its foe, or at rest without one. */
    protected abstract void work(ServerLevel level, @Nullable LivingEntity target);

    /** The nearest foe it can lay on: a player or made creature, or with none of those, a pet. */
    protected @Nullable LivingEntity nearestFoe(ServerLevel level, Predicate<LivingEntity> foe)
    {
        var from = position().add(0, pivotHeight(), 0);
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(range()), foe))
        {
            double distance = living.distanceToSqr(from);
            if (distance < nearest && canLayOn(level, living))
            {
                nearest = distance;
                best = living;
            }
        }
        return best;
    }

    /** A player, or a creature of theirs, made or tamed: the pets only laid on with nobody else in its arc. */
    protected boolean isFoe(LivingEntity living)
    {
        if (!living.isAlive())
            return false;
        if (living instanceof Player player)
            return !player.isCreative() && !player.isSpectator();
        return isPlayersCreature(living);
    }

    /** Whether it reaches someone within its arc with nothing between. */
    protected boolean canLayOn(ServerLevel level, LivingEntity living)
    {
        if (!isFoe(living))
            return false;
        var at = aimPoint(living);
        var from = muzzleToward(at);
        return EngineAim.bears(from, at, range(), down(), up()) && clear(level, from, at);
    }

    protected Vec3 aimPoint(Entity entity)
    {
        return entity.position().add(0, entity.getBbHeight() * 0.55, 0);
    }

    protected boolean clear(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Turns it on its pivot toward a heading, no faster than it may. */
    protected void turnToward(Vec3 heading, float step)
    {
        float yaw = EngineAim.turn(getYHeadRot(), EngineAim.yaw(heading), step);
        float pitch = EngineAim.turn(getXRot(), EngineAim.pitch(heading), step);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot(pitch);
    }

    /** Settles it back toward the way it faces at rest. */
    protected void rest(float step)
    {
        float yaw = EngineAim.turn(getYHeadRot(), postYaw, step);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setXRot(EngineAim.turn(getXRot(), 0, step));
    }

    @Override
    public void move(MoverType type, Vec3 movement)
    {
        // Built into its tower: only falling moves it
        super.move(type, new Vec3(0, Math.min(0, movement.y), 0));
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    protected void pushEntities()
    {
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    protected boolean restsUnwatched()
    {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (post != null)
            output.store("keep_post", BlockPos.CODEC, post);
        output.putFloat("keep_post_yaw", postYaw);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        post = input.read("keep_post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("keep_post_yaw", 0);
    }
}
