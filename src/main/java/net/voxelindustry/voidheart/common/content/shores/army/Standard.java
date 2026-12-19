package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * One of the army carrying a tall rune banner, which shields every one of the army near it ({@link RuneBanner#shields}). Once it has someone to fight
 * close by, it plants the banner where it stands and fights bare-handed beside it, and takes it up again once the fight is over. Killed with the banner in
 * hand, it lets it fall planted where it died. Only breaking the banner ends its shield.
 */
public class Standard extends ArmyMob
{
    private static final EntityDataAccessor<Byte>    DATA_BANNER  = SynchedEntityData.defineId(Standard.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SNUFFED = SynchedEntityData.defineId(Standard.class, EntityDataSerializers.BOOLEAN);

    public static final byte CARRIED = 0, PLANTED = 1, LOST = 2;

    /** How high over its feet the banner it carries shows its rune, where a shielding thread starts. */
    public static final double RUNE_HEIGHT = 2.3;

    private static final int    EXPERIENCE = 14;
    private static final double HEALTH     = 70;
    private static final double DAMAGE     = 9;
    private static final double SPEED      = 0.25;
    private static final double ARMOR      = 12;
    private static final double TOUGHNESS  = 2;
    private static final double KNOCKBACK  = 0.4;

    /** How near someone it fights must come before it plants the banner, and how long after its last fight it goes back for it. */
    private static final double PLANT_WITHIN  = 10;
    private static final int    RECOVER_AFTER = 5 * 20;
    private static final double PICK_UP       = 1.6;
    private static final int    CHECK_TICKS   = 20;
    /** How long it tries to reach its planted banner before it leaves it where it stands. */
    private static final int    GIVE_UP       = 30 * 20;

    private @Nullable UUID     banner;
    private @Nullable BlockPos bannerAt;
    private long           lastFight = Long.MIN_VALUE / 2;

    public Standard(EntityType<? extends Standard> type, Level level)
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
        builder.define(DATA_BANNER, CARRIED);
        builder.define(DATA_SNUFFED, false);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new FloatGoal(this));
        addArmyGoals(1, 4);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(3, new RecoverBannerGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        addPlayerTarget(true);
    }

    public byte bannerState()
    {
        return entityData.get(DATA_BANNER);
    }

    public boolean carriesBanner()
    {
        return bannerState() == CARRIED;
    }

    /** Whether a Covenant Banner has snuffed the banner it carries. */
    public boolean bannerSnuffed()
    {
        return entityData.get(DATA_SNUFFED);
    }

    /** Its banner standing planted, or null if it carries it or lost it. */
    public @Nullable RuneBanner plantedBanner(ServerLevel level)
    {
        return banner != null && level.getEntity(banner) instanceof RuneBanner planted && planted.isAlive() ? planted : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (tickCount % RuneBanner.SNUFF_CHECK_TICKS == 0)
            entityData.set(DATA_SNUFFED, carriesBanner() && RuneBanner.snuffedAt(level, position().add(0, RUNE_HEIGHT, 0), bannerSnuffed()));
        var target = getTarget();
        if (target != null)
            lastFight = level.getGameTime();
        if (carriesBanner() && target != null && onGround() && distanceToSqr(target) < PLANT_WITHIN * PLANT_WITHIN)
            plant(level);
        else if (bannerState() == PLANTED && tickCount % CHECK_TICKS == 0 && bannerGone(level))
            // Broken: its shield is gone for good
            loseBanner();
    }

    /** Whether its planted banner is known gone: broken, or never saved where it stood. One whose ground isn't loaded may yet stand. */
    private boolean bannerGone(ServerLevel level)
    {
        if (banner == null || bannerAt == null)
            return true;
        return level.isPositionEntityTicking(bannerAt) && plantedBanner(level) == null;
    }

    private void loseBanner()
    {
        banner = null;
        bannerAt = null;
        entityData.set(DATA_BANNER, LOST);
    }

    /** Plants its banner where it stands. */
    private void plant(ServerLevel level)
    {
        var planted = VoidHeartEntities.RUNE_BANNER.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (planted == null)
            return;
        planted.snapTo(getX(), getY(), getZ(), yBodyRot, 0);
        planted.setYBodyRot(yBodyRot);
        planted.setYHeadRot(yBodyRot);
        if (!level.addFreshEntity(planted))
            return;
        banner = planted.getUUID();
        bannerAt = planted.blockPosition();
        entityData.set(DATA_BANNER, PLANTED);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.STANDARD_PLANT, SoundSource.HOSTILE, 1, 1);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        // Killed with it in hand, it lets the banner fall planted where it stood
        if (level() instanceof ServerLevel level && carriesBanner())
            plant(level);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putByte("banner_state", bannerState());
        if (banner != null && bannerAt != null)
        {
            output.store("banner", UUIDUtil.CODEC, banner);
            output.store("banner_at", BlockPos.CODEC, bannerAt);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_BANNER, input.getByteOr("banner_state", CARRIED));
        banner = input.read("banner", UUIDUtil.CODEC).orElse(null);
        bannerAt = input.read("banner_at", BlockPos.CODEC).orElse(null);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.STANDARD;
    }

    /** Back to its planted banner once the fight has been over a while, to take it up again. */
    private final class RecoverBannerGoal extends Goal
    {
        private static final int REPATH_TICKS = 20;

        private int repath;
        private int tried;

        RecoverBannerGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return bannerState() == PLANTED && getTarget() == null && level().getGameTime() - lastFight > RECOVER_AFTER
                   && level() instanceof ServerLevel level && plantedBanner(level) != null;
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
            tried = 0;
        }

        @Override
        public void tick()
        {
            if (!(level() instanceof ServerLevel level))
                return;
            var planted = plantedBanner(level);
            if (planted == null)
                return;
            if (++tried > GIVE_UP)
            {
                // Out of its reach: it leaves the banner standing where it is and goes on without it
                loseBanner();
                return;
            }
            if (distanceToSqr(planted) < PICK_UP * PICK_UP)
            {
                planted.discard();
                banner = null;
                bannerAt = null;
                entityData.set(DATA_BANNER, CARRIED);
                level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.STANDARD_TAKE_UP, SoundSource.HOSTILE, 0.8F, 1);
                return;
            }
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            getNavigation().moveTo(planted, RETURN_SPEED);
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }
}
