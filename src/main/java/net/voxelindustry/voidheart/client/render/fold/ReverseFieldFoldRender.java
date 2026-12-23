package net.voxelindustry.voidheart.client.render.fold;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.oculus.FoldMiniature;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.energy.fold.ReverseFieldFoldTile;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Draws the place a Reverse Field Fold's memoriam grew in inside its globe, with the far pylons it feeds lit among it. See {@link FoldGlobe}.
 */
public class ReverseFieldFoldRender implements BlockEntityRenderer<ReverseFieldFoldTile, ReverseFieldFoldRender.State>
{
    public static class State extends BlockEntityRenderState
    {
        FoldMiniature.@Nullable Relief relief;
        List<BlockPos> reached = List.of();
        boolean        fed;
        float          time;
    }

    public ReverseFieldFoldRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ReverseFieldFoldTile fold, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(fold, state, partialTicks, cameraPosition, breakProgress);
        long tick = fold.getLevel() == null ? 0 : fold.getLevel().getGameTime();
        state.time = GameClock.looping(tick, partialTicks);
        state.relief = fold.memory().isEmpty() ? null : FoldMiniature.of(fold.relief());
        state.reached = fold.reached();
        state.fed = fold.rate() > 0;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        FoldGlobe.submit(poseStack, collector, state.lightCoords, state.relief, state.reached, state.fed, state.time);
    }
}
