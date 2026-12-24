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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.blight.EclipseThreadRender;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBolt;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A bolt of the forge master's: in flight, standing in a wall, or standing in the floor with a thread from it to whoever it holds. */
public class ForgeBoltRender extends EntityRenderer<ForgeBolt, ForgeBoltRender.State>
{
    private static final RenderType BODY = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/forge_bolt.png"));
    private static final float LONG = 2, HALF = 0.25F;
    /** How much of it is in what it struck. */
    private static final float SUNK = 0.35F;
    private static final int   LIT  = 12;
    private static final float THREAD = 0.07F;

    public static class State extends EntityRenderState
    {
        float yaw, pitch;
        boolean stuck;
        /** Where its thread is tied to whoever it holds, seen from it, or null, and how taut that is. */
        @Nullable Vec3 tied;
        float taut;
    }

    public ForgeBoltRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ForgeBolt bolt, State state, float partialTicks)
    {
        super.extractRenderState(bolt, state, partialTicks);
        var held = bolt.held();
        state.yaw = bolt.getYRot(partialTicks);
        state.pitch = held == null ? bolt.getXRot(partialTicks) : -90;
        state.stuck = bolt.isStuck();
        state.tied = held == null ? null : held.getPosition(partialTicks).add(0, held.getBbHeight() * 0.5, 0).subtract(bolt.getPosition(partialTicks));
        state.taut = bolt.isReeled() ? 1 : state.tied == null ? 0 : Mth.clamp((float) (state.tied.length() / ForgeBalance.TIE), 0.2F, 1);
        state.lightCoords = LightCoordsUtil.pack(Math.max(LIT, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
    }

    @Override
    protected AABB getBoundingBoxForCulling(ForgeBolt bolt, float partialTicks)
    {
        return super.getBoundingBoxForCulling(bolt, partialTicks).inflate(ForgeBalance.TIE + 2);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(state.yaw));
        poseStack.rotate(Axis.XP.rotationDegrees(-state.pitch));
        // Its head foremost along z, sunk in what it struck
        float head = state.stuck ? SUNK : LONG / 2;
        float front = state.tied != null ? -head : head, back = state.tied != null ? LONG - head : head - LONG;
        collector.submitCustomGeometry(poseStack, BODY, (pose, buffer) ->
        {
            quad(pose, buffer, front, back, HALF, 0, state.lightCoords);
            quad(pose, buffer, front, back, 0, HALF, state.lightCoords);
        });
        poseStack.popPose();
        if (state.tied == null)
            return;
        var eye = camera.pos.subtract(state.x, state.y, state.z);
        EclipseThreadRender.submitThread(poseStack, collector, new Vec3(0, LONG - SUNK - 0.2, 0), state.tied, eye, THREAD, 0.55F + 0.45F * state.taut, 0.5F * (1 - state.taut), state.ageInTicks);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float front, float back, float x, float y, int light)
    {
        vertex(pose, buffer, -x, -y, front, 0, 0, light);
        vertex(pose, buffer, x, y, front, 0, 1, light);
        vertex(pose, buffer, x, y, back, 1, 1, light);
        vertex(pose, buffer, -x, -y, back, 1, 0, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light)
    {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
