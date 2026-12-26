package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

/**
 * A bolt of darkness from the crossbow blight: an arrow in all but what it leaves behind, since a mob it wounds is stitched to the last its wielder
 * struck, see {@link EclipseLinks}. Whatever arrow it was loaded from, it is only a bolt of darkness, so it gives back a plain arrow, and only if that
 * arrow was spent to load it.
 */
public class EclipseBolt extends AbstractArrow
{
    public EclipseBolt(EntityType<? extends EclipseBolt> type, Level level)
    {
        super(type, level);
    }

    public EclipseBolt(Level level, LivingEntity owner, ItemStack ammo, @Nullable ItemStack weapon)
    {
        super(VoidHeartEntities.ECLIPSE_BOLT, owner, level, pickupFor(ammo), weapon);
    }

    /** A plain arrow, still marked as free if the loaded one was, as Infinity's and Multishot's are, so that it can't be picked up. */
    private static ItemStack pickupFor(ItemStack ammo)
    {
        var arrow = new ItemStack(Items.ARROW);
        if (ammo.has(DataComponents.INTANGIBLE_PROJECTILE))
            arrow.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        return arrow;
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target)
    {
        super.doPostHurtEffects(target);
        if (getOwner() instanceof ServerPlayer wielder)
            EclipseLinks.struck(wielder, target, getWeaponItem() != null && getWeaponItem().getItem() instanceof WarpCrossbowItem);
    }

    @Override
    protected ItemStack getDefaultPickupItem()
    {
        return new ItemStack(Items.ARROW);
    }
}
