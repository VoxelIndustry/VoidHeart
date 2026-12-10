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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Where the Weeper weeps: a stain of black blood spreading over the floor in a few whole steps, its rim wet and dark red, then in its last ticks a slug of
 * falling blood coming down onto it from high over the mark. Both take the light of the hall, as blood does; nothing of it glows.
 */
public class WeeperTearRender extends EntityRenderer<WeeperTear, WeeperTearRender.State>
{
    private static final Identifier STAIN = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/weeper_tear.png");
    private static final Identifier FALL  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/weeper_tear_fall.png");
    private static final RenderType STAIN_TYPE = RenderTypes.entityTranslucent(STAIN);
    private static final RenderType FALL_TYPE  = RenderTypes.entityTranslucentCull(FALL);

    /** The stain's frames, stacked down its texture, each a step further spread; the texture is three blocks across at a pixel a sixteenth of a block. */
    static final int    STAIN_FRAMES = 6;
    private static final float LIFT   = 0.012F;
    /** How wide and long the falling slug is, in blocks, and how many crossed sheets it is drawn as. */
    private static final float SLUG_WIDTH  = 0.5F;
    private static final float SLUG_LENGTH = 2;
    private static final int   SLUG_SHEETS = 2;

    public static class State extends EntityRenderState
    {
        float age;
    }

    public WeeperTearRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WeeperTear tear, State state, float partialTicks)
    {
        super.extractRenderState(tear, state, partialTicks);
        state.age = tear.tickCount + partialTicks;
    }

    @Override
    protected AABB getBoundingBoxForCulling(WeeperTear tear, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(tear, partialTicks);
        return box.inflate(WeeperTear.RADIUS, 0, WeeperTear.RADIUS).expandTowards(0, WeeperTear.FALL_FROM + SLUG_LENGTH, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        int light = state.lightCoords;
        int frame = Math.min(STAIN_FRAMES - 1, (int) (WeeperTear.spread(state.age) * STAIN_FRAMES));
        float v0 = (float) frame / STAIN_FRAMES;
        float v1 = (float) (frame + 1) / STAIN_FRAMES;
        float half = (float) WeeperTear.RADIUS;
        poseStack.pushPose();
        poseStack.translate(0, LIFT, 0);
        collector.submitCustomGeometry(poseStack, STAIN_TYPE, (pose, buffer) ->
        {
            flat(pose, buffer, -half, -half, 0, v0, light);
            flat(pose, buffer, -half, half, 0, v1, light);
            flat(pose, buffer, half, half, 1, v1, light);
            flat(pose, buffer, half, -half, 1, v0, light);
        });
        poseStack.popPose();

        float fallen = WeeperTear.fallen(state.age);
        if (fallen <= 0)
            return;
        // The slug's foot comes down from high over the mark to the floor as it falls
        float foot = (float) WeeperTear.FALL_FROM * (1 - fallen);
        float head = foot + SLUG_LENGTH;
        float w = SLUG_WIDTH / 2;
        collector.submitCustomGeometry(poseStack, FALL_TYPE, (pose, buffer) ->
        {
            for (int sheet = 0; sheet < SLUG_SHEETS; sheet++)
            {
                float angle = sheet * Mth.PI / SLUG_SHEETS;
                float dx = Mth.cos(angle) * w;
                float dz = Mth.sin(angle) * w;
                float nx = -Mth.sin(angle);
                float nz = Mth.cos(angle);
                // Each sheet drawn once per side, the back wound the other way, so neither side is culled or turned dark
                upright(pose, buffer, -dx, -dz, dx, dz, foot, head, nx, nz, light);
                upright(pose, buffer, dx, dz, -dx, -dz, foot, head, -nx, -nz, light);
            }
        });
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, float u, float v, int light)
    {
        buffer.addVertex(pose, x, 0, z)
                .setColor(ARGB.white(1F))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    private static void upright(PoseStack.Pose pose, VertexConsumer buffer, float x0, float z0, float x1, float z1, float foot, float head, float nx, float nz,
                                 int light)
    {
        vertex(pose, buffer, x0, foot, z0, 0, 1, nx, nz, light);
        vertex(pose, buffer, x1, foot, z1, 1, 1, nx, nz, light);
        vertex(pose, buffer, x1, head, z1, 1, 0, nx, nz, light);
        vertex(pose, buffer, x0, head, z0, 0, 0, nx, nz, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, float nx, float nz, int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(ARGB.white(1F))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, 0, nz);
    }
}
