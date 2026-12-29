package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Folds a kneeling Changeling's legs
@Mixin(VillagerModel.class)
public abstract class MixinVillagerModelChangeling
{
    @Shadow @Final private ModelPart rightLeg;
    @Shadow @Final private ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/VillagerRenderState;)V", at = @At("TAIL"))
    private void voidheart$kneel(VillagerRenderState state, CallbackInfo callback)
    {
        ChangelingLayer.foldUpright(state, rightLeg, leftLeg);
    }
}
