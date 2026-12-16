package net.voxelindustry.voidheart.client.render.coalescence;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.coalescence.BoundlessVesselBlock;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescingPlinthTile;
import org.jspecify.annotations.Nullable;

/**
 * An empty Boundless Vessel rising out of a Coalescing Plinth's iris before it stands on top. It is the vessel's own model submitted as a moving block,
 * lit from the cell over the plinth. Below the plinth's top it is hidden by the plinth's opaque faces through the depth test, so it seems to come up out of
 * the iris with nothing cut. It stops drawing as soon as the real vessel stands on top, so the two never share a place. Per plinth rising: one block model
 * a frame, and nothing otherwise.
 */
public class CoalescingPlinthRender implements BlockEntityRenderer<CoalescingPlinthTile, CoalescingPlinthRender.State>
{
    /** How far under its resting place the vessel starts, in blocks: a little more than its height, so none of it shows at first. */
    private static final float START_DEPTH   = 14 / 16F;
    private static final int   VIEW_DISTANCE = 48;

    public static class State extends BlockEntityRenderState
    {
        public final MovingBlockRenderState vessel = new MovingBlockRenderState();
        public float rise;
        public boolean shown;
    }

    public CoalescingPlinthRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(CoalescingPlinthTile tile, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        if (!(tile.getLevel() instanceof ClientLevel level))
            return;
        var share = tile.riseShare(partialTicks);
        var top = tile.getBlockPos().above();
        if (share < 0 || level.getBlockState(top).getBlock() instanceof BoundlessVesselBlock)
            return;

        // Eased out: it comes up quickly and settles onto the top
        float eased = 1 - (1 - share) * (1 - share);
        state.rise = 1 - START_DEPTH * (1 - eased);
        var vessel = state.vessel;
        vessel.randomSeedPos = top;
        vessel.blockPos = top;
        vessel.blockState = CoalescenceContent.BOUNDLESS_VESSEL.defaultBlockState();
        vessel.biome = level.getBiome(top);
        vessel.cardinalLighting = level.cardinalLighting();
        vessel.lightEngine = level.getLightEngine();
        state.shown = true;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        poseStack.pushPose();
        poseStack.translate(0, state.rise, 0);
        collector.submitMovingBlock(poseStack, state.vessel, 0);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        // The vessel rises above the plinth's own box
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
