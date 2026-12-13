package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.MawGateModel;
import net.voxelindustry.voidheart.common.invasion.worm.MawGate;

/**
 * The way through a dead worm: its puckered lips round a dark gullet, standing upright and facing the way it leads out of.
 */
public class MawGateRender extends EntityRenderer<MawGate, MawGateRender.State>
{
    public static class State extends EntityRenderState
    {
        public float yaw;
    }

    private final MawGateModel model;

    public MawGateRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new MawGateModel(context.bakeLayer(MawGateModel.LAYER));
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(MawGate gate, State state, float partialTicks)
    {
        super.extractRenderState(gate, state, partialTicks);
        state.yaw = gate.getYRot();
    }

    @Override
    protected AABB getBoundingBoxForCulling(MawGate gate, float partialTicks)
    {
        return new AABB(gate.position(), gate.position()).inflate(MawGate.RADIUS + 0.5);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        float scale = MawGateModel.SCALE;
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yaw));
        poseStack.scale(-scale, -scale, scale);
        collector.submitModel(model, state, poseStack, model.renderType(JormungandrRender.TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
