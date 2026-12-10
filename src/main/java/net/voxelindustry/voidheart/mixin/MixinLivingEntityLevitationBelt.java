package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.levitation.LevitationBelts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A Levitation Belt's fading lift lowers the gravity its wearer feels while they sink, and the belt lifts the jumps its wearer makes themselves.
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityLevitationBelt
{
    @Inject(method = "getEffectiveGravity", at = @At("RETURN"), cancellable = true)
    private void voidheart$fadingLift(CallbackInfoReturnable<Double> info)
    {
        if ((Object) this instanceof Player player)
            info.setReturnValue(LevitationBelts.gravity(player, info.getReturnValue()));
    }

    // Added to the strength before the jump's multiplier and the block's jump factor, so honey still holds a belted jump down
    @ModifyExpressionValue(method = "getJumpPower(F)F",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double voidheart$beltedJump(double strength)
    {
        if ((Object) this instanceof Player player)
            return strength + LevitationBelts.jumpBonus(player, strength);
        return strength;
    }
}
