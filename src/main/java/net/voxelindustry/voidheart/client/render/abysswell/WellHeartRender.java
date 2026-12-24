package net.voxelindustry.voidheart.client.render.abysswell;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ForgePreviewRender;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintKind;
import net.voxelindustry.voidheart.common.content.abysswell.WellBalance;
import net.voxelindustry.voidheart.common.content.abysswell.WellContent;
import net.voxelindustry.voidheart.common.content.abysswell.WellGeometry;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartTile;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout;
import net.voxelindustry.voidheart.common.content.abysswell.WellPartBlock;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A formed well's mirror: one quad over its nine panes, just behind its lip, the abyss, the maze and the portal all worked out on it by
 * {@code abyss_well.fsh}. While the well is unfinished and looked into, shows what is missing instead.
 */
public class WellHeartRender implements BlockEntityRenderer<WellHeartTile, WellHeartRender.State>
{
    /** How much of the abyss shows in a still mirror, and how long it takes to come up as a search begins. */
    private static final float STILL_SHOWN = 0.75F;
    private static final float WAKE_TICKS  = 40;
    /** The share of the mirror's fall after which nothing shows behind its shards. */
    private static final float FALL_SHARE  = 0.5F;
    private static final float OPENING_GLOW = 1;
    private static final float STANDING_GLOW = 0.45F;
    private static final int   VIEW_DISTANCE = 96;

    public static class State extends BlockEntityRenderState
    {
        Direction facing = Direction.NORTH;
        @Nullable RenderType mirror;
        float open;
        float shown;
        float glow;
        final List<HintDraw> hints = new ArrayList<>();
    }

    public WellHeartRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WellHeartTile well, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(well, state, partialTicks, cameraPosition, breakProgress);
        state.facing = well.facing();
        state.hints.clear();
        if (well.isPreviewActive())
            collectHints(well, state.hints);
        state.mirror = well.isFormed() ? WellMirrors.of(well) : null;
        if (state.mirror == null)
            return;

        var search = well.search();
        float age = search.age() + partialTicks;
        state.open = switch (search.phase())
        {
            case OPEN -> ease(age / WellBalance.OPENING_TICKS);
            case CLOSING -> 1 - ease(age / WellBalance.CLOSING_TICKS);
            default -> 0;
        };
        state.shown = switch (search.phase())
        {
            case STILL -> Mth.clamp(age / WAKE_TICKS, 0, 1) * STILL_SHOWN;
            case SEARCHING -> Mth.lerp(Mth.clamp(age / WAKE_TICKS, 0, 1), STILL_SHOWN, 1);
            case FOUND -> 1;
            case COLLAPSING -> Mth.clamp(1 - age / (WellBalance.COLLAPSE_TICKS * FALL_SHARE), 0, 1);
            case DARK, OPEN, CLOSING -> 0;
        };
        float settled = search.phase() == Phase.OPEN ? Mth.clamp((age - WellBalance.OPENING_TICKS) / WellBalance.OPENING_TICKS, 0, 1) : 0;
        state.glow = Mth.lerp(settled, OPENING_GLOW, STANDING_GLOW);
    }

    private static float ease(float share)
    {
        float t = Mth.clamp(share, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void collectHints(WellHeartTile well, List<HintDraw> hints)
    {
        var level = well.getLevel();
        for (var part : WellLayout.parts())
        {
            var offset = part.offset(well.facing());
            var present = level.getBlockState(well.getBlockPos().offset(offset));
            if (present.getBlock() instanceof WellPartBlock block && block.kind() == part.kind())
                continue;
            hints.add(new HintDraw(offset, WellContent.block(part.kind()).defaultBlockState(), present.canBeReplaced() ? HintKind.MISSING : HintKind.CONFLICT, true, null, 0));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        ForgePreviewRender.submitHints(state.hints, poseStack, collector, camera);
        if (state.mirror == null)
            return;
        float half = (WellGeometry.SIDE / 2F - WellGeometry.RIM) / 16F;
        float front = (WellGeometry.SIDE / 2F - WellGeometry.MIRROR) / 16F;
        poseStack.pushPose();
        poseStack.translate(0.5F + state.facing.getStepX() * front, 0.5F, 0.5F + state.facing.getStepZ() * front);
        WellMirrors.submit(poseStack, collector, state.mirror, state.facing, half, half, state.open, state.shown, state.glow);
        poseStack.popPose();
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
