package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintKind;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryGeometry;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryPartBlock;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws a nursery's seed or star in its mouth, see {@link StarMouthRender}, the essence running to it under the glass, see {@link FeedingThreadRender}, and its
 * beam, light and flares over it, see {@link NurseryFxRender}. Also shows what an unfinished one lacks once its lance has been used and what stands where its
 * mouth would open.
 */
public class KindlingLanceRender implements BlockEntityRenderer<KindlingLanceTile, KindlingLanceRender.State>
{
    public static class State extends BlockEntityRenderState
    {
        final List<HintDraw> hints = new ArrayList<>();
        @Nullable MouthView mouth;
        /** A shader pack may not draw what lies under the glass, and is left the mouth's own texture. */
        boolean plain;
    }

    private static final int   VIEW_DISTANCE = 96;

    /** What is shown at each lance, let go with it. */
    private final Map<KindlingLanceTile, StarMouthRender.Shown> shown = new WeakHashMap<>();

    public KindlingLanceRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(KindlingLanceTile lance, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(lance, state, partialTicks, cameraPosition, breakProgress);
        state.hints.clear();
        if (lance.isPreviewActive())
            collectHints(lance, state.hints);

        var look = lance.look();
        state.mouth = null;
        if (!lance.isFormed())
        {
            shown.remove(lance);
            return;
        }
        double time = GameClock.exact(lance.getLevel().getGameTime(), partialTicks);
        var seen = shown.computeIfAbsent(lance, tile -> new StarMouthRender.Shown());
        seen.follow(look, lance.isBeaming(), lance::pouring, lance::pouringWidth, time);
        var glass = Vec3.atBottomCenterOf(lance.getBlockPos()).add(0, NurseryGeometry.SURFACE / 16.0 - NurseryLayout.HEIGHT, 0);
        float flareAge = lance.flaredAt() == Long.MIN_VALUE ? -1 : Math.max(0, (float) (time - lance.flaredAt()));
        state.mouth = new MouthView(seen, look, lance.starOwner(), time, cameraPosition.subtract(glass), flareAge, (int) lance.flaredAt());
        state.plain = IrisCompat.shaderPackInUse();
    }

    private static void collectHints(KindlingLanceTile lance, List<HintDraw> hints)
    {
        var level = lance.getLevel();
        for (var placed : NurseryLayout.parts())
        {
            var present = level.getBlockState(lance.getBlockPos().offset(placed.offset()));
            if (present.getBlock() instanceof NurseryPartBlock block && block.kind() == placed.part().kind())
                continue;
            hints.add(new HintDraw(placed.offset(), NurseryContent.block(placed.part().kind()).defaultBlockState(),
                    present.canBeReplaced() ? HintKind.MISSING : HintKind.CONFLICT, true, null, 0));
        }
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
        {
            var offset = NurseryLayout.mouth(spot);
            if (!KindlingLanceTile.isMouthClear(level.getBlockState(lance.getBlockPos().offset(offset))))
                hints.add(new HintDraw(offset, NurseryContent.NURSERY_MOUTH.defaultBlockState(), HintKind.CONFLICT, true, null, 0));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        ForgePreviewRender.submitHints(state.hints, poseStack, collector, camera);
        if (state.mouth == null)
            return;
        poseStack.pushPose();
        poseStack.translate(0.5F, NurseryGeometry.SURFACE / 16F - NurseryLayout.HEIGHT, 0.5F);
        if (!state.plain)
            state.mouth.under(poseStack, collector, false);
        state.mouth.over(poseStack, collector);
        poseStack.popPose();
    }

    @Override
    public int getViewDistance()
    {
        return VIEW_DISTANCE;
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }
}
