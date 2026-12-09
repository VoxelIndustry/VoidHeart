package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A creature the Writhing's wall has swallowed goes nowhere: it doesn't walk, fall or get knocked back, and a mob makes no plans. Players are held
 * by their own client, which moves them, from the grip synced to it.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityWrithingHold
{
    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    private void voidheart$heldByWall(CallbackInfoReturnable<Boolean> info)
    {
        if (!info.getReturnValueZ() && WrithingWalls.isHeld((LivingEntity) (Object) this))
            info.setReturnValue(true);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void voidheart$goesNowhere(Vec3 input, CallbackInfo info)
    {
        var self = (LivingEntity) (Object) this;
        if (WrithingWalls.isHeld(self))
        {
            self.setDeltaMovement(Vec3.ZERO);
            info.cancel();
        }
    }

    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
    private void voidheart$notKnockedOut(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect, CallbackInfo info)
    {
        if (WrithingWalls.isHeld((LivingEntity) (Object) this))
            info.cancel();
    }
}
