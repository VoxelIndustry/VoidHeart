package net.voxelindustry.voidheart.mixin;

import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A player who is a cloud of Shadow Flesh keeps their speed through a jump
@Mixin(Player.class)
public abstract class MixinPlayerShadowFlesh
{
    @Inject(method = "getFlyingSpeed", at = @At("RETURN"), cancellable = true)
    private void voidheart$cloudInTheAir(CallbackInfoReturnable<Float> info)
    {
        if (ShadowFlesh.isCloud((Player) (Object) this))
            info.setReturnValue(info.getReturnValue() * ShadowRules.AIR_PUSH);
    }
}
