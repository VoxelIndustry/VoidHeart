package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.PeacockGem;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A gem flung from the Peacock's train: one camera-facing quad of a cut gem of its crystal, lit whatever the dark around it. A single quad never
 * overlaps itself.
 */
public class PeacockGemRender extends EntityRenderer<PeacockGem, PeacockGemRender.State>
{
    private static final RenderType AZURIUM = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath(MODID, "textures/entity/peacock_gem_azurium.png"));
    private static final RenderType RUBRUM = RenderTypes.entityTranslucentEmissive(Identifier.fromNamespaceAndPath(MODID, "textures/entity/peacock_gem_rubrum.png"));
    private static final float RADIUS = 0.22F;
    private static final float SPIN_RATE = 0.35F;

    public static class State extends EntityRenderState
    {
        public GeodeCrystal crystal = GeodeCrystal.AZURIUM;
    }

    public PeacockGemRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(PeacockGem gem, State state, float partialTicks)
    {
        super.extractRenderState(gem, state, partialTicks);
        state.crystal = gem.crystal();
    }

    @Override
    protected int getBlockLightLevel(PeacockGem entity, BlockPos pos)
    {
        return 15;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0, state.boundingBoxHeight / 2, 0);
        poseStack.rotate(camera.orientation);
        poseStack.rotate(com.mojang.math.Axis.ZP.rotation(state.ageInTicks * SPIN_RATE));
        collector.submitCustomGeometry(poseStack, state.crystal == GeodeCrystal.RUBRUM ? RUBRUM : AZURIUM, (pose, buffer) ->
        {
            vertex(pose, buffer, -RADIUS, -RADIUS, 0, 1);
            vertex(pose, buffer, RADIUS, -RADIUS, 1, 1);
            vertex(pose, buffer, RADIUS, RADIUS, 1, 0);
            vertex(pose, buffer, -RADIUS, RADIUS, 0, 0);
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float u, float v)
    {
        buffer.addVertex(pose, x, y, 0)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
