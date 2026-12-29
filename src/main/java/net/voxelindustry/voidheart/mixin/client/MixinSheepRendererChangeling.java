package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.client.renderer.entity.state.SheepRenderState;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Lets a Changeling sheep's head hang, which its model turns by its grazing alone
@Mixin(SheepRenderer.class)
public class MixinSheepRendererChangeling
{
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/animal/sheep/Sheep;Lnet/minecraft/client/renderer/entity/state/SheepRenderState;F)V",
            at = @At("TAIL"))
    private void voidheart$hangHead(Sheep sheep, SheepRenderState state, float partialTicks, CallbackInfo callback)
    {
        ChangelingLayer.graze(state);
    }
}
