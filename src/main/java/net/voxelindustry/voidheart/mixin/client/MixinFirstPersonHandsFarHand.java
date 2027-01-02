package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.body.farhand.FarHands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// With a hand away at something far, its player sees the arm it left, and what it carries is where it is
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class MixinFirstPersonHandsFarHand
{
    @Shadow
    private void renderPlayerArm(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, float inverseArmHeight, float attack, HumanoidArm arm,
                                 PlayerRenderState playerState)
    {
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$armAlone(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand,
                                    float attack, ItemStack stack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                    CallbackInfo callback)
    {
        var player = Minecraft.getInstance().player;
        var avatar = playerState.avatarRenderState;
        if (player == null || avatar == null || avatar.isInvisible)
            return;
        var arm = hand == InteractionHand.MAIN_HAND ? avatar.mainArm : avatar.mainArm.getOpposite();
        if (FarHands.away(player, arm == HumanoidArm.RIGHT, partialTicks) == null)
            return;
        poseStack.pushPose();
        renderPlayerArm(poseStack, collector, lightCoords, 0, attack, arm, playerState);
        poseStack.popPose();
        callback.cancel();
    }
}
