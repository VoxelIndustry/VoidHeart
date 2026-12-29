package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Lets a Changeling's own head hang asleep, and tells its layer where the creature really looks
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRendererChangeling
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void voidheart$extractChangeling(LivingEntity entity, LivingEntityRenderState state, float partialTicks, CallbackInfo callback)
    {
        ChangelingLayer.extract(entity, state, partialTicks);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void voidheart$kneelChangeling(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float entityScale, CallbackInfo callback)
    {
        ChangelingLayer.tip(state, poseStack);
    }
}
