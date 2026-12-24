package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever has had their lift stolen glides heavier, or not at all, and what flies on its own is weighed down. */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityStolenLift
{
    @ModifyReturnValue(method = "canGlide", at = @At("RETURN"))
    private boolean voidheart$noLiftToGlide(boolean glides)
    {
        return glides && !StolenLift.dropped((LivingEntity) (Object) this);
    }

    @ModifyReturnValue(method = "getEffectiveGravity", at = @At("RETURN"))
    private double voidheart$heavierGlide(double gravity)
    {
        var self = (LivingEntity) (Object) this;
        return self.isFallFlying() ? gravity * StolenLift.weight(StolenLift.taken(self)) : gravity;
    }

    @Inject(method = "travelFlying(Lnet/minecraft/world/phys/Vec3;FFF)V", at = @At("TAIL"))
    private void voidheart$weighedFlight(Vec3 input, float waterSpeed, float lavaSpeed, float airSpeed, CallbackInfo info)
    {
        var self = (LivingEntity) (Object) this;
        int taken = StolenLift.taken(self);
        if (taken > 0 && self.isVehicle())
            self.setDeltaMovement(self.getDeltaMovement().add(0, -StolenLift.mountPull(taken), 0));
    }
}
