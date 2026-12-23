package net.voxelindustry.voidheart.client.render.palatine.wreck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.palatine.SoftGlow;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionSpike;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.render.palatine.wreck.WreckShape.Material.*;

/** Draws a disruption spike: end over end as it flies, then stood in the floor with a ring turning round its violet head, which gutters as it runs out. */
public class DisruptionSpikeRender extends EntityRenderer<DisruptionSpike, DisruptionSpikeRender.State>
{
    private static final RenderType MACHINE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/kernacian_mess.png"));
    private static final int        VIOLET  = 0x7A2BF0, PALE = 0xA46BFF;
    private static final float      HEAD = 0.82F, TUMBLE = 0.7F, TURN = 0.11F;
    private static final float[]    HALO = { 0, 0.14F, 0.4F, 0.95F }, HALO_LIT = { 0.55F, 0.32F, 0.1F, 0 };

    private static final WreckShape SPIKE = WreckShape.of(shape ->
    {
        shape.drum(STEEL, STEEL, 6, -0.15F, 0.3F, 0.02F, 0.07F);
        shape.drum(IRON, IRON, 6, 0.3F, 0.62F, 0.07F, 0.055F);
        shape.drum(BRASS, BRASS, 6, 0.3F, 0.36F, 0.12F, 0.12F);
        shape.drum(BRASS, BRASS, 6, 0.6F, 0.67F, 0.1F, 0.08F);
        for (int side = -1; side <= 1; side += 2)
            shape.box(BRASS, Math.min(side * 0.1F, side * 0.14F), 0.64F, -0.025F, Math.max(side * 0.1F, side * 0.14F), 0.96F, 0.025F);
    });
    private static final WreckShape RING = WreckShape.of(shape -> shape.ring(BRASS, 10, 0.2F, 0.25F, 0.025F));

    public static class State extends EntityRenderState
    {
        boolean planted;
        float   lit;
    }

    public DisruptionSpikeRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(DisruptionSpike spike, State state, float partialTicks)
    {
        super.extractRenderState(spike, state, partialTicks);
        state.planted = spike.isPlanted();
        float left = DisruptionSpike.STANDS_TICKS - spike.stood(partialTicks);
        state.lit = Mth.clamp(left / DisruptionSpike.FADE_TICKS, 0, 1);
        if (state.lit < 1)
            state.lit *= 0.7F + 0.3F * Mth.sin(state.ageInTicks * 1.3F);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        int light = state.lightCoords;
        poseStack.pushPose();
        if (!state.planted)
        {
            poseStack.rotate(Axis.ZP.rotation(state.ageInTicks * TUMBLE));
            poseStack.translate(0, -0.4F, 0);
        }
        collector.submitCustomGeometry(poseStack, MACHINE, (pose, buffer) -> SPIKE.draw(pose, buffer, light));
        poseStack.translate(0, HEAD, 0);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotation(state.ageInTicks * TURN * (state.planted ? 1 : 3)));
        poseStack.rotate(Axis.XP.rotation(0.5F));
        collector.submitCustomGeometry(poseStack, MACHINE, (pose, buffer) -> RING.draw(pose, buffer, light));
        int core = Math.round(255 * state.lit) << 24 | PALE;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> DisruptionPylonRender.cube(pose, buffer, 0.07F, core));
        poseStack.popPose();
        poseStack.popPose();
        if (state.planted)
        {
            double x = state.x - camera.pos.x, y = state.y - camera.pos.y, z = state.z - camera.pos.z;
            poseStack.pushPose();
            poseStack.translate(-x, -y, -z);
            float strength = state.lit * DisruptionPylonRender.beat(state.ageInTicks);
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW,
                    (pose, buffer) -> SoftGlow.draw(pose, buffer, x, y + HEAD, z, HALO, DisruptionPylonRender.scaled(HALO_LIT, strength), VIOLET));
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
