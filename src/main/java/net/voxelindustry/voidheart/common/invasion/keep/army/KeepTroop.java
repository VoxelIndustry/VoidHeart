package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.minecraft.world.level.pathfinder.PathType;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * What every rank of a keep's army shares. Each stands at a post of its fortress, turning only its head, fights whoever comes near and walks back to its post
 * once it has nobody left to fight or has been drawn too far from it. Its keep counts it fallen when it dies ({@link KeepGarrisons}).
 */
public abstract class KeepTroop extends VoidMonster
{
    /** Bits of its synced pose, read by its renderer. */
    public static final int AT_POST  = 1;
    public static final int GUARDING = 2;
    public static final int WINDING  = 4;
    public static final int RUSHING  = 8;

    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(KeepTroop.class, EntityDataSerializers.BYTE);

    static final double CHASE_SPEED  = 1.1;
    static final double RETURN_SPEED = 0.9;
    /** How far from its post it follows a foe before it gives them up and walks back. */
    public static final double LEASH = 24;
    private static final double AT_POST_RANGE = 0.8;
    private static final float  FACE_TURN    = 12;

    private @Nullable BlockPos     post;
    private float                  postYaw;
    private @Nullable SortieOrders orders;
    /** The way up the keep while it climbs to its top in a wave, and the stop it walks to next. */
    private @Nullable List<BlockPos> climb;
    private int                      climbNext;

