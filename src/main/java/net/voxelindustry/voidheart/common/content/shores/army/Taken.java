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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The musters' rank and file: one of the people of a taken world, hooded in pale cloth and still wearing its world's gear and arms. One placed at a post
 * stands there, turning only its head, until it sees someone; it fights them, and walks back to its post once it has lost them.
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

    private @Nullable BlockPos post;
    private float              postYaw;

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
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(4, new ReturnToPostGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8)
        {
            @Override
            public boolean canUse()
            {
                return post == null && super.canUse();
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_ORIGIN, input.getByteOr("origin", (byte) 0));
        entityData.set(DATA_SECOND, input.getBooleanOr("second_weapon", false));
        post = input.read("post", BlockPos.CODEC).orElse(null);
        postYaw = input.getFloatOr("post_yaw", 0);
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
}
