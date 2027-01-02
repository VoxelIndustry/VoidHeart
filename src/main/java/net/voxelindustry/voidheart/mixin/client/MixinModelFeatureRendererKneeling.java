package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.voxelindustry.voidheart.client.body.bearing.KneelPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
public class MixinModelFeatureRendererKneeling
{
    @Inject(method = "prepareModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V", shift = At.Shift.AFTER))
    private <S> void voidheart$layKneel(ModelFeatureRenderer.Submit<S> submit, CallbackInfo callback)
    {
        KneelPose.lay(submit.model(), submit.state());
    }
}
