package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An inertial anchor holds its frame against knockback: from hits, kicks and sweeps alike, since they all come through here.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityAnchor
{
    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
    private void voidheart$anchorHolds(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect, CallbackInfo info)
    {
        if (power > 0 && InertialAnchor.holds((LivingEntity) (Object) this))
            info.cancel();
    }
}
