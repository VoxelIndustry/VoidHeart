package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A thrown Jamming Spool, bursting into chaff on whatever it strikes. */
public class JammingSpool extends ThrowableItemProjectile
{
    public JammingSpool(EntityType<? extends JammingSpool> type, Level level)
    {
        super(type, level);
    }

    public JammingSpool(Level level, LivingEntity thrower, ItemStack stack)
    {
        super(UnderwayTools.JAMMING_SPOOL_ENTITY, thrower, level, stack);
    }

    public JammingSpool(Level level, double x, double y, double z, ItemStack stack)
    {
        super(UnderwayTools.JAMMING_SPOOL_ENTITY, x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem()
    {
        return UnderwayTools.JAMMING_SPOOL;
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level))
            return;
        // Out of the block it struck, so the chaff hangs in the room
        var at = hit.getLocation().subtract(getDeltaMovement().normalize().scale(0.3));
        JamFields.deploy(level, at);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem())), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.15);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.6F, 1.6F);
        discard();
    }
}
