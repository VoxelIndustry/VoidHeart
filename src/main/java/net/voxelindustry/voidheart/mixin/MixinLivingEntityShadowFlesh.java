package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// A cloud of Shadow Flesh leaps only when its player jumps, never when auto-jump does
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityShadowFlesh
{
    @ModifyExpressionValue(method = "getJumpPower(F)F",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double voidheart$ownLeapOnly(double strength)
    {
        return (Object) this instanceof Player player ? ShadowFlesh.jumpStrength(player, strength) : strength;
    }
}
