package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.MarshalModel;
import net.voxelindustry.voidheart.client.render.MarshalMarkRing;
import net.voxelindustry.voidheart.client.render.state.SecurityMobRenderState;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.security.Marshal;

/**
 * Draws the Marshal: its shutters, its lamp's beam on whom it signals (its aiming line) and up the ceiling as it calls its reserve, and the amber ring
 * round whom it marked. The ring is drawn from here, where the Marshal stands, so its culling box reaches as far as it sees.
 */
public class MarshalRender extends SecurityMobRender<Marshal, SecurityMobRenderState.Marshal, MarshalModel>
{
    /** How far its lamp's beam reaches up the ceiling as it calls. */
    private static final double SWEEP_BEAM = 7;

    public MarshalRender(EntityRendererProvider.Context context)
    {
        // A head unit is never refitted, so it wears no band
        super(context, new MarshalModel(context.bakeLayer(MarshalModel.LAYER)), 0.7F, "marshal", SecurityMobRenderState.Marshal::new, MarshalRender::extract);
    }

    private static void extract(Marshal marshal, SecurityMobRenderState.Marshal state, float partialTicks)
    {
        state.shutters = Mth.lerp(partialTicks, marshal.shuttersO, marshal.shutters);
        state.signalling = marshal.signalTicks() > 0;
        state.sweep = marshal.callTicks() > 0 ? Mth.lerp(partialTicks, marshal.sweepO, marshal.sweep) : 0;
        if (state.sweep > 0)
        {
            // Its lamp turned up, sweeping round: the beam follows the lamp as the model turns it
            float yaw = state.bodyRot + state.sweep * MarshalModel.SWEEP_RATE * Mth.RAD_TO_DEG;
            var way = Vec3.directionFromRotation(-MarshalModel.SWEEP_TILT * Mth.RAD_TO_DEG, yaw);
            state.aimTo = state.muzzle.add(way.scale(SWEEP_BEAM));
            state.locked = true;
        }
        else if (state.signalling)
            state.locked = true;
        state.marked = null;
        int id = marshal.markedId();
        var marked = id >= 0 ? marshal.level().getEntity(id) : null;
        if (marked != null && !marked.isRemoved())
        {
            state.marked = marked.getPosition(partialTicks).subtract(marshal.getPosition(partialTicks));
            state.markedWidth = marked.getBbWidth();
            state.markedHeight = marked.getBbHeight();
        }
    }

    /** Its ring is drawn wherever whom it marked stands, as far as it sees. */
    @Override
    protected AABB getBoundingBoxForCulling(Marshal marshal, float partialTicks)
    {
        return marshal.getBoundingBox().inflate(SecurityBalance.MARSHAL_SIGHT + 4);
    }

    @Override
    public void submit(SecurityMobRenderState.Marshal state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.marked == null || state.deathTime > 0)
            return;
        poseStack.pushPose();
        poseStack.translate(state.marked.x, state.marked.y, state.marked.z);
        MarshalMarkRing.submit(poseStack, collector, state.markedWidth, state.markedHeight, state.ageInTicks);
        poseStack.popPose();
    }
}
