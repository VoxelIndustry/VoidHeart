package net.voxelindustry.voidheart.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.star.LevelStaff;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A staff held level is laid under both hands rather than hung from the one that holds it, see {@link LevelStaff}. */
@Mixin(ItemInHandLayer.class)
public abstract class MixinItemInHandLayerLevelStaff
{
    /** How far a crouch lowers a body, in pixels. */
    @Unique
    private static final float CROUCH = 3.2F;

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void voidheart$levelStaff(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm, PoseStack poseStack,
                                      SubmitNodeCollector collector, int lightCoords, CallbackInfo callback)
    {
        var held = state.getData(LevelStaff.KEY);
        if (held == null || item.isEmpty() || held.right() != (arm == HumanoidArm.RIGHT))
            return;
        poseStack.pushPose();
        LevelStaff.lay(held, state instanceof HumanoidRenderState humanoid && humanoid.isCrouching ? CROUCH : 0, poseStack);
        item.submit(poseStack, collector, lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        callback.cancel();
    }
}
