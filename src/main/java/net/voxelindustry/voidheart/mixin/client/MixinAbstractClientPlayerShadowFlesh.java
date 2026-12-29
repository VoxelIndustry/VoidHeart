package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.AbstractClientPlayer;
import net.voxelindustry.voidheart.client.shadowflesh.ShadowCloud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// The game widens the view with a player's speed, which at a cloud's would stretch it past bearing, so only a little of it counts
@Mixin(AbstractClientPlayer.class)
public abstract class MixinAbstractClientPlayerShadowFlesh
{
    @ModifyExpressionValue(method = "getFieldOfViewModifier",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double voidheart$steadyView(double speed)
    {
        return ShadowCloud.seenSpeed((AbstractClientPlayer) (Object) this, speed);
    }
}
