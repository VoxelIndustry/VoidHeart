package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A worn-out Chthonian piece's enchantments sleep wherever the game reads what a worn piece does: protection, thorns, ticking and location effects. A
// location effect it started before wearing out is stopped through the piece as it was, so none is left running. Mending reads the piece apart from this
@Mixin(EnchantmentHelper.class)
public abstract class MixinEnchantmentHelperWornOut
{
    @Inject(method = "runIterationOnItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V",
            at = @At("HEAD"), cancellable = true)
    private static void voidheart$sleepWornOut(ItemStack piece, EquipmentSlot slot, LivingEntity owner, EnchantmentHelper.EnchantmentInSlotVisitor method,
                                              CallbackInfo info)
    {
        if (ChthonianContent.wornOut(piece))
            info.cancel();
    }
}
