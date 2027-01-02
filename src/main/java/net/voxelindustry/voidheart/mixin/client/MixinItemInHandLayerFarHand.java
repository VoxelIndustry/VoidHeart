package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.body.farhand.Wrists;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// What a far hand carries goes with it
@Mixin(ItemInHandLayer.class)
public abstract class MixinItemInHandLayerFarHand
{
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$carriedOff(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack,
                                      SubmitNodeCollector collector, int lightCoords, CallbackInfo callback)
    {
        if (((FabricRenderState) state).getDataOrDefault(Wrists.KEY, Wrists.Look.WHOLE).arm(arm == HumanoidArm.RIGHT).gone())
            callback.cancel();
    }
}
