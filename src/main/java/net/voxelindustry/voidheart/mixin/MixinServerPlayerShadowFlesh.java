package net.voxelindustry.voidheart.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// In the void, a cloud of Shadow Flesh runs and jumps without hunger
@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayerShadowFlesh
{
    @WrapWithCondition(method = { "checkMovementStatistics", "jumpFromGround" },
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V"))
    private boolean voidheart$voidFeedsTheCloud(ServerPlayer self, float amount)
    {
        return !ShadowFlesh.runsFree(self);
    }
}
