package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarch;
import org.jspecify.annotations.Nullable;


/**
 * The musters' rank and file: one of the people of a taken world, hooded in pale cloth and still wearing its world's gear and arms. It fights in melee
 * whoever it sees, and otherwise keeps to its post or its wave's orders as all the army does ({@link ArmyMob}).
 */
public class Taken extends ArmyMob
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
        addArmyGoals(1, 4);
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
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8)
        {
            @Override
            public boolean canUse()
            {
                return post() == null && super.canUse();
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

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData groupData)
    {
        // One placed by the muster is given its origin after; any other comes from a world at random
        setOrigin(TakenOrigin.draw(random.nextDouble()), random.nextBoolean());
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putByte("origin", entityData.get(DATA_ORIGIN));
        output.putBoolean("second_weapon", entityData.get(DATA_SECOND));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_ORIGIN, input.getByteOr("origin", (byte) 0));
        entityData.set(DATA_SECOND, input.getBooleanOr("second_weapon", false));
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.TAKEN;
    }
}
