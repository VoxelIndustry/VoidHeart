package net.voxelindustry.voidheart.client.render.abysswell;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.abysswell.PalatineGate;

/**
 * The shut gate's leaves parting: a slit of the abyss opening from their seam, floor to head, a filament of the halls' light along each leaf's edge.
 */
public class PalatineGateRender extends EntityRenderer<PalatineGate, PalatineGateRender.State>
{
    /** How far before the gate's face the slit lies, and the filaments before it. */
    private static final float BEFORE   = 0.02F;
    private static final float FILAMENT = 1 / 16F;
    private static final int   LIGHT    = 0xFF46D69A;
    private static final float LEAST    = 0.01F;

    public static class State extends EntityRenderState
    {
        Direction face = Direction.NORTH;
        float parted;
    }

    public PalatineGateRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(PalatineGate gate, State state, float partialTicks)
    {
        super.extractRenderState(gate, state, partialTicks);
        state.face = gate.face();
        float parted = gate.parted(partialTicks);
        state.parted = parted * parted * (3 - 2 * parted);
    }

    @Override
    protected AABB getBoundingBoxForCulling(PalatineGate gate, float partialTicks)
    {
        return super.getBoundingBoxForCulling(gate, partialTicks).inflate(PalatineGate.WIDTH, 0, PalatineGate.WIDTH).expandTowards(0, PalatineGate.HEIGHT, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float half = state.parted * PalatineGate.WIDTH / 2;
        if (half < LEAST)
            return;
        slit(poseStack, collector, state.face, half, PalatineGate.HEIGHT / 2F);
    }

    /** A slit of the abyss standing on the pose's origin, half as wide and as high as given, a filament of light down each side. */
    static void slit(PoseStack poseStack, SubmitNodeCollector collector, Direction face, float half, float high)
    {
        poseStack.pushPose();
        poseStack.translate(face.getStepX() * BEFORE, high, face.getStepZ() * BEFORE);
        WellMirrors.submit(poseStack, collector, WellMirrors.blank(), face, half, high, 0, 1, 0);
        poseStack.translate(face.getStepX() * BEFORE, 0, face.getStepZ() * BEFORE);
        float rightX = face.getStepZ(), rightZ = -face.getStepX();
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (int side = -1; side <= 1; side += 2)
            {
                float in = side * half, out = side * (half + FILAMENT);
                float left = Math.min(in, out), right = Math.max(in, out);
                corner(pose, buffer, left, -high, rightX, rightZ);
                corner(pose, buffer, right, -high, rightX, rightZ);
                corner(pose, buffer, right, high, rightX, rightZ);
                corner(pose, buffer, left, high, rightX, rightZ);
            }
        });
        poseStack.popPose();
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float u, float v, float rightX, float rightZ)
    {
        buffer.addVertex(pose, u * rightX, v, u * rightZ).setColor(LIGHT);
    }
}
