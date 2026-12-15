package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.SapperChargeModel;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.army.SapperCharge;

/**
 * A charge set against a wall, its lens blinking amber, quicker as its fuse runs down.
 */
public class SapperChargeRender extends EntityRenderer<SapperCharge, SapperChargeRender.State>
{
    /** Blinks a fuse's start and end, per tick. */
    private static final float BLINK_SLOW = 0.25F;
    private static final float BLINK_FAST = 1.6F;
    /** The lens's least light between blinks, out of 1. */
    private static final float LENS_LOW   = 0.25F;

    private final SapperChargeModel model;

    public static class State extends EntityRenderState
    {
        float yRot;
        float spent;
    }

    public SapperChargeRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new SapperChargeModel(context.bakeLayer(SapperChargeModel.LAYER));
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(SapperCharge charge, State state, float partialTicks)
    {
        super.extractRenderState(charge, state, partialTicks);
        state.yRot = charge.face().toYRot();
        state.spent = 1 - (charge.fuse() - partialTicks) / KeepBalance.CHARGE_FUSE;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yRot));
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.5F, 0);
        collector.submitModel(model, 0F, poseStack, RenderTypes.entityCutout(SapperChargeModel.TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY,
                -1, null, state.outlineColor);
        // The blink quickens as the fuse runs: its phase is the integral of a rate rising with what is spent
        float spent = Mth.clamp(state.spent, 0, 1);
        float phase = KeepBalance.CHARGE_FUSE * (BLINK_SLOW * spent + (BLINK_FAST - BLINK_SLOW) * spent * spent / 2);
        float lit = Mth.sin(phase) > 0 ? 1 : LENS_LOW;
        collector.submitModel(model, 0F, poseStack, RenderTypes.eyes(SapperChargeModel.GLOW), state.lightCoords, OverlayTexture.NO_OVERLAY,
                ARGB.white(lit), null, 0);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