    protected KeepTroop(EntityType<? extends KeepTroop> type, Level level)
    {
        super(type, level);
        setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, SaltWard.FALLEN_MALUS);
    }

    /** Melee, its way back to its post and the foes it takes up, at the usual priorities; a rank adds its own move before them. */
    protected void addTroopGoals()
    {
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(4, new SortieGoal());
        goalSelector.addGoal(4, new ClimbGoal());
        goalSelector.addGoal(5, new ReturnToPostGoal());
        addIdleGoals(6);
        targetSelector.addGoal(0, new HurtByTargetGoal(this));
        addPlayerTarget(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_POSE, (byte) 0);
    }

    public boolean hasPose(int bit)
    {
        return (entityData.get(DATA_POSE) & bit) != 0;
    }

    public void setPose(int bit, boolean on)
    {
        byte pose = entityData.get(DATA_POSE);
        byte next = (byte) (on ? pose | bit : pose & ~bit);
        if (next != pose)
            entityData.set(DATA_POSE, next);
    }

    /** Stands it at a post it keeps to between fights, facing a way. */
    public void setPost(BlockPos post, float yaw)
    {
        this.post = post.immutable();
        this.postYaw = yaw;
    }

    public @Nullable BlockPos post()
    {
        return post;
    }

    /** Sends it out on a sortie, with no post to keep to. */
    public void setOrders(@Nullable SortieOrders orders)
    {
        this.orders = orders;
        if (orders != null)
            post = null;
    }

    public @Nullable SortieOrders orders()
    {
        return orders;
    }

    /** Sends it up the keep a stop at a time, in a wave climbing to its top, with no post to keep to. */
    public void setClimb(List<BlockPos> stops)
    {
        climb = List.copyOf(stops);
        climbNext = 0;
        post = null;
    }

    /** Whether it is still on its way up the keep. */
    public boolean isClimbing()
    {
        return climb != null;
    }

    public boolean isAtPost()
    {
        return post != null && getTarget() == null && distanceToSqr(Vec3.atBottomCenterOf(post)) <= AT_POST_RANGE * AT_POST_RANGE;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (orders != null)
            followOrders(level);
        if (post != null && getTarget() != null && distanceToSqr(Vec3.atBottomCenterOf(post)) > LEASH * LEASH)
            setTarget(null);
        boolean atPost = isAtPost();
        if (atPost && getNavigation().isDone())
        {
            float yaw = Mth.approachDegrees(getYRot(), postYaw, FACE_TURN);
            setYRot(yaw);
            yBodyRot = yaw;
        }
        setPose(AT_POST, atPost);
    }

    /** Turns from marching to fighting to going home as its sortie's clock and foes say. */
    private void followOrders(ServerLevel level)
    {
        long now = level.getGameTime();
        switch (orders.phase())
        {
            case OUT ->
            {
                if (now >= orders.until())
                    orders.fight(now);
            }
            case FIGHT ->
            {
                if (now >= orders.until())
                {
                    orders.goHome();
                    setTarget(null);
                    break;
                }
                var target = getTarget();
                if (target == null || !target.isAlive())
                {
                    var foe = KeepSortieMarch.foeNear(level, orders.target());
                    if (foe == null)
                    {
                        orders.goHome();
                        setTarget(null);
                    }
                    else
                        setTarget(foe);
                }
            }
            case HOME ->
            {
                if (getTarget() != null && getLastHurtByMob() != getTarget())
                    setTarget(null);
                if (orders.isHome())
                    discard();
            }
        }
    }

    /**
     * Whether a blow comes from within a cone before it, as a shield held at its front meets it.
     *
     * @param halfAngle half the cone's width, in degrees
     */
    protected boolean comesFromFront(DamageSource source, double halfAngle)
    {
        if (source.is(DamageTypeTags.BYPASSES_SHIELD))
            return false;
        var from = source.getSourcePosition();
        if (from == null)
            return false;
        var toward = from.subtract(position()).multiply(1, 0, 1);
        if (toward.lengthSqr() < 1.0E-4)
            return false;
        var facing = Vec3.directionFromRotation(0, yBodyRot);
        return facing.dot(toward.normalize()) >= Math.cos(Math.toRadians(halfAngle));
    }

    /** A garrison rests at its posts with nobody near; a sortie never does, as it marches on whoever it saw from afar. */
    @Override
    protected boolean restsUnwatched()
    {
        return orders == null && climb == null;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (post != null)
        {
            output.store("keep_post", BlockPos.CODEC, post);
            output.putFloat("keep_post_yaw", postYaw);
        }
        if (orders != null)
            output.store("keep_sortie", SortieOrders.CODEC, orders);
        if (climb != null)
        {
            output.store("keep_climb", BlockPos.CODEC.listOf(), climb);
            output.putInt("keep_climb_next", climbNext);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        post = input.read("keep_post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("keep_post_yaw", 0);
        orders = input.read("keep_sortie", SortieOrders.CODEC).orElse(null);
        climb = input.read("keep_climb", BlockPos.CODEC.listOf()).orElse(null);
        climbNext = input.getIntOr("keep_climb_next", 0);
    }

    /** How fast it marches on a sortie's way. */
    protected double marchSpeed()
    {
        return 1;
    }

    /** Along its sortie's way, a stop at a time, whenever it has nobody to fight. */
    private final class SortieGoal extends Goal
    {
        private int repath;

        SortieGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return orders != null && orders.phase() != SortieOrders.Phase.FIGHT && getTarget() == null;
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
        public void tick()
        {
            if (!(level() instanceof ServerLevel level))
                return;
            var stop = orders.waypoint(level);
            if (stop == null)
            {
                if (orders.phase() == SortieOrders.Phase.OUT)
                    orders.fight(level.getGameTime());
                return;
            }
            double dx = stop.x - getX();
            double dz = stop.z - getZ();
            if (dx * dx + dz * dz <= KeepBalance.SORTIE_NEAR * KeepBalance.SORTIE_NEAR)
            {
                orders.reached();
                repath = 0;
                return;
            }
            if (--repath <= 0 || getNavigation().isDone())
            {
                getNavigation().moveTo(stop.x, stop.y, stop.z, marchSpeed());
                repath = 20;
            }
        }
    }

    /**
     * Up the keep, a stop at a time, whenever it has nobody to fight. Each stop is near the last, so its way is short enough to find; one it can't reach
     * after a while is passed over, so a wave never stands stuck on a stair.
     */
    private final class ClimbGoal extends Goal
    {
        private static final double NEAR      = 1.6;
        private static final int    GIVE_UP   = 20 * 12;
        private int repath;
        private int trying;

        ClimbGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return climb != null && getTarget() == null;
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
        public void tick()
        {
            // The selector checks whether it goes on only every other tick, so the climb it ended last tick may be gone
            if (climb == null)
                return;
            if (climbNext >= climb.size())
            {
                climb = null;
                return;
            }
            var stop = climb.get(climbNext);
            double dx = stop.getX() + 0.5 - getX();
            double dz = stop.getZ() + 0.5 - getZ();
            if ((dx * dx + dz * dz <= NEAR * NEAR && Math.abs(stop.getY() - getY()) < 1.5) || ++trying > GIVE_UP)
            {
                climbNext++;
                repath = 0;
                trying = 0;
                return;
            }
            if (--repath <= 0 || getNavigation().isDone())
            {
                getNavigation().moveTo(stop.getX() + 0.5, stop.getY(), stop.getZ() + 0.5, marchSpeed());
                repath = 20;
            }
        }
    }

    /** Back to its post at a walk once it has nobody to fight. */
    private final class ReturnToPostGoal extends Goal
    {
        ReturnToPostGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return post != null && getTarget() == null && !isAtPost();
        }

        @Override
        public void start()
        {
            getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, RETURN_SPEED);
        }

        @Override
        public boolean canContinueToUse()
        {
            return post != null && getTarget() == null && !isAtPost() && !getNavigation().isDone();
        }
    }
}
