package net.voxelindustry.voidheart.client.render.conquest.daylight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestFrameBlock;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** The daylight set in a Conquest Core, round its sockets. All else of its portal is drawn with the terrain. */
public class CoreLightRender implements BlockEntityRenderer<ConquestCoreTile, CoreLightRender.State>
{
    private static final Map<Direction, Seam> SEAMS = new EnumMap<>(Direction.class);
    private static final Matrix4fc MIDDLE = new Matrix4f().translation(0.5F, 0.5F, 0.5F);

    public static class State extends BlockEntityRenderState
    {
        Direction inward = Direction.UP;
        float     held, time;
        double    away;
    }

    public CoreLightRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(ConquestCoreTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        if (level == null)
            return;
        state.inward = tile.getBlockState().getValueOrElse(ConquestFrameBlock.INWARD, Direction.UP);
        state.held = SeamLight.shown(tile, tile.daylight(), GameClock.exact(level.getGameTime(), partialTicks));
        state.time = GameClock.looping(level.getGameTime(), partialTicks);
        state.away = Vec3.atCenterOf(tile.getBlockPos()).distanceTo(cameraPosition);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        SeamLight.submit(poseStack, collector, SEAMS.computeIfAbsent(state.inward, Seam::core), MIDDLE, Betterment.CORE, state.held, state.time, state.away);
    }
}
