package net.voxelindustry.voidheart.client.render.invasion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.common.invasion.Breach;
import net.voxelindustry.voidheart.common.invasion.BreachClosing;
import net.voxelindustry.voidheart.common.invasion.BreachCoreTile;
import net.voxelindustry.voidheart.common.invasion.BreachGrowth;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A breach's tear: one upright quad over the lens, which {@code breach_tear.fsh} cuts to its ragged shape and fills with the void rim, the lips
 * and the gullet traced behind it. Opaque and writing depth like a solid surface, never culled, so both its faces show the gullet. One quad a breach,
 * nothing cached.
 */
public class BreachTearRender implements BlockEntityRenderer<BreachCoreTile, BreachTearRender.State>
{
    private static final Identifier WALL_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/vile_flesh_0.png");

    private static final RenderPipeline PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_NO_LIGHTMAP_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/breach_tear"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/breach_tear"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/breach_tear"))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build());

    private static final RenderType TEAR = RenderType.create(MODID + "_breach_tear",
            RenderSetup.builder(PIPELINE).withTexture("Sampler0", WALL_TEXTURE).createRenderSetup());

    /** How long the tear takes to open once formed, in ticks. */
    private static final float OPEN_TICKS = 60;
    /** How long it twitches after a gorger bursts at it, in ticks. */
    private static final float FED_TICKS = 24;
    /** Room round the lens for its ragged, breathing edge, as a share of its width and in blocks. */
    private static final float MARGIN_SHARE = 0.08F;
    private static final float MARGIN = 0.3F;
    /** Its size goes to the shader in 64ths of a block. */
    private static final int SIZE_UNITS = 64;
    private static final int VIEW_DISTANCE = 160;

    public static class State extends BlockEntityRenderState
    {
        float width;
        float height;
        float open;
        float fed;
        float grown;
        float yaw;
        long  seed;
    }

    public BreachTearRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BreachCoreTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        float ribs = tile.ribsStanding();
        state.width = BreachGrowth.tearWidth(ribs);
        state.height = BreachGrowth.tearHeight(ribs);
        state.grown = BreachGrowth.grown(ribs);
        state.yaw = Breach.yawOf(tile.node());
        state.seed = Breach.seedOf(tile.node());

        long now = tile.getLevel() == null ? 0 : tile.getLevel().getGameTime();
        // Narrowing as the suture is paid, then drawing shut
        float closing = tile.closingSince() < 0 ? 0 : Mth.clamp((now - tile.closingSince() + partialTicks) / InvasionBalance.SUTURE_CLOSE_TICKS, 0, 1);
        state.width = Math.max(0.05F, state.width * BreachClosing.narrowing(tile.sutured(), closing));
        state.height = Math.max(0.05F, state.height * (1 - closing * closing));
        state.open = tile.openedAt() == Long.MIN_VALUE ? 1 : Mth.clamp((now - tile.openedAt() + partialTicks) / OPEN_TICKS, 0.05F, 1);
        state.open = state.open * state.open * (3 - 2 * state.open);
        float sinceFed = now - tile.lastFed() + partialTicks;
        state.fed = tile.lastFed() == Long.MIN_VALUE || sinceFed < 0 || sinceFed > FED_TICKS ? 0 : 1 - sinceFed / FED_TICKS;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        float yaw = (float) Math.toRadians(state.yaw);
        // Facing as the breach's yaw turns +z, and rightward across it as someone facing it sees it, the way the shader measures it
        float normalX = -Mth.sin(yaw), normalZ = Mth.cos(yaw);
        float rightX = normalZ, rightZ = -normalX;
        float half = state.width * 0.5F * (1 + MARGIN_SHARE) + MARGIN;
        float height = state.height;
        int color = ARGB.colorFromFloat(1, state.open, state.fed, state.grown);
        int seedU = (int) (state.seed & 0x7FFF), seedV = (int) (state.seed >>> 15 & 0x7FFF);
        int size = Math.round(state.width * SIZE_UNITS) | Math.round(height * SIZE_UNITS) << 16;

        poseStack.pushPose();
        poseStack.translate(0.5F, InvasionBalance.TEAR_LIFT, 0.5F);
        collector.submitCustomGeometry(poseStack, TEAR, (pose, buffer) ->
        {
            for (int corner = 0; corner < 4; corner++)
            {
                float u = (corner == 1 || corner == 2) ? half : -half;
                float v = corner >= 2 ? height : 0;
                buffer.addVertex(pose, rightX * u, v, rightZ * u)
                        .setColor(color)
                        .setUv(u, v)
                        .setUv1(seedU, seedV)
                        .setLight(size)
                        .setNormal(pose, normalX, 0, normalZ);
            }
        });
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
