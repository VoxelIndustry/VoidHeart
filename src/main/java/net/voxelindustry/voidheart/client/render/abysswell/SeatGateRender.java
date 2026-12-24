package net.voxelindustry.voidheart.client.render.abysswell;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.palatine.quickening.SeatGate;

/** A sealed door's leaves parted for a warp shard: a slit as tall as they are, drawn as the thresholds' own gates are. */
public class SeatGateRender extends EntityRenderer<SeatGate, PalatineGateRender.State>
{
    private static final float LEAST = 0.01F;

    public SeatGateRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public PalatineGateRender.State createRenderState()
    {
        return new PalatineGateRender.State();
    }

    @Override
    public void extractRenderState(SeatGate gate, PalatineGateRender.State state, float partialTicks)
    {
        super.extractRenderState(gate, state, partialTicks);
        state.face = gate.face();
        float parted = gate.parted(partialTicks);
        state.parted = parted * parted * (3 - 2 * parted);
    }

    @Override
    protected AABB getBoundingBoxForCulling(SeatGate gate, float partialTicks)
    {
        return super.getBoundingBoxForCulling(gate, partialTicks).inflate(SeatGate.WIDTH, 0, SeatGate.WIDTH).expandTowards(0, SeatGate.HEIGHT, 0);
    }

    @Override
    public void submit(PalatineGateRender.State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        float half = state.parted * SeatGate.WIDTH / 2;
        if (half >= LEAST)
            PalatineGateRender.slit(poseStack, collector, state.face, half, SeatGate.HEIGHT / 2F);
    }
}
