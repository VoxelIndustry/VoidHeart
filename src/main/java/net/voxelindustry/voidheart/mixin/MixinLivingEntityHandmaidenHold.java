package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Whoever a Handmaiden's hands have closed on goes only where they take them. Players are drawn by their own client, which moves them, from the hold synced
 * to it.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityHandmaidenHold
{
    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    private void voidheart$heldByHands(CallbackInfoReturnable<Boolean> info)
    {
        if (!info.getReturnValueZ() && HandmaidenHold.isHeld((LivingEntity) (Object) this))
            info.setReturnValue(true);
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void voidheart$drawnToTheStone(Vec3 input, CallbackInfo info)
    {
        if (HandmaidenHold.drag((LivingEntity) (Object) this))
            info.cancel();
    }

    @Inject(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), cancellable = true)
    private void voidheart$notKnockedFromHands(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect, CallbackInfo info)
    {
        if (HandmaidenHold.isHeld((LivingEntity) (Object) this))
            info.cancel();
    }
}
