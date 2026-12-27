package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.voxelindustry.voidheart.client.render.star.LevelStaff;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a Furious Sun Mouth is open before their staff, its bearer has both hands on it, see {@link LevelStaff}. */
@Mixin(HumanoidModel.class)
public abstract class MixinHumanoidModelLevelStaff
{
    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void voidheart$levelStaff(HumanoidRenderState state, CallbackInfo callback)
    {
        var held = state.getData(LevelStaff.KEY);
        if (held != null)
            LevelStaff.pose(held, rightArm, leftArm);
    }
}
