package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A right click with an empty cursor on a Ravenous tool in the player's own inventory opens its appetite instead of picking it up. On both sides, so the
 * server doesn't pick it up either, and the client asks the server to open its menu, which also works from the creative inventory.
 */
@Mixin(ItemStack.class)
public abstract class MixinItemStackAppetiteSlot
{
    @Inject(method = "overrideOtherStackedOnMe", at = @At("HEAD"), cancellable = true)
    private void voidheart$openAppetite(ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess carried, CallbackInfoReturnable<Boolean> callback)
    {
        var self = (ItemStack) (Object) this;
        if (action != ClickAction.SECONDARY || !other.isEmpty() || slot.container != player.getInventory() || !RavenousBite.bites(self))
            return;
        if (player.level().isClientSide())
            Appetites.openFromSlot.accept(slot.getContainerSlot());
        callback.setReturnValue(true);
    }
}
