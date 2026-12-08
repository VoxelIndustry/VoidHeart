package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.client.render.state.VoidAltarRenderState;
import net.voxelindustry.voidheart.client.util.MathUtil;

public class CraftingOverlayRender
{
    private static final int FULL_BRIGHT = 15728880;

    // Arrows either side of the rite's result while its item could still become another rite
    private static final String ARROW_LEFT    = "◀";
    private static final String ARROW_RIGHT   = "▶";
    private static final float  ARROW_SPREAD  = 0.34F;
    private static final float  ARROW_HEIGHT  = 2;
    private static final float  ARROW_SCALE   = 1 / 48F;
    private static final int    ARROW_COLOR   = 0xFFA878FF;

    static void submitCraftingOverlay(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        // Render count text label
        if (!state.output.isEmpty() && state.outputCount > 1)
        {
            poseStack.pushPose();
            poseStack.translate(0.5, 1.85, 0.5);
            poseStack.scale(1 / 64F, 1 / 64F, 1 / 64F);
            poseStack.rotate(camera.orientation);
            // Text runs down its y, so it turns over on x like the arrows; turning on y read it mirrored
            poseStack.rotate(MathUtil.quatFromAngleDegrees(180, MathUtil.POSITIVE_X));
            collector.submitText(poseStack, 6, -6, Component.literal(String.valueOf(state.outputCount)).getVisualOrderText(),
                    true, DisplayMode.NORMAL, state.lightCoords, 0xFFFFFFFF, 0, 0);
            poseStack.popPose();
        }

        if (state.choices > 1)
        {
            submitArrow(state, poseStack, collector, camera, -ARROW_SPREAD, ARROW_LEFT);
            submitArrow(state, poseStack, collector, camera, ARROW_SPREAD, ARROW_RIGHT);
        }

        poseStack.pushPose();
        poseStack.translate(0.5, 1.75, 0.5);
        poseStack.scale(2 / 16F, 2 / 16F, 2 / 16F);
        // Items face the camera through its orientation alone, as vanilla's thrown items do; turning them further shows their back
        poseStack.rotate(camera.orientation);

        if (!state.output.isEmpty())
        {
            poseStack.translate(0, 2, 0);
            poseStack.scale(2.5F, 2.5F, 2.5F);

            state.output.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            poseStack.scale(0.6F, 0.6F, 0.6F);
            poseStack.translate(0, -2, 0);
        }

        poseStack.translate(-(state.toConsume.size() - 1) / 2F - 0.5F, 0, 0);

        for (var stack : state.toConsume)
        {
            poseStack.translate(1, 0, 0);
            stack.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }

        poseStack.popPose();
    }

    /**
     * One arrow beside the result, at a sideways offset seen from the camera.
     */
    private static void submitArrow(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, float side, String arrow)
    {
        poseStack.pushPose();
        poseStack.translate(0.5, ARROW_HEIGHT, 0.5);
        poseStack.rotate(camera.orientation);
        poseStack.translate(side, 0, 0);
        poseStack.scale(ARROW_SCALE, ARROW_SCALE, ARROW_SCALE);
        // Text runs down its y, so it turns over on x to stand upright facing the camera
        poseStack.rotate(MathUtil.quatFromAngleDegrees(180, MathUtil.POSITIVE_X));
        var text = Component.literal(arrow).getVisualOrderText();
        collector.submitText(poseStack, -Minecraft.getInstance().font.width(text) / 2F, -4, text, false, DisplayMode.NORMAL, FULL_BRIGHT, ARROW_COLOR, 0, 0);
        poseStack.popPose();
    }
}
