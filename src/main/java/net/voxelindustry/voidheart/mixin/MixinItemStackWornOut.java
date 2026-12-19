package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A Chthonian piece worn to nothing stays whole; vanilla already gives a broken piece's attributes to nobody, and ChthonianContent.wornOut stills the rest
@Mixin(ItemStack.class)
public abstract class MixinItemStackWornOut
{
    @WrapOperation(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z"))
    private boolean voidheart$keepWornOut(ItemStack stack, Operation<Boolean> original)
    {
        return original.call(stack) && !ChthonianContent.isChthonian(stack);
    }
}
