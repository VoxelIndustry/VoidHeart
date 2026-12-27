package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.voxelindustry.voidheart.common.content.star.litany.MouthMaking;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Whoever holds a Furious Sun Mouth open in flight sinks only as slowly as they creep. */
@Mixin(LocalPlayer.class)
public abstract class MixinLocalPlayerSunMouth
{
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
    private float voidheart$creep(float speed)
    {
        return SunMouth.heldBy((LocalPlayer) (Object) this) == null ? speed : speed * MouthMaking.CREEP;
    }
}
