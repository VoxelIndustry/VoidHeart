package net.voxelindustry.voidheart.client.render.foundry;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.foundry.DropPressBlock;
import net.voxelindustry.voidheart.common.content.foundry.DropPressTile;
import net.voxelindustry.voidheart.common.content.foundry.PressCycle;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A drop press's hammer and the ram it hangs from, moved down from the housing by {@link PressCycle}, worked out from the game time as the server does,
 * so nothing is synced. Both are the press block's own opaque models submitted as moving blocks, each lit from the cell it passes through. The ram is a
 * stack of whole-block rods from the housing down to the hammer, the lowest sunk inside the hammer's wider body. Per press in view: one hammer and at most
 * {@link DropPressTile#MOST_TRAVEL} + 1 rods a frame.
 */
public class DropPressRender implements BlockEntityRenderer<DropPressTile, DropPressRender.State>
{
    /** The hammer model's height, in blocks, from the bottom of its cell: the ram only needs to reach its top. */
    private static final double HAMMER_HEIGHT = 14 / 16D;
    private static final int VIEW_DISTANCE = 64;

    public static class State extends BlockEntityRenderState
    {
        public final MovingBlockRenderState hammer = new MovingBlockRenderState();
        public final List<MovingBlockRenderState> rods = new ArrayList<>();
        public int rodCount;
        public float drop;
        public boolean shown;
    }

    public DropPressRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(DropPressTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        state.shown = false;
        if (!(tile.getLevel() instanceof ClientLevel level))
            return;
        var pos = tile.getBlockPos();
        var blockState = tile.getBlockState();
        if (!blockState.hasProperty(DropPressBlock.PART))
            return;

        state.drop = (float) PressCycle.drop(tile.seed(), GameClock.exact(level.getGameTime(), partialTicks), tile.travel());
        double hammerBottom = -1 - state.drop;
        fill(state.hammer, level, blockState.setValue(DropPressBlock.PART, DropPressBlock.Part.HAMMER), pos, hammerBottom);

        // Rods hang from the housing's underside, each a block long, until one reaches into the hammer
        double hammerTop = hammerBottom + HAMMER_HEIGHT;
        state.rodCount = 0;
        for (int rod = 0; -rod > hammerTop; rod++)
        {
            if (state.rods.size() <= rod)
                state.rods.add(new MovingBlockRenderState());
            fill(state.rods.get(rod), level, blockState.setValue(DropPressBlock.PART, DropPressBlock.Part.RAM), pos, -1 - rod);
            state.rodCount++;
        }
        state.shown = true;
    }

    private static void fill(MovingBlockRenderState part, ClientLevel level, net.minecraft.world.level.block.state.BlockState blockState, BlockPos housing,
            double below)
    {
        var cell = BlockPos.containing(housing.getX(), housing.getY() + below + 0.5, housing.getZ());
        part.randomSeedPos = housing;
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
        poseStack.translate(0, -1 - state.drop, 0);
        collector.submitMovingBlock(poseStack, state.hammer, 0);
        poseStack.popPose();

        for (int rod = 0; rod < state.rodCount; rod++)
        {
            poseStack.pushPose();
            poseStack.translate(0, -1 - rod, 0);
            collector.submitMovingBlock(poseStack, state.rods.get(rod), 0);
            poseStack.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        // The hammer falls well below the housing's own box
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }
}
