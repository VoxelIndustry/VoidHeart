package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.Entity;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Whoever sneaks under the Pallbearer's Mask makes no noise at all
@Mixin(Entity.class)
public abstract class MixinEntityKeeperMaskHush
{
    @Inject(method = "dampensVibrations", at = @At("RETURN"), cancellable = true)
    private void voidheart$hush(CallbackInfoReturnable<Boolean> info)
    {
        if (!info.getReturnValueZ() && KeeperMasks.hushes((Entity) (Object) this))
            info.setReturnValue(true);
    }
}
