package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.glebe.DrowsyEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob made drowsy by a ripe Soporific glebe takes nobody up from further off than it still sees. */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityDrowsy
{
    @Inject(method = "canAttack", at = @At("RETURN"), cancellable = true)
    private void voidheart$drowsy(LivingEntity target, CallbackInfoReturnable<Boolean> info)
    {
        if (info.getReturnValueZ() && !DrowsyEffect.sees((LivingEntity) (Object) this, target))
            info.setReturnValue(false);
    }
}
