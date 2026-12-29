package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Folds a kneeling Changeling's legs
@Mixin(QuadrupedModel.class)
public abstract class MixinQuadrupedModelChangeling
{
    @Shadow @Final protected ModelPart rightHindLeg;
    @Shadow @Final protected ModelPart leftHindLeg;
    @Shadow @Final protected ModelPart rightFrontLeg;
    @Shadow @Final protected ModelPart leftFrontLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
    private void voidheart$kneel(LivingEntityRenderState state, CallbackInfo callback)
    {
        ChangelingLayer.foldOnAllFours(state, rightFrontLeg, leftFrontLeg, rightHindLeg, leftHindLeg);
    }
}
