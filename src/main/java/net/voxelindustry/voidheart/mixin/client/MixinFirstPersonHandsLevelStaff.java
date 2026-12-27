package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.star.LevelStaff;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In first person a staff held level lies along the view, and what the other hand holds is out of sight: that hand is on the staff. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class MixinFirstPersonHandsLevelStaff
{
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$levelStaff(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand,
                                      float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                      CallbackInfo callback)
    {
        var player = Minecraft.getInstance().player;
        var held = player == null || state.isScoping ? null : LevelStaff.of(player, partialTicks);
        if (held == null)
            return;
        callback.cancel();
        boolean main = hand == InteractionHand.MAIN_HAND;
        if (held.right() != ((player.getMainArm() == HumanoidArm.RIGHT) == main))
            return;
        poseStack.pushPose();
        LevelStaff.layInView(held, inverseArmHeight, poseStack);
        (main ? state.mainHandRenderState : state.offHandRenderState).submit(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
