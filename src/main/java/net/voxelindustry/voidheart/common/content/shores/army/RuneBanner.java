package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A Standard's rune banner planted in the ground: a tall pole under a pale cloth with a green rune on it. While it stands, every one of the army within
 * {@link #SHIELD_RADIUS} takes a fraction of the harm done to it ({@link #shields}), and a green thread runs from the banner to each one it shields as it is
 * struck. It goes down only to players' blows and shots and to explosions, and once broken it is gone for good. A Covenant Banner standing within its ward
 * of the rune snuffs it, planted or carried, until it is taken away.
 */
public class RuneBanner extends Mob
{
    private static final EntityDataAccessor<Boolean> DATA_SNUFFED = SynchedEntityData.defineId(RuneBanner.class, EntityDataSerializers.BOOLEAN);

    public static final double SHIELD_RADIUS = 8;
    /** The share of harm a shielded one of the army still takes. */
    public static final float  SHIELDED      = 0.4F;

    /** How high over the ground its rune shows, where a shielding thread starts. */
    public static final double RUNE_HEIGHT  = 1.7;
    private static final double HEALTH       = 24;
    private static final int    THREAD_DOTS  = 8;
    private static final int    SHIELD_GREEN = 0x5FD889;
    private static final int    TORN_SHREDS  = 30;
    /** How often a rune looks for a Covenant Banner near enough to snuff it. */
    static final int            SNUFF_CHECK_TICKS = 10;

    public RuneBanner(EntityType<? extends RuneBanner> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SNUFFED, false);
    }

    public boolean snuffed()
    {
        return entityData.get(DATA_SNUFFED);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive() && tickCount % SNUFF_CHECK_TICKS == 0)
            entityData.set(DATA_SNUFFED, snuffedAt(level, position().add(0, RUNE_HEIGHT, 0), snuffed()));
    }

    /** Whether a rune standing here is snuffed now; the Covenant Banner doing it shows it as it begins. */
    static boolean snuffedAt(ServerLevel level, Vec3 rune, boolean was)
    {
        var snuffer = CovenantBanner.snuffing(level, rune);
        if (snuffer != null && !was)
            snuffer.showSnuff(level, rune);
        return snuffer != null;
    }

    /**
     * Whether a banner shields one of the army struck where it stands: a planted one within {@link #SHIELD_RADIUS}, or a Standard carrying its banner as
     * near, itself included, so long as no Covenant Banner has snuffed it.
     */
    public static boolean shields(ServerLevel level, ArmyMob struck)
    {
        return shieldAt(level, struck) != null;
    }

    /** Where the banner shielding one of the army stands, or null if none does. */
    public static @Nullable Vec3 shieldAt(ServerLevel level, ArmyMob struck)
    {
        var box = new AABB(struck.blockPosition()).inflate(SHIELD_RADIUS);
        for (var banner : level.getEntitiesOfClass(RuneBanner.class, box, banner -> banner.isAlive() && !banner.snuffed()))
        {
            if (banner.distanceToSqr(struck) <= SHIELD_RADIUS * SHIELD_RADIUS)
                return banner.position().add(0, RUNE_HEIGHT, 0);
        }
        for (var standard : level.getEntitiesOfClass(Standard.class, box, standard -> standard.isAlive() && standard.carriesBanner() && !standard.bannerSnuffed()))
        {
            if (standard.distanceToSqr(struck) <= SHIELD_RADIUS * SHIELD_RADIUS)
                return standard.position().add(0, Standard.RUNE_HEIGHT, 0);
        }
        return null;
    }

    /** Shows a shielded blow: a green thread from the banner to the one it shielded, and a chime. */
    public static void showShield(ServerLevel level, Vec3 banner, Entity struck)
    {
        var to = struck.position().add(0, struck.getBbHeight() * 0.6, 0);
        var dust = new DustParticleOptions(SHIELD_GREEN, 1);
        for (int dot = 0; dot <= THREAD_DOTS; dot++)
        {
            var at = banner.lerp(to, dot / (double) THREAD_DOTS);
            level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, struck.getX(), struck.getY(), struck.getZ(), VoidHeartSounds.RUNE_BANNER_WARD, SoundSource.HOSTILE, 1, 1);
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        // Only a player's hand or shot, an explosion, or a command takes it down
        if (!(source.getEntity() instanceof Player) && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level)
        {
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + getBbHeight() * 0.7, getZ(), TORN_SHREDS, 0.4, 0.6, 0.4, 0.02);
            level.sendParticles(new DustParticleOptions(SHIELD_GREEN, 1.4F), getX(), getY() + getBbHeight() * 0.75, getZ(), TORN_SHREDS / 2, 0.3, 0.3,
                    0.3, 0);
        }
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.RUNE_BANNER_HURT;
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return VoidHeartSounds.RUNE_BANNER_BREAK;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(Entity entity)
    {
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level)
    {
        return false;
    }
}
