package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.GunlayerModel;
import net.voxelindustry.voidheart.client.render.GlanceRing;
import net.voxelindustry.voidheart.client.render.SecurityBeams;
import net.voxelindustry.voidheart.client.render.state.SecurityMobRenderState;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.security.Gunlayer;

/**
 * Draws the Gunlayer: its rifle shouldered as it lays and its rangefinder's lenses turning, and the way its round will take, bent at every glance, with a
 * faint ring of light on each rib the round will strike; then the streak of the round along the way it took.
 */
public class GunlayerRender extends SecurityMobRender<Gunlayer, SecurityMobRenderState.Gunlayer, GunlayerModel>
{
    public GunlayerRender(EntityRendererProvider.Context context)
    {
        // A head unit is never refitted, so it wears no band
        super(context, new GunlayerModel(context.bakeLayer(GunlayerModel.LAYER)), 0.6F, "gunlayer", SecurityMobRenderState.Gunlayer::new, GunlayerRender::extract);
    }

    private static void extract(Gunlayer gunlayer, SecurityMobRenderState.Gunlayer state, float partialTicks)
    {
        state.shoulder = Mth.lerp(partialTicks, gunlayer.shoulderO, gunlayer.shoulder);
        state.lenses = Mth.lerp(partialTicks, gunlayer.lensesO, gunlayer.lenses);
        int club = gunlayer.clubTicks();
        state.club = club > 0 ? 1 - (club - partialTicks) / SecurityBalance.GUNLAYER_CLUB_TICKS : 0;
        var origin = gunlayer.position();
        state.bends.clear();
        for (int n = 0; n < gunlayer.bends(); n++)
        {
            state.bends.add(gunlayer.bend(n).subtract(origin));
            state.bendAxes[n] = gunlayer.bendAxis(n);
            state.bendsPositive[n] = gunlayer.bendFacesPositive(n);
        }
        // The lines are drawn bent here, not straight by the walker's own renderer
        state.aimEnd = state.aimTo;
        state.aimTo = null;
        state.tracerEnd = state.tracerTo;
        state.tracerTo = null;
        state.locked = gunlayer.aimTicks() > SecurityBalance.GUNLAYER_LAY_TICKS - SecurityBalance.GUNLAYER_LOCK_TICKS;
    }

    /** Its lines reach as far as its rounds go. */
    @Override
    protected AABB getBoundingBoxForCulling(Gunlayer gunlayer, float partialTicks)
    {
        return gunlayer.getBoundingBox().inflate(SecurityBalance.GUNLAYER_RANGE + 4);
    }

    @Override
    public void submit(SecurityMobRenderState.Gunlayer state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.aimEnd != null)
        {
            var from = state.muzzle;
            for (var bend : state.bends)
            {
                SecurityBeams.submitAim(poseStack, collector, from, bend, state.locked, state.ageInTicks);
                from = bend;
            }
            SecurityBeams.submitAim(poseStack, collector, from, state.aimEnd, state.locked, state.ageInTicks);
            for (int n = 0; n < state.bends.size(); n++)
            {
                var bend = state.bends.get(n);
                poseStack.pushPose();
                poseStack.translate(bend.x, bend.y, bend.z);
                GlanceRing.submit(poseStack, collector, state.bendAxes[n], state.bendsPositive[n], state.locked, state.ageInTicks);
                poseStack.popPose();
            }
        }
        if (state.tracerEnd != null)
        {
            Vec3 from = state.muzzle;
            for (var bend : state.bends)
            {
                SecurityBeams.submitTracer(poseStack, collector, from, bend, state.tracerFade);
                from = bend;
            }
            SecurityBeams.submitTracer(poseStack, collector, from, state.tracerEnd, state.tracerFade);
        }
    }
}
