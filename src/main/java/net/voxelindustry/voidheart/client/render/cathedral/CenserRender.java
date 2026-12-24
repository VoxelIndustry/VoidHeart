package net.voxelindustry.voidheart.client.render.cathedral;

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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.cathedral.CenserBlock;
import net.voxelindustry.voidheart.common.content.cathedral.CenserSwing;
import net.voxelindustry.voidheart.common.content.cathedral.CenserTile;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A censer on its chain, swung about the anchor's underside by {@link CenserSwing}, worked out from the game time as the server does, so nothing is synced.
 * The chain is vanilla's, a block's length at a time with the last one shortened to meet the censer, and the censer is the anchor block's own opaque model;
 * all are moving blocks, each lit from the cell it passes through. Per censer in view: one censer and at most {@link CenserSwing#MOST_LENGTH} links a frame.
 */
public class CenserRender implements BlockEntityRenderer<CenserTile, CenserRender.State>
{
    private static final int VIEW_DISTANCE = 64;

    public static class State extends BlockEntityRenderState
    {
        public final MovingBlockRenderState censer = new MovingBlockRenderState();
        public final List<MovingBlockRenderState> links = new ArrayList<>();
        public int linkCount;
        public float lastLink;
        public float length;
        public float angle;
        public int stepX;
        public int stepZ;
        public boolean shown;
    }

    public CenserRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(CenserTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        if (!(tile.getLevel() instanceof ClientLevel level))
            return;
        var blockState = tile.getBlockState();
        if (!blockState.hasProperty(CenserBlock.PART))
            return;
        // Only before its first tick: a censer measured with no room to swing waits for its tick to read the world again, not every frame
        if (!tile.measured())
            tile.measure(level, level.getGameTime());
        double length = tile.length();
        if (length <= 0)
            return;

        double time = GameClock.exact(level.getGameTime(), partialTicks);
        var pos = tile.getBlockPos();
        var swings = tile.swings();
        state.length = (float) length;
        state.angle = (float) CenserSwing.angle(tile.seed(), time, length, tile.amplitude());
        state.stepX = swings.getStepX();
        state.stepZ = swings.getStepZ();

        double chain = length - CenserSwing.BOB_HALF;
        state.linkCount = (int) Math.ceil(chain);
        state.lastLink = (float) (chain - (state.linkCount - 1));
        for (int link = 0; link < state.linkCount; link++)
        {
            if (state.links.size() <= link)
                state.links.add(new MovingBlockRenderState());
            fill(state.links.get(link), level, Blocks.IRON_CHAIN.defaultBlockState(), pos, at(tile, state.angle, link + 0.5));
        }
        fill(state.censer, level, blockState.setValue(CenserBlock.PART, CenserBlock.Part.CENSER), pos, at(tile, state.angle, length));
        state.shown = true;
    }

    /** The cell a point on the chain this far from the pivot passes through, for its light. */
    private static BlockPos at(CenserTile tile, double angle, double reach)
    {
        var pos = tile.getBlockPos();
        var swings = tile.swings();
        double along = CenserSwing.along(angle, reach);
        return BlockPos.containing(pos.getX() + 0.5 + swings.getStepX() * along, pos.getY() + CenserSwing.up(angle, reach), pos.getZ() + 0.5 + swings.getStepZ() * along);
    }

    private static void fill(MovingBlockRenderState part, ClientLevel level, BlockState blockState, BlockPos anchor, BlockPos cell)
    {
        part.randomSeedPos = anchor;
        part.blockPos = cell;
        part.blockState = blockState;
        part.biome = level.getBiome(cell);
        part.cardinalLighting = level.cardinalLighting();
        part.lightEngine = level.getLightEngine();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (!state.shown)
            return;
        poseStack.pushPose();
        // Swing about the pivot, the middle of the anchor's underside: a positive angle carries the censer the way the anchor faces
        poseStack.translate(0.5, 0, 0.5);
        if (state.stepX != 0)
            poseStack.rotateDegrees(Axis.ZP, (float) Math.toDegrees(state.angle) * state.stepX);
        if (state.stepZ != 0)
            poseStack.rotateDegrees(Axis.XP, (float) -Math.toDegrees(state.angle) * state.stepZ);

        for (int link = 0; link < state.linkCount; link++)
        {
            poseStack.pushPose();
            boolean last = link == state.linkCount - 1;
            float height = last ? state.lastLink : 1;
            poseStack.translate(-0.5, -link - height, -0.5);
            if (last)
                poseStack.scale(1, height, 1);
            collector.submitMovingBlock(poseStack, state.links.get(link), 0);
            poseStack.popPose();
        }

        // The censer's model is centred in its block
        poseStack.translate(-0.5, -state.length - 0.5, -0.5);
        collector.submitMovingBlock(poseStack, state.censer, 0);
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        // The censer swings far below and beside its anchor
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
