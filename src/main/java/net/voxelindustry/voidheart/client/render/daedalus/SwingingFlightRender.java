package net.voxelindustry.voidheart.client.render.daedalus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.SwingingFlightTile;
import net.voxelindustry.voidheart.common.world.daedalus.FlightCycle;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A stairwell's flight swinging on its turntable: while the server holds its blocks up, each is drawn as a moving block, the whole turned about the
 * well's middle by how far round the swing has come since this client saw it start, eased in and out. Each block is lit from the cell it passes
 * through. Opaque block models, so they write depth and sort like any block. Per swinging flight in view: one moving block per block of the flight,
 * at most two dozen and a score, and only for the two seconds of a swing.
 */
public class SwingingFlightRender implements BlockEntityRenderer<SwingingFlightTile, SwingingFlightRender.State>
{
    private static final int VIEW_DISTANCE = 96;

    public static class State extends BlockEntityRenderState
    {
        public final List<MovingBlockRenderState> blocks = new ArrayList<>();
        /** Each block's lowest corner, from the well's middle at the turntable's height. */
        public final List<float[]> offsets = new ArrayList<>();
        public int count;
        public float middleX;
        public float middleZ;
        /** How far round it has swung, in degrees clockwise seen from above. */
        public float clockwise;
        public boolean shown;
    }

    public SwingingFlightRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(SwingingFlightTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        if (!(tile.getLevel() instanceof ClientLevel level) || !tile.hasFlight() || !tile.isSwinging() || tile.pieces().isEmpty())
            return;

        var flight = tile.flight();
        var pos = tile.getBlockPos();
        float progress = tile.seenAt() == Long.MIN_VALUE ? 1 : (float) ((level.getGameTime() - tile.seenAt() + partialTicks) / FlightCycle.SWING_TICKS);
        float turn = 90 * FlightCycle.swung(progress);
        state.clockwise = flight.turnsClockwise(tile.swingFrom()) ? turn : -turn;
        state.middleX = (float) (flight.centreX() - pos.getX());
        state.middleZ = (float) (flight.centreZ() - pos.getZ());

        double radians = Math.toRadians(state.clockwise);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        var pieces = tile.pieces();
        state.count = pieces.size();
        for (int index = 0; index < pieces.size(); index++)
        {
            if (state.blocks.size() <= index)
            {
                state.blocks.add(new MovingBlockRenderState());
                state.offsets.add(new float[3]);
            }
            var piece = pieces.get(index);
            int x = flight.x(tile.swingFrom(), piece.along(), piece.across());
            int y = flight.floorY() + piece.up();
            int z = flight.z(tile.swingFrom(), piece.along(), piece.across());
            var offset = state.offsets.get(index);
            offset[0] = (float) (x - flight.centreX());
            offset[1] = y - pos.getY();
            offset[2] = (float) (z - flight.centreZ());

            // Clockwise seen from above carries north to east: (dx, dz) turns toward (-dz, dx)
            double dx = offset[0] + 0.5;
            double dz = offset[2] + 0.5;
            var cell = BlockPos.containing(flight.centreX() + dx * cos - dz * sin, y + 0.5, flight.centreZ() + dx * sin + dz * cos);
            var part = state.blocks.get(index);
            part.randomSeedPos = new BlockPos(x, y, z);
            part.blockPos = cell;
            part.blockState = piece.state();
            part.biome = level.getBiome(cell);
            part.cardinalLighting = level.cardinalLighting();
            part.lightEngine = level.getLightEngine();
        }
        state.shown = true;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        poseStack.pushPose();
        poseStack.translate(state.middleX, 0, state.middleZ);
        // A positive turn about +Y is counter-clockwise seen from above
        poseStack.rotateDegrees(Axis.YP, -state.clockwise);
        for (int index = 0; index < state.count; index++)
        {
            var offset = state.offsets.get(index);
            poseStack.pushPose();
            poseStack.translate(offset[0], offset[1], offset[2]);
            collector.submitMovingBlock(poseStack, state.blocks.get(index), 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        // The flight spans the well far beyond its turntable
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
