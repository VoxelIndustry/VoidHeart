package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.state.ArmoredConvoyRenderState;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A stand-in for the Armored Convoy until its look is agreed: each segment a plated hull on four legs of flesh, the cars where the head's trail puts
 * them, grown from nothing as it assembles and shrunk away as it comes apart. Both are opaque, culled and wound counter-clockwise from outside; the legs
 * stop a hair under the hull so no faces share a plane. About 120 quads a convoy, rebuilt each frame.
 */
public class ArmoredConvoyRender extends EntityRenderer<ArmoredConvoy, ArmoredConvoyRenderState>
{
    private static final RenderType HULL = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(MODID, "textures/block/underway/steel_plate.png"));
    private static final RenderType FLESH = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(MODID, "textures/block/underway/flesh.png"));

    private static final float HALF_WIDTH  = ConvoyBalance.WIDTH / 2 - 0.2F;
    private static final float HALF_LENGTH = (float) ConvoyBalance.SEGMENT_LENGTH / 2 - 0.25F;
    private static final float HULL_BOTTOM = 1.2F;
    private static final float HULL_TOP    = ConvoyBalance.HEIGHT - 0.3F;
    private static final float LEG_HALF    = 0.25F;
    private static final float LEG_GAP     = 0.01F;
    private static final float STRIDE      = 0.6F;
    private static final float LIFT        = 0.35F;

    public ArmoredConvoyRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public ArmoredConvoyRenderState createRenderState()
    {
        return new ArmoredConvoyRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(ArmoredConvoy convoy, float partialTicks)
    {
        return super.getBoundingBoxForCulling(convoy, partialTicks).inflate(ConvoyBalance.BODY_LENGTH, 0, ConvoyBalance.BODY_LENGTH);
    }

    @Override
    public void extractRenderState(ArmoredConvoy convoy, ArmoredConvoyRenderState state, float partialTicks)
    {
        super.extractRenderState(convoy, state, partialTicks);
        var segments = convoy.segments();
        for (int i = 0; i < segments.length; i++)
        {
            state.segmentX[i] = (float) (segments[i][0] - segments[0][0]);
            state.segmentZ[i] = (float) (segments[i][1] - segments[0][1]);
            state.segmentYaw[i] = i == 0 ? Mth.rotLerp(partialTicks, convoy.yRotO, convoy.getYRot()) : (float) segments[i][2];
        }
        state.stage = convoy.stage();
        float age = convoy.stageAge() + partialTicks;
        state.whole = switch (state.stage)
        {
            case ASSEMBLING -> Math.clamp(age / ConvoyBalance.ASSEMBLING, 0, 1);
            case HUNTING -> 1;
            case COMING_APART -> 1 - Math.clamp(age / ConvoyBalance.COMING_APART, 0, 1);
        };
        state.walk = convoy.walkAnimation.position(partialTicks);
    }

    @Override
    public void submit(ArmoredConvoyRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.whole <= 0)
            return;
        int light = state.lightCoords;
        for (int i = 0; i < state.segmentX.length; i++)
        {
            float lift = (float) Math.sin(state.walk * 0.5F + i * 1.3F) * 0.05F;
            poseStack.pushPose();
            poseStack.translate(state.segmentX[i], lift, state.segmentZ[i]);
            poseStack.rotate(Axis.YP.rotationDegrees(-state.segmentYaw[i]));
            poseStack.scale(state.whole, state.whole, state.whole);
            collector.submitCustomGeometry(poseStack, HULL, (pose, buffer) -> box(pose, buffer, -HALF_WIDTH, HULL_BOTTOM, -HALF_LENGTH, HALF_WIDTH, HULL_TOP, HALF_LENGTH, light));
            float phase = state.walk * STRIDE + i;
            collector.submitCustomGeometry(poseStack, FLESH, (pose, buffer) ->
            {
                for (int leg = 0; leg < 4; leg++)
                {
                    float x = (leg & 1) == 0 ? -HALF_WIDTH + LEG_HALF : HALF_WIDTH - LEG_HALF;
                    float z = ((leg & 2) == 0 ? -1 : 1) * (HALF_LENGTH - LEG_HALF) + (float) Math.sin(phase + leg * Math.PI / 2) * LIFT;
                    box(pose, buffer, x - LEG_HALF, 0, z - LEG_HALF, x + LEG_HALF, HULL_BOTTOM - LEG_GAP, z + LEG_HALF, light);
                }
            });
            poseStack.popPose();
        }
    }

    /** A box, each face wound counter-clockwise seen from outside and given the whole texture. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int light)
    {
        quad(pose, buffer, light, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(pose, buffer, light, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(pose, buffer, light, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, buffer, light, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        quad(pose, buffer, light, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(pose, buffer, light, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, float nx, float ny, float nz, float... corners)
    {
        float[] u = { 0, 1, 1, 0 };
        float[] v = { 1, 1, 0, 0 };
        for (int corner = 0; corner < 4; corner++)
        {
            buffer.addVertex(pose, corners[corner * 3], corners[corner * 3 + 1], corners[corner * 3 + 2])
                    .setColor(0xFFFFFFFF)
                    .setUv(u[corner], v[corner])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, nx, ny, nz);
        }
    }
}
