package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteKnife;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Jester's thrown knife: its sprite on the upright plane along its flight, tumbling end over end. The cutout type culls nothing, so the one quad shows from
 * both sides.
 */
public class MarionetteKnifeRender extends EntityRenderer<MarionetteKnife, MarionetteKnifeRender.State>
{
    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/marionette_knife.png"));
    private static final float SIZE = 0.6F;
    private static final float TUMBLE_DEGREES_PER_TICK = 40;
    // The sprite is drawn point up and to the right, corner to corner
    private static final float SPRITE_TURN = -45;

    public static class State extends EntityRenderState
    {
        float yRot;
        float tumble;
    }

    public MarionetteKnifeRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(MarionetteKnife knife, State state, float partialTicks)
    {
        super.extractRenderState(knife, state, partialTicks);
        state.yRot = knife.getYRot(partialTicks);
        state.tumble = (knife.tickCount + partialTicks) * TUMBLE_DEGREES_PER_TICK;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0, 0.125F, 0);
        poseStack.rotateDegrees(Axis.YP, state.yRot);
        poseStack.rotateDegrees(Axis.XP, state.tumble);
        poseStack.rotateDegrees(Axis.XP, SPRITE_TURN);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            float half = SIZE / 2;
            vertex(pose, buffer, 0, -half, -half, 0, 1, light, 1, 0, 0);
            vertex(pose, buffer, 0, half, -half, 0, 0, light, 1, 0, 0);
            vertex(pose, buffer, 0, half, half, 1, 0, light, 1, 0, 0);
            vertex(pose, buffer, 0, -half, half, 1, 1, light, 1, 0, 0);
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(-1)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
