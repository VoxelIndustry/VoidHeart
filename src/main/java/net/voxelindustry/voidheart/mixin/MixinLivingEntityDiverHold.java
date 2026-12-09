package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.DiverHold;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A creature a Diver holds goes nowhere: it doesn't walk, fall or get knocked back, and a mob makes no plans. Nor does its breath come back while the hose
 * is on it, in water or out. Players are held by their own client, which moves them, from the hold synced to it.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityDiverHold
{
    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    private void voidheart$heldByDiver(CallbackInfoReturnable<Boolean> info)
    {
        if (!info.getReturnValueZ() && DiverHold.isHeld((LivingEntity) (Object) this))
            info.setReturnValue(true);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void voidheart$heldInPlace(Vec3 input, CallbackInfo info)
    {
        var self = (LivingEntity) (Object) this;
        if (DiverHold.isHeld(self))
        {
            self.setDeltaMovement(Vec3.ZERO);
            info.cancel();
        }
    }

    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
    private void voidheart$notKnockedFree(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect, CallbackInfo info)
    {
        if (DiverHold.isHeld((LivingEntity) (Object) this))
            info.cancel();
    }

    @Inject(method = "increaseAirSupply", at = @At("HEAD"), cancellable = true)
    private void voidheart$breathHeldBack(int supply, CallbackInfoReturnable<Integer> info)
    {
        if (DiverHold.isHeld((LivingEntity) (Object) this))
            info.setReturnValue(supply);
    }
}
