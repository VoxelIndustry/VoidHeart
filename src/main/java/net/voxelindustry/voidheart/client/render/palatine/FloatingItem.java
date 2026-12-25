package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** An item drawn in the air of the halls at full light, by no entity. */
final class FloatingItem
{
    private FloatingItem()
    {
    }

    /** Draws an item with its middle at a place in the world, turned about the upright by an angle in degrees. */
    static void submit(LevelRenderContext context, ItemStack stack, double x, double y, double z, float turn, float scale, int seed)
    {
        var minecraft = Minecraft.getInstance();
        var camera = context.levelState().cameraRenderState.pos;
        var pose = context.poseStack();
        pose.pushPose();
        // In double, then cast, so nothing jitters far from the world's origin
        pose.translate((float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z));
        pose.rotate(Axis.YP.rotationDegrees(turn));
        pose.scale(scale, scale, scale);
        // One state for each submit, since they are only read as the frame is flushed
        var state = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.FIXED, minecraft.level, null, seed);
        state.submit(pose, context.submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
