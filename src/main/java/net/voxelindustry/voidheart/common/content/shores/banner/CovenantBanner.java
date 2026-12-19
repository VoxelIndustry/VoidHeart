package net.voxelindustry.voidheart.common.content.shores.banner;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A Covenant Banner a player planted: while it stands, they and their covenant's members within {@link #WARD_RADIUS} take {@link #WARDED} of the blows
 * dealt them, a violet thread running from its rune to whoever it wards. Only players outside its owner's covenant break it; its owner takes it up with
 * an empty hand. Each player has one standing ({@link CovenantBanners}), and any other they planted furls once it is loaded.
 */
public class CovenantBanner extends Mob
{
    public static final double WARD_RADIUS = 8;
    public static final float  WARDED      = 0.6F;

    private static final double RUNE_HEIGHT = 1.7;
    private static final double HEALTH      = 24;
    private static final int    CHECK_TICKS = 20;
    private static final int    THREAD_DOTS = 8;
    private static final int    WARD_VIOLET = 0xBFA9E8;
    private static final int    FURL_DUST   = 16;

    private @Nullable UUID owner;

    public CovenantBanner(EntityType<? extends CovenantBanner> type, Level level)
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

    public @Nullable UUID owner()
    {
        return owner;
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
    }

    /** What a blow dealt to a player comes to once a banner of their covenant standing near has warded it; anything not a creature's blow goes through. */
    public static float ward(ServerLevel level, LivingEntity struck, DamageSource source, float amount)
    {
        if (!(struck instanceof Player player) || amount <= 0 || source.getEntity() == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return amount;
        var banner = wardOf(level, player);
        if (banner == null)
            return amount;
        banner.showWard(level, player);
        return amount * WARDED;
    }

    public static @Nullable CovenantBanner wardOf(ServerLevel level, Player struck)
    {
        var box = new AABB(struck.blockPosition()).inflate(WARD_RADIUS);
        for (var banner : level.getEntitiesOfClass(CovenantBanner.class, box, CovenantBanner::isAlive))
        {
            if (banner.owner != null && banner.distanceToSqr(struck) <= WARD_RADIUS * WARD_RADIUS && banner.stands(level)
                && Covenants.allied(level.getServer(), banner.owner, struck.getUUID()))
                return banner;
        }
        return null;
    }

    private boolean stands(ServerLevel level)
    {
        return owner != null && CovenantBanners.get(level.getServer()).stands(owner, getUUID());
    }

    private void showWard(ServerLevel level, Entity struck)
    {
        thread(level, struck.position().add(0, struck.getBbHeight() * 0.6, 0));
        level.playSound(null, struck.getX(), struck.getY(), struck.getZ(), VoidHeartSounds.RUNE_BANNER_WARD, SoundSource.PLAYERS, 1, 1.25F);
    }

    /** The standing Covenant Banner whose ward reaches a rune banner's rune, which snuffs it, or null. */
    public static @Nullable CovenantBanner snuffing(ServerLevel level, Vec3 rune)
    {
        var box = AABB.ofSize(rune, WARD_RADIUS * 2, WARD_RADIUS * 2, WARD_RADIUS * 2);
        for (var banner : level.getEntitiesOfClass(CovenantBanner.class, box, CovenantBanner::isAlive))
        {
            if (banner.distanceToSqr(rune) <= WARD_RADIUS * WARD_RADIUS && banner.stands(level))
                return banner;
        }
        return null;
    }

    /** Shows it snuffing a rune banner: a violet thread run once to its rune, and a muffled snap of cloth. */
    public void showSnuff(ServerLevel level, Vec3 rune)
    {
        thread(level, rune);
        level.playSound(null, rune.x, rune.y, rune.z, VoidHeartSounds.RUNE_BANNER_SNUFF, SoundSource.PLAYERS, 1, 1);
    }

    private void thread(ServerLevel level, Vec3 to)
    {
        var from = position().add(0, RUNE_HEIGHT, 0);
        var dust = new DustParticleOptions(WARD_VIOLET, 1);
        for (int dot = 0; dot <= THREAD_DOTS; dot++)
        {
            var at = from.lerp(to, dot / (double) THREAD_DOTS);
            level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** Taken down whole: it drops as the banner it was, leaving a little dust where it stood. */
    public void furl(ServerLevel level)
    {
        level.sendParticles(new DustParticleOptions(WARD_VIOLET, 1), getX(), getY() + getBbHeight() * 0.7, getZ(), FURL_DUST, 0.3, 0.5, 0.3, 0);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.STANDARD_PLANT, SoundSource.PLAYERS, 0.8F, 1.4F);
        spawnAtLocation(level, new ItemStack(VoidHeartItems.COVENANT_BANNER));
        discard();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (tickCount % CHECK_TICKS == 0 && !stands(level))
            furl(level);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        if (player.isSpectator() || !player.getItemInHand(hand).isEmpty())
            return InteractionResult.PASS;
        if (!(level() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        if (!player.getUUID().equals(owner))
            return InteractionResult.PASS;
        CovenantBanners.get(level.getServer()).taken(owner, getUUID());
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.STANDARD_PLANT, SoundSource.PLAYERS, 0.8F, 1.4F);
        player.setItemInHand(hand, new ItemStack(VoidHeartItems.COVENANT_BANNER));
        discard();
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void registerGoals()
    {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, amount);
        if (!(source.getEntity() instanceof Player striker) || owner != null && Covenants.allied(level.getServer(), owner, striker.getUUID()))
            return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level)
        {
            if (owner != null)
                CovenantBanners.get(level.getServer()).taken(owner, getUUID());
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + getBbHeight() * 0.7, getZ(), FURL_DUST * 2, 0.4, 0.6, 0.4, 0.02);
            spawnAtLocation(level, new ItemStack(VoidHeartItems.COVENANT_BANNER));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (owner != null)
            output.store("owner", UUIDUtil.CODEC, owner);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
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
