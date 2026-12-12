package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.window.TideWindowTile;
import org.jspecify.annotations.Nullable;

/**
 * A tide-glass pane's broad faces drawn as the tide's starry dark ({@link TideRender#TIDE}), held to the screen so the pane reads as a window onto the
 * void. They lie a hair proud of the pane's own model, which keeps its edges and stands in for the dark past this renderer's reach. Each pane draws its
 * run along each axis it spans, two faces each, so at most four quads.
 */
public class TideWindowRender implements BlockEntityRenderer<TideWindowTile, TideWindowRender.State>
{
    private static final float LIFT  = 1 / 256F;
    private static final float NEAR  = 7 / 16F;
    private static final float FAR   = 9 / 16F;

    public static class State extends BlockEntityRenderState
    {
        boolean north, east, south, west;
    }

    public TideWindowRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(TideWindowTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var block = tile.getBlockState();
        state.north = block.getValue(IronBarsBlock.NORTH);
        state.east = block.getValue(IronBarsBlock.EAST);
        state.south = block.getValue(IronBarsBlock.SOUTH);
        state.west = block.getValue(IronBarsBlock.WEST);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        boolean alone = !(state.north || state.east || state.south || state.west);
        boolean alongX = alone || state.east || state.west;
        boolean alongZ = alone || state.north || state.south;
        collector.submitCustomGeometry(poseStack, TideRender.TIDE, (pose, buffer) ->
        {
            if (alongX)
            {
                float from = state.west ? 0 : NEAR, to = state.east ? 1 : FAR;
                face(pose, buffer, from, NEAR - LIFT, to, NEAR - LIFT);
                face(pose, buffer, from, FAR + LIFT, to, FAR + LIFT);
            }
            if (alongZ)
            {
                float from = state.north ? 0 : NEAR, to = state.south ? 1 : FAR;
                face(pose, buffer, NEAR - LIFT, from, NEAR - LIFT, to);
                face(pose, buffer, FAR + LIFT, from, FAR + LIFT, to);
            }
        });
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float x0, float z0, float x1, float z1)
    {
        buffer.addVertex(pose, x0, 0, z0);
        buffer.addVertex(pose, x1, 0, z1);
        buffer.addVertex(pose, x1, 1, z1);
        buffer.addVertex(pose, x0, 1, z0);
    }
}
