package net.voxelindustry.voidheart.client.render.cathedral;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.cathedral.LightShaft;
import net.voxelindustry.voidheart.common.content.cathedral.LightShaftTile;
import org.jspecify.annotations.Nullable;

/**
 * The light through a broken lancet: a slanting prism of faint additive light from the hole in the pane down to a brighter patch on the floor, where
 * {@link LightShaft} puts it at this moment. GLOW writes no depth and adds, so the prism's faces overlap in any order without flicker, and the patch lies a
 * hair over the floor so it never fights it. Per shaft in view: five quads a frame.
 */
public class LightShaftRender implements BlockEntityRenderer<LightShaftTile, LightShaftRender.State>
{
    private static final int COLOR = 0xFFF0C8;
    /** The prism's sides, at the window and where they meet the floor. */
    private static final int TOP_ALPHA = 34;
    private static final int BOTTOM_ALPHA = 22;
    private static final int PATCH_ALPHA = 46;
    /** Over the floor, so the patch never z-fights it. */
    private static final float PATCH_LIFT = 0.02F;
    /** Half the hole in the pane the light comes through. */
    private static final float HOLE_HALF = 0.35F;
    private static final int VIEW_DISTANCE = 64;

    public static class State extends BlockEntityRenderState
    {
        public boolean shown;
        public float distance;
        public float floor;
        public int stepX;
        public int stepZ;
    }

    public LightShaftRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(LightShaftTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        if (!(tile.getLevel() instanceof ClientLevel level))
            return;
        double distance = tile.distance(level, GameClock.exact(level.getGameTime(), partialTicks));
        if (Double.isNaN(distance))
            return;
        var facing = tile.facing();
        state.distance = (float) distance;
        state.floor = (float) (tile.floor(level, level.getGameTime()) - tile.getBlockPos().getY());
        state.stepX = facing.getStepX();
        state.stepZ = facing.getStepZ();
        state.shown = true;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            // Local frame: along runs into the room from the wall's inner face, across along the wall
            float near = state.distance - (float) LightShaft.HALF_DEPTH, far = state.distance + (float) LightShaft.HALF_DEPTH;
            float width = (float) LightShaft.HALF_WIDTH;
            float floor = state.floor + PATCH_LIFT;
            float[][] hole = { { 0, -HOLE_HALF, 0.5F - HOLE_HALF }, { 0, HOLE_HALF, 0.5F - HOLE_HALF }, { 0, HOLE_HALF, 0.5F + HOLE_HALF }, { 0, -HOLE_HALF, 0.5F + HOLE_HALF } };
            // The patch's corners matching the hole's: light falling through the hole's low edge lands nearer the wall than through its high edge
            float[][] patch = { { near, -width, floor }, { near, width, floor }, { far, width, floor }, { far, -width, floor } };
            for (int side = 0; side < 4; side++)
            {
                int next = (side + 1) % 4;
                vertex(state, pose, buffer, hole[side], TOP_ALPHA);
                vertex(state, pose, buffer, hole[next], TOP_ALPHA);
                vertex(state, pose, buffer, patch[next], BOTTOM_ALPHA);
                vertex(state, pose, buffer, patch[side], BOTTOM_ALPHA);
            }
            for (int corner = 0; corner < 4; corner++)
                vertex(state, pose, buffer, patch[corner], PATCH_ALPHA);
        });
    }

    /** A point given as along, across and height in the shaft's frame, its height from the window block's bottom. */
    private static void vertex(State state, PoseStack.Pose pose, VertexConsumer buffer, float[] point, int alpha)
    {
        float along = point[0] + 0.5F, across = point[1], height = point[2];
        float x = 0.5F + state.stepX * along + state.stepZ * across;
        float z = 0.5F + state.stepZ * along - state.stepX * across;
        buffer.addVertex(pose, x, height, z).setColor(ARGB.color(alpha, ARGB.red(COLOR), ARGB.green(COLOR), ARGB.blue(COLOR)));
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
