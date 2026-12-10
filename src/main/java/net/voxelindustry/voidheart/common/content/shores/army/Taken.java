package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The musters' rank and file: one of the people of a taken world, hooded in pale cloth and still wearing its world's gear and arms. One placed at a post
 * stands there, turning only its head, until it sees someone; it fights them, and walks back to its post once it has lost them. One sent out in a wave
 * goes where {@link MusterWaves} orders it, fighting whoever it sees on the way, and walks back to its camp's gate and in once its wave is over or lost.
 * None of them go near the tide of nothing while it is in.
 */
public class Taken extends VoidMonster
{
    private static final EntityDataAccessor<Byte>    DATA_ORIGIN = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SECOND = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BOOLEAN);

    private static final int    EXPERIENCE   = 12;
    private static final double HEALTH       = 60;
    private static final double DAMAGE       = 13;
    private static final double SPEED        = 0.26;
    private static final double ARMOR        = 10;
    private static final double TOUGHNESS    = 2;
    private static final double KNOCKBACK    = 0.3;
    private static final double CHASE_SPEED  = 1.15;
    private static final double RETURN_SPEED = 0.9;
    /** In blocks, how near its post counts as standing at it. */
    private static final double AT_POST      = 0.8;
    /** How far a turn toward its post's facing goes each tick, in degrees. */
    private static final float  FACE_TURN    = 12;

    /** How long a wave's Taken goes without orders before it takes its wave for lost and makes for its camp's gate. */
    private static final int    ORPHANED     = 20 * 20;
    /** How near its gate a wave's Taken goes back in, once no player is near enough to see it. */
    private static final double AT_GATE      = 2;
    private static final double GATE_UNSEEN  = 20;
    /** How far from the road's middle counts as on it, and how far seaward of its gate a Taken going back in first makes for the road. */
    private static final double ON_ROAD      = 2.5;
    private static final int    BEFORE_GATE  = 14;
    /** How far it walks in one leg toward a place too far to find a path to at once. */
    private static final double LEG          = 20;

    private @Nullable BlockPos post;
    private float              postYaw;
    /** For one sent out in a wave, the place inside its camp's gate it goes back in at. */
    private @Nullable BlockPos gate;
    private @Nullable Vec3     order;
    private double             orderSpeed   = 1;
    private long               orderedAt;

    public Taken(EntityType<? extends Taken> type, Level level)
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_ORIGIN, (byte) 0);
        builder.define(DATA_SECOND, false);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new KeepClearOfTideGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true)
        {
            @Override
            public boolean canUse()
            {
                return super.canUse() && !targetNearTide();
            }

            @Override
            public boolean canContinueToUse()
            {
                return super.canContinueToUse() && !targetNearTide();
            }
        });
        goalSelector.addGoal(4, new ReturnToPostGoal());
        goalSelector.addGoal(4, new FollowOrderGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8)
        {
            @Override
            public boolean canUse()
            {
                return post == null && super.canUse();
            }

            @Override
            protected @Nullable Vec3 getPosition()
            {
                // Never a stroll into the tide's way
                var to = super.getPosition();
                return to == null || ShoresMarch.nearTide(-to.z, tideLine()) ? null : to;
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        addPlayerTarget(true);
    }

    public TakenOrigin origin()
    {
        return TakenOrigin.byIndex(entityData.get(DATA_ORIGIN));
    }

    public TakenOrigin.Weapon weapon()
    {
        return origin().weapon(entityData.get(DATA_SECOND));
    }

    public void setOrigin(TakenOrigin origin, boolean secondWeapon)
    {
        entityData.set(DATA_ORIGIN, (byte) origin.ordinal());
        entityData.set(DATA_SECOND, secondWeapon);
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

    /** Sends it out in a wave, to come back in at a place inside its camp's gate. */
    public void sendOut(BlockPos gate)
    {
        this.gate = gate.immutable();
        orderedAt = level().getGameTime();
    }

    public @Nullable BlockPos gate()
    {
        return gate;
    }

    /** Orders it, as its wave goes, to a place at a pace, or to hunt where it stands with no place given. */
    public void order(@Nullable Vec3 to, double speed)
    {
        order = to;
        orderSpeed = speed;
        orderedAt = level().getGameTime();
    }

    public @Nullable Vec3 ordered()
    {
        return order;
    }

    /** Whether it stands at its post with nobody to fight, as the army stands to attention. */
    public boolean isAtPost()
    {
        return post != null && getTarget() == null && distanceToSqr(Vec3.atBottomCenterOf(post)) <= AT_POST * AT_POST;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData groupData)
    {
        // One placed by the muster is given its origin after; any other comes from a world at random
        setOrigin(TakenOrigin.draw(random.nextDouble()), random.nextBoolean());
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (isAtPost() && getNavigation().isDone())
        {
            float yaw = Mth.approachDegrees(getYRot(), postYaw, FACE_TURN);
            setYRot(yaw);
            yBodyRot = yaw;
        }
        if (gate != null && level.getGameTime() - orderedAt > ORPHANED)
            goBackIn(level);
    }

    /** Sends it back in at its camp's gate now, its wave over. */
    public void returnIn()
    {
        orderedAt = Long.MIN_VALUE / 2;
        order = null;
        if (hasHome())
            clearHome();
    }

    /**
     * With no wave left to order it, it walks back to its camp's gate and goes in once nobody is near to see: out on the land, first onto the road before
     * the gatehouse, then up it.
     */
    private void goBackIn(ServerLevel level)
    {
        if (gate == null)
            return;
        if (hasHome())
            clearHome();
        orderSpeed = RETURN_SPEED;
        double inland = -getZ();
        double gateInland = -gate.getZ();
        if (Math.abs(getX() - (gate.getX() + 0.5)) > ON_ROAD || inland < gateInland - BEFORE_GATE)
        {
            int z = gate.getZ() + BEFORE_GATE;
            order = Math.abs(getX() - (gate.getX() + 0.5)) > ON_ROAD
                    ? new Vec3(gate.getX() + 0.5, level.getHeight(Heightmap.Types.WORLD_SURFACE, gate.getX(), z), z + 0.5)
                    : Vec3.atBottomCenterOf(gate);
            return;
        }
        var at = Vec3.atBottomCenterOf(gate);
        order = at;
        if (distanceToSqr(at) < AT_GATE * AT_GATE && getTarget() == null && level.getNearestPlayer(this, GATE_UNSEEN) == null)
            discard();
    }

    /** Whether it may go back in at its gate now: it stands there with nobody near to see it go. */
    public boolean backAtGate(ServerLevel level)
    {
        return gate != null && distanceToSqr(Vec3.atBottomCenterOf(gate)) < AT_GATE * AT_GATE && level.getNearestPlayer(this, GATE_UNSEEN) == null;
    }

    @Override
    protected boolean restsUnwatched()
    {
        // A wave marches whether or not anyone is near to see it
        return gate == null && super.restsUnwatched();
    }

    /** How far in the tide of nothing has come, or 0 off the Shores or with the tide out. */
    private double tideLine()
    {
        if (!(level() instanceof ServerLevel level) || level.dimension() != VoidShores.WORLD_KEY)
            return 0;
        return ShoresTide.line(level.getGameTime() + ShoresClocks.get(level.getServer()).tideShift());
    }

    private boolean targetNearTide()
    {
        var target = getTarget();
        return target != null && ShoresMarch.nearTide(-target.getZ(), tideLine());
    }

    /** Walks toward a place, a leg at a time when it is too far to find a path to in one. */
    private void travel(Vec3 to, double speed)
    {
        double dx = to.x - getX();
        double dz = to.z - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        BlockPos target;
        int accuracy;
        if (flat > LEG)
        {
            double k = LEG / flat;
            int x = Mth.floor(getX() + dx * k);
            int z = Mth.floor(getZ() + dz * k);
            target = new BlockPos(x, level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            accuracy = 2;
        }
        else
        {
            target = BlockPos.containing(to);
            accuracy = 0;
        }
        var path = getNavigation().createPath(target, accuracy);
        if (path != null)
            getNavigation().moveTo(path, speed);
        else
            getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putByte("origin", entityData.get(DATA_ORIGIN));
        output.putBoolean("second_weapon", entityData.get(DATA_SECOND));
        if (post != null)
        {
            output.store("post", BlockPos.CODEC, post);
            output.putFloat("post_yaw", postYaw);
        }
        if (gate != null)
            output.store("gate", BlockPos.CODEC, gate);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_ORIGIN, input.getByteOr("origin", (byte) 0));
        entityData.set(DATA_SECOND, input.getBooleanOr("second_weapon", false));
        post = input.read("post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("post_yaw", 0);
        gate = input.read("gate", BlockPos.CODEC).orElse(null);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.TAKEN;
    }

    /** Back to its post once it has nobody left to fight. */
    private final class ReturnToPostGoal extends Goal
    {
        private static final int    REPATH_TICKS = 40;
        private static final double LAST_STEPS   = 2;

        private int repath;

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
            if (post == null)
                return;
            var spot = Vec3.atBottomCenterOf(post);
            // The last steps straight onto the post, as a path ends anywhere on the post's block or beside it
            if (distanceToSqr(spot) < LAST_STEPS * LAST_STEPS && getNavigation().isDone())
            {
                getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, RETURN_SPEED);
                return;
            }
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            getNavigation().moveTo(getNavigation().createPath(post, 0), RETURN_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Out of the tide's way while it is in, inland of its line, whatever else it was about. */
    private final class KeepClearOfTideGoal extends Goal
    {
        private int repath;

        KeepClearOfTideGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return ShoresMarch.nearTide(-getZ(), tideLine());
        }

        @Override
        public boolean canContinueToUse()
        {
            double line = tideLine();
            return line > 0 && -getZ() < line + ShoresMarch.KEEP_CLEAR + 1;
        }

        @Override
        public void start()
        {
            repath = 0;
        }

        @Override
        public void tick()
        {
            if (--repath > 0 && !getNavigation().isDone())
                return;
            repath = 20;
            double inland = tideLine() + ShoresMarch.KEEP_CLEAR + 2;
            int x = getBlockX();
            int z = Mth.floor(-inland);
            travel(new Vec3(x + 0.5, level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z + 0.5), CHASE_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Where its wave orders it: its place in the column, then its place round a sighting, then back to the gate. */
    private final class FollowOrderGoal extends Goal
    {
        private static final int    REPATH_TICKS = 10;
        /** How near its place it walks straight to it, keeping its rank, and how near counts as there. */
        private static final double CLOSE        = 2.5;
        private static final double THERE        = 0.3;

        private int repath;

        FollowOrderGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return order != null && getTarget() == null;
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
            var to = order;
            if (to == null)
                return;
            double dx = to.x - getX();
            double dz = to.z - getZ();
            double flat = dx * dx + dz * dz;
            if (flat < CLOSE * CLOSE && Math.abs(to.y - getY()) < 1.5)
            {
                if (!getNavigation().isDone())
                    getNavigation().stop();
                if (flat > THERE * THERE)
                    getMoveControl().setWantedPosition(to.x, to.y, to.z, orderSpeed);
                return;
            }
            if (--repath > 0 && !getNavigation().isDone())
                return;
            repath = REPATH_TICKS;
            travel(to, orderSpeed);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }
}
