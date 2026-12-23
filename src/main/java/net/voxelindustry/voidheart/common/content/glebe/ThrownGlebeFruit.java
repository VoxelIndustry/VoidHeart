package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/** A harsh strain's fruit thrown, doing what its {@link FruitTaste} does on whatever it strikes ({@link FruitBursts}). */
public class ThrownGlebeFruit extends ThrowableItemProjectile
{
    /** How far back out of what it struck it bursts, so nothing it lets out is shut in a block. */
    private static final double OUT = 0.3;

    public ThrownGlebeFruit(EntityType<? extends ThrownGlebeFruit> type, Level level)
    {
        super(type, level);
    }

    public ThrownGlebeFruit(Level level, LivingEntity thrower, ItemStack stack)
    {
        super(VoidHeartEntities.THROWN_GLEBE_FRUIT, thrower, level, stack);
    }

    @Override
    protected Item getDefaultItem()
    {
        return GlebeContent.GLEBE_FRUIT;
    }

    /** Who threw it, known even once they are gone from the level. */
    @Nullable UUID throwerId()
    {
        return owner == null ? null : owner.getUUID();
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level) || isRemoved())
            return;
        var at = hit.getLocation().subtract(getDeltaMovement().normalize().scale(OUT));
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.06);
        var taste = getItem().get(GlebeContent.FRUIT_TASTE);
        if (taste != null)
            FruitBursts.burst(level, this, taste, at, hit instanceof EntityHitResult struck && struck.getEntity() instanceof LivingEntity living ? living : null);
        discard();
    }
}
