package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A player the dark's head has seated goes nowhere: they don't walk, fall or get knocked back. Their own client moves them, so it holds them from the
 * seat synced to it.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityUsherSeat
{
    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    private void voidheart$seated(CallbackInfoReturnable<Boolean> info)
    {
        if (!info.getReturnValueZ() && UsherSeats.isSeated((LivingEntity) (Object) this))
            info.setReturnValue(true);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void voidheart$heldInSeat(Vec3 input, CallbackInfo info)
    {
        var self = (LivingEntity) (Object) this;
        if (UsherSeats.isSeated(self))
        {
            self.setDeltaMovement(Vec3.ZERO);
            info.cancel();
        }
    }

    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
    private void voidheart$notKnockedFromSeat(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect, CallbackInfo info)
    {
        if (UsherSeats.isSeated((LivingEntity) (Object) this))
            info.cancel();
    }
}
