package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.shadowflesh.ShadowCloud;
import net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// A player who is a cloud of Shadow Flesh has no body, nor anything worn or held, nor a shadow: only their smoke is drawn, by ShadowCloud
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRendererShadowFlesh
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void voidheart$cloud(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo callback)
    {
        boolean cloud = entity instanceof Player player && ShadowFlesh.isCloud(player);
        state.setData(ShadowCloud.KEY, cloud);
        if (!cloud)
            return;
        state.isInvisible = true;
        // Otherwise the game draws a faint ghost of the body to its own player and their team
        state.isInvisibleToPlayer = true;
    }

    @ModifyExpressionValue(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private boolean voidheart$nothingWorn(boolean render, @Local(argsOnly = true) LivingEntityRenderState state)
    {
        return render && !state.getDataOrDefault(ShadowCloud.KEY, false);
    }
}
