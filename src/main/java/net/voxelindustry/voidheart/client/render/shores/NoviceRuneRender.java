package net.voxelindustry.voidheart.client.render.shores;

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
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.army.NoviceRune;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Novice's rune: one flat quad of green lines lying a hair over the floor, lit whatever the light, brightening in three steps as its fuse burns and
 * flickering in its last ticks before it erupts.
 */
public class NoviceRuneRender extends EntityRenderer<NoviceRune, NoviceRuneRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/novice_rune.png");
    private static final RenderType TYPE    = RenderTypes.entityTranslucentEmissive(TEXTURE);
    private static final float      LIFT    = 0.015F;
    /** Its alpha in each third of its fuse, and in the flicker of its last ticks. */
    private static final int[]      ALPHAS  = { 90, 160, 235 };
    private static final int        FLICKER = 120;
    private static final int        FLICKER_TICKS = 6;
    private static final int        GLOW_LIGHT = LightCoordsUtil.pack(15, 15);

    public static class State extends EntityRenderState
    {
        float age;
    }

    public NoviceRuneRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(NoviceRune rune, State state, float partialTicks)
    {
        super.extractRenderState(rune, state, partialTicks);
        state.age = rune.tickCount + partialTicks;
    }

    @Override
    protected AABB getBoundingBoxForCulling(NoviceRune rune, float partialTicks)
    {
        return super.getBoundingBoxForCulling(rune, partialTicks).inflate(NoviceRune.RADIUS);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        int step = Math.min(ALPHAS.length - 1, (int) (NoviceRune.lit(state.age) * ALPHAS.length));
        int alpha = ALPHAS[step];
        if (state.age > NoviceRune.FUSE - FLICKER_TICKS && ((int) state.age & 1) == 0)
            alpha = FLICKER;
        int color = ARGB.color(alpha, 0xFFFFFF);
        float half = (float) NoviceRune.RADIUS;
        poseStack.pushPose();
        poseStack.translate(0, LIFT, 0);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            vertex(pose, buffer, -half, -half, 0, 0, color);
            vertex(pose, buffer, -half, half, 0, 1, color);
            vertex(pose, buffer, half, half, 1, 1, color);
            vertex(pose, buffer, half, -half, 1, 0, color);
        });
        poseStack.popPose();
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, 0, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(GLOW_LIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
