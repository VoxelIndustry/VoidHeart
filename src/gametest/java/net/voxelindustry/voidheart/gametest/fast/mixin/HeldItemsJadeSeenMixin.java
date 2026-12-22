package net.voxelindustry.voidheart.gametest.fast.mixin;

import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.compat.jade.HeldItemsProvider;
import net.voxelindustry.voidheart.gametest.JadeSeen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import snownee.jade.api.Accessor;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/**
 * Notes which held items provider Jade last drew items from, for {@link JadeSeen}.
 */
@Mixin(value = HeldItemsProvider.class, remap = false)
public class HeldItemsJadeSeenMixin
{
    @Inject(method = "getClientGroups", at = @At("HEAD"))
    private void voidheart$seen(Accessor<?> accessor, List<ViewGroup<ItemStack>> groups, CallbackInfoReturnable<?> info)
    {
        if (!groups.isEmpty())
            JadeSeen.heldItems = ((HeldItemsProvider<?>) (Object) this).getUid();
    }
}
