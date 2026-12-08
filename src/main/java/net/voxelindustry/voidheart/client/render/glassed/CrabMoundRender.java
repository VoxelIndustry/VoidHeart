package net.voxelindustry.voidheart.client.render.glassed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.SolidQuads;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundBlock;
import net.voxelindustry.voidheart.common.content.glassed.CrabMoundTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The claw tips showing out of a crab's mound, which the block model can't move: they rise a pixel in a twitch now and then, and shake a pixel at a
 * time while the crab wakes, rising as it comes up.
 * <p>
 * Render type: {@code entityCutout}, world lit and depth writing like the mound around them. Each claw is a box standing in the mound, its foot hidden
 * in the mound's model, its bottom face left out. Per mound and frame: 10 quads, nothing cached.
 */
public class CrabMoundRender implements BlockEntityRenderer<CrabMoundTile, CrabMoundRender.State>
{
    private static final RenderType TYPE = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/block/crab_mound_claw.png"));
    private static final float PIXEL = 1 / 16F;

    /** Per size: the claw's width and its top over the ground, two pixels clear of the mound, in pixels, and the two claws' places from the middle. */
    private static final int[] CLAW_WIDTH = { 2, 2, 3 };
    private static final int[] CLAW_HEIGHT = { 4, 5, 6 };
    private static final int[][] CLAW_PLACES = {
            { -3, -1, 2, 1 },
            { -4, -1, 3, 1 },
            { -6, -2, 4, 1 },
    };
    private static final int TWITCH_RISE = 1;
    /** How far the claws rise over the waking shake, which then ends in the burst. */
    private static final int WAKE_RISE = 3;
    private static final int SHAKE = 1;

    public static class State extends BlockEntityRenderState
    {
        public int size;
        public int rise;
        public int shakeX;
        public int shakeZ;
    }

    public CrabMoundRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(CrabMoundTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var blockState = tile.getBlockState();
        state.size = blockState.hasProperty(CrabMoundBlock.SIZE) ? blockState.getValue(CrabMoundBlock.SIZE) : 0;
        state.rise = 0;
        state.shakeX = 0;
        state.shakeZ = 0;
        var level = tile.getLevel();
        if (level == null)
            return;

        long time = level.getGameTime();
        float waking = tile.wakingFor(time, partialTicks);
        if (waking >= 0)
        {
            state.rise = Math.min(WAKE_RISE, (int) (waking * WAKE_RISE / CrabMoundTile.WAKE_TICKS) + 1);
            // A new shake each tick, in whole pixels
            long shake = (time * 0x9E3779B97F4A7C15L) >>> 40;
            state.shakeX = (int) (shake % 3) - SHAKE;
            state.shakeZ = (int) ((shake >> 4) % 3) - SHAKE;
        }
        else if (CrabMoundTile.isTwitching(tile.getBlockPos(), time))
            state.rise = TWITCH_RISE;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0.5F + state.shakeX * PIXEL, 0, 0.5F + state.shakeZ * PIXEL);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> claws(pose, buffer, state));
        poseStack.popPose();
    }

    private static void claws(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        int width = CLAW_WIDTH[state.size];
        float top = (CLAW_HEIGHT[state.size] + state.rise) * PIXEL;
        int[] places = CLAW_PLACES[state.size];
        for (int claw = 0; claw < 2; claw++)
        {
            float x0 = places[claw * 2] * PIXEL, z0 = places[claw * 2 + 1] * PIXEL;
            box(pose, buffer, state.lightCoords, x0, z0, x0 + width * PIXEL, z0 + width * PIXEL, top);
        }
    }

    /** A claw from the ground up, its texture taken pixel for pixel from the bottom left of the sheet. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, int light, float x0, float z0, float x1, float z1, float y1)
    {
        float y0 = 0;
        float uw = x1 - x0, vh = y1;
        float vTop = 1 - vh;
        SolidQuads.quad(pose, buffer, light, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 0, uw, uw, 0, 1, 0);
        SolidQuads.quad(pose, buffer, light, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0, vTop, uw, 1, 0, 0, -1);
        SolidQuads.quad(pose, buffer, light, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0, vTop, uw, 1, 0, 0, 1);
        SolidQuads.quad(pose, buffer, light, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, 0, vTop, uw, 1, -1, 0, 0);
        SolidQuads.quad(pose, buffer, light, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 0, vTop, uw, 1, 1, 0, 0);
    }
}
