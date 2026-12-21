package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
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
 * whoever it sees, and otherwise keeps to its post or its wave's orders as all the army does ({@link ArmyMob}). A carrier walks its round between a
 * barrack and a kiln, taking up its sack or crate at the barrack, setting it down before the kiln's mouth and walking back empty.
 */
public class Taken extends ArmyMob
{
    private static final EntityDataAccessor<Byte>    DATA_ORIGIN = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SECOND = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte>    DATA_EMERGE = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte>    DATA_BURDEN = SynchedEntityData.defineId(Taken.class, EntityDataSerializers.BYTE);

    /** What it carries in its arms: nothing, a sack or a crate. */
    public static final byte EMPTY_HANDED = 0, SACK = 1, CRATE = 2;
    /** How long a carrier stands at either end of its round before it sets off for the other. */
    public static final int  CARRY_PAUSE  = 60;

    /** Standing, rising out of black blood or sinking back into it. */
    private static final byte STANDING = 0, RISING = 1, SINKING = 2;
    /** How long it takes to stand up out of black blood, and to sink back into it. */
    public static final int  RISE_TICKS = 30;
    public static final int  SINK_TICKS = 24;
    private static final int BLOOD      = 0x1A0E10;

    /** How long it has been rising or sinking, counted on each side from when it sees it start. */
    private int emergeAge;

    // A carrier's round, its post the end it walks to next
    private @Nullable BlockPos carryStore;
    private float              storeYaw;
    private @Nullable BlockPos carryKiln;
    private float              kilnYaw;
    private boolean            carriesCrate;
    private int                waited;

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
        builder.define(DATA_EMERGE, STANDING);
        builder.define(DATA_BURDEN, EMPTY_HANDED);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        addArmyGoals(1, 4);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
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

    /** Sets it walking a round between a barrack's door, where it stands now, and a kiln's yard, carrying a crate or a sack from the one to the other. */
    public void carry(BlockPos store, float storeYaw, BlockPos kiln, float kilnYaw, boolean crate)
    {
        carryStore = store.immutable();
        this.storeYaw = storeYaw;
        carryKiln = kiln.immutable();
        this.kilnYaw = kilnYaw;
        carriesCrate = crate;
        setChore(Chore.CARRY);
        setPost(store, storeYaw);
    }

    /** What it carries in its arms, one of {@link #EMPTY_HANDED}, {@link #SACK} or {@link #CRATE}. */
    public byte burden()
    {
        return entityData.get(DATA_BURDEN);
    }

    /** The two ends of its round, the barrack's then the kiln's, or null for one that carries nothing. */
    public BlockPos @Nullable [] round()
    {
        return carryStore == null || carryKiln == null ? null : new BlockPos[] { carryStore, carryKiln };
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (chore() != Chore.CARRY || carryStore == null || carryKiln == null || !isAtPost() || !getNavigation().isDone())
        {
            waited = 0;
            return;
        }
        if (++waited < CARRY_PAUSE)
            return;
        waited = 0;
        boolean atKiln = carryKiln.equals(post());
        if (atKiln)
        {
            // Set down before the kiln's mouth, then back empty for another
            if (burden() != EMPTY_HANDED)
                level.playSound(null, blockPosition(), carriesCrate ? SoundEvents.WOOD_PLACE : SoundEvents.WOOL_PLACE, SoundSource.HOSTILE, 0.8F, 0.7F);
            entityData.set(DATA_BURDEN, EMPTY_HANDED);
            setPost(carryStore, storeYaw);
        }
        else
        {
            entityData.set(DATA_BURDEN, carriesCrate ? CRATE : SACK);
            level.playSound(null, blockPosition(), carriesCrate ? SoundEvents.WOOD_HIT : SoundEvents.WOOL_HIT, SoundSource.HOSTILE, 0.8F, 0.7F);
            setPost(carryKiln, kilnYaw);
        }
    }

    /** Stands it up out of black blood: it can't act until it has risen. */
    public void rise()
    {
        entityData.set(DATA_EMERGE, RISING);
        emergeAge = 0;
    }

    /** Lets it sink back into black blood, gone once it has. */
    public void sink()
    {
        if (entityData.get(DATA_EMERGE) == SINKING)
            return;
        entityData.set(DATA_EMERGE, SINKING);
        emergeAge = 0;
        setTarget(null);
    }

    public boolean isSinking()
    {
        return entityData.get(DATA_EMERGE) == SINKING;
    }

    /** How far under the blood it stands this frame, 0 standing to 1 gone under. */
    public float sunk(float partialTicks)
    {
        byte emerge = entityData.get(DATA_EMERGE);
        if (emerge == RISING)
            return 1 - Math.min(1, (emergeAge + partialTicks) / RISE_TICKS);
        if (emerge == SINKING)
            return Math.min(1, (emergeAge + partialTicks) / SINK_TICKS);
        return 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_EMERGE.equals(accessor))
            emergeAge = 0;
    }

    @Override
    public void tick()
    {
        super.tick();
        byte emerge = entityData.get(DATA_EMERGE);
        if (emerge == STANDING)
            return;
        emergeAge++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (emergeAge % 3 == 0)
            level.sendParticles(new DustParticleOptions(BLOOD, 1.4F), getX(), getY() + 0.1, getZ(), 4, getBbWidth() * 0.6, 0.05, getBbWidth() * 0.6, 0.02);
        if (emerge == RISING && emergeAge >= RISE_TICKS)
            entityData.set(DATA_EMERGE, STANDING);
        else if (emerge == SINKING && emergeAge >= SINK_TICKS)
            discard();
    }

    /** Rising or sinking, it does nothing else. */
    @Override
    protected boolean isImmobile()
    {
        return super.isImmobile() || entityData.get(DATA_EMERGE) != STANDING;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return !isSinking() && super.hurtServer(level, source, damage);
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
        output.putByte("emerge", entityData.get(DATA_EMERGE));
        output.putInt("emerge_age", emergeAge);
        if (carryStore != null && carryKiln != null)
        {
            output.store("carry_store", BlockPos.CODEC, carryStore);
            output.putFloat("carry_store_yaw", storeYaw);
            output.store("carry_kiln", BlockPos.CODEC, carryKiln);
            output.putFloat("carry_kiln_yaw", kilnYaw);
            output.putBoolean("carry_crate", carriesCrate);
            output.putByte("burden", entityData.get(DATA_BURDEN));
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_ORIGIN, input.getByteOr("origin", (byte) 0));
        entityData.set(DATA_SECOND, input.getBooleanOr("second_weapon", false));
        entityData.set(DATA_EMERGE, input.getByteOr("emerge", STANDING));
        emergeAge = input.getIntOr("emerge_age", 0);
        carryStore = input.read("carry_store", BlockPos.CODEC).orElse(null);
        storeYaw = input.getFloatOr("carry_store_yaw", 0);
        carryKiln = input.read("carry_kiln", BlockPos.CODEC).orElse(null);
        kilnYaw = input.getFloatOr("carry_kiln_yaw", 0);
        carriesCrate = input.getBooleanOr("carry_crate", false);
        entityData.set(DATA_BURDEN, input.getByteOr("burden", EMPTY_HANDED));
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.TAKEN;
    }
}
