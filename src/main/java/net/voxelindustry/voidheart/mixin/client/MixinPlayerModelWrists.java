package net.voxelindustry.voidheart.mixin.client;

import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.voxelindustry.voidheart.client.body.farhand.Wrists;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every player shares this model, so its arms are made whole again for the rest
@Mixin(PlayerModel.class)
public class MixinPlayerModelWrists
{
    @Inject(method = "<init>", at = @At("TAIL"))
    private void voidheart$whole(ModelPart root, boolean slim, CallbackInfo callback)
    {
        var model = (PlayerModel) (Object) this;
        Wrists.show(model, true, false, false, true, 0);
        Wrists.show(model, false, false, false, true, 0);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void voidheart$sever(AvatarRenderState state, CallbackInfo callback)
    {
        Wrists.pose((PlayerModel) (Object) this, state, ((FabricRenderState) state).getDataOrDefault(Wrists.KEY, Wrists.Look.WHOLE));
    }
}
