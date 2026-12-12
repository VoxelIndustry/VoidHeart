package net.voxelindustry.voidheart.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.voxelindustry.voidheart.client.abomination.IndwellingClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Looking out of a creature, the player's own hands and what they hold stay with their body
@Mixin(GameRenderer.class)
public class MixinGameRendererIndwelling
{
    @WrapWithCondition(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V"))
    private boolean voidheart$noHandsWhileIndwelling(FirstPersonHandsAndItemsRenderer renderer, float partialTicks,
                                                     com.mojang.blaze3d.vertex.PoseStack poseStack,
                                                     net.minecraft.client.renderer.SubmitNodeCollector collector,
                                                     net.minecraft.client.renderer.state.level.PlayerRenderState player,
                                                     net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState hands)
    {
        return !IndwellingClient.active();
    }
}
