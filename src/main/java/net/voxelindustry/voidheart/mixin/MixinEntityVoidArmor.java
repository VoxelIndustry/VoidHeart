package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.FrameBurden;
import net.voxelindustry.voidheart.common.content.armor.ShoulderRide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A Void Armor wearer rides nothing but what bears the frame, and carries another player on their shoulder, which vanilla never lets a player do
@Mixin(Entity.class)
public abstract class MixinEntityVoidArmor
{
    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
    private void voidheart$noRiding(Entity vehicle, boolean force, boolean sendEventAndTriggers, CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof Player player && ArmorWear.wearing(player) && !FrameBurden.mayMount(vehicle, force, sendEventAndTriggers))
            info.setReturnValue(false);
    }

    @ModifyExpressionValue(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z"))
    private boolean voidheart$rideShoulder(boolean serializable, @Local(argsOnly = true) Entity vehicle)
    {
        return serializable || (Object) this instanceof Player && vehicle instanceof Player carrier && ShoulderRide.carries(carrier);
    }

    @Inject(method = "getPassengerAttachmentPoint", at = @At("HEAD"), cancellable = true)
    private void voidheart$shoulderSeat(Entity passenger, EntityDimensions dimensions, float scale, CallbackInfoReturnable<Vec3> info)
    {
        if ((Object) this instanceof Player carrier && passenger instanceof Player)
            info.setReturnValue(ShoulderRide.seat(carrier, dimensions.height()));
    }

    @Inject(method = "getDismountLocationForPassenger", at = @At("HEAD"), cancellable = true)
    private void voidheart$setDown(LivingEntity passenger, CallbackInfoReturnable<Vec3> info)
    {
        if ((Object) this instanceof Player carrier && passenger instanceof Player)
            info.setReturnValue(ShoulderRide.setDown(carrier, passenger));
    }

    // A rider logging out takes a mount only they ride out of the world with them, and saves it, which must never be another player
    @Inject(method = "hasExactlyOnePlayerPassenger", at = @At("HEAD"), cancellable = true)
    private void voidheart$noPlayerMount(CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof Player)
            info.setReturnValue(false);
    }

    // The frame's legs take the fall for both, see ShoulderRide.passFall
    @Inject(method = "propagateFallToPassengers", at = @At("HEAD"), cancellable = true)
    private void voidheart$riderFall(double fallDistance, float damageModifier, DamageSource source, CallbackInfo info)
    {
        if ((Object) this instanceof Player player && ArmorWear.wearing(player))
            info.cancel();
    }

    // A mount's hearts take the place of the rider's food
    @Inject(method = "showVehicleHealth", at = @At("HEAD"), cancellable = true)
    private void voidheart$keepFood(CallbackInfoReturnable<Boolean> info)
    {
        if ((Object) this instanceof Player)
            info.setReturnValue(false);
    }
}
