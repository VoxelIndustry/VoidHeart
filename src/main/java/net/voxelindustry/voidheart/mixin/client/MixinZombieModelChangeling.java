package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Folds a kneeling Changeling's legs and lets its arms hang, its armour's along with them
@Mixin(ZombieModel.class)
public abstract class MixinZombieModelChangeling
{
    @Inject(method = "setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/ZombieRenderState;)V", at = @At("TAIL"))
    private void voidheart$sleepwalk(ZombieRenderState state, CallbackInfo callback)
    {
        var model = (ZombieModel<?>) (Object) this;
        ChangelingLayer.hangArms(state, model.rightArm, model.leftArm);
        ChangelingLayer.foldUpright(state, model.rightLeg, model.leftLeg);
    }
}
