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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.SolidQuads;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.glassed.SandfallCycle;
import net.voxelindustry.voidheart.common.content.glassed.SandfallSourceTile;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A sandfall as two crossed sheets of a scrolling sand texture, two blocks across, hanging from the crack to where it lands. Its leading edge falls at
 * the sand's speed, and once the pour stops its top lets go and the tail falls away.
 * <p>
 * Render type: {@code entityTranslucentCull}, world lit, so each sheet is drawn once per side, every face with its normal up: falling sand takes no face
 * shading. {@code entityTranslucent} lights per face and turns the normal of a face seen from behind, which shaded one side of each sheet like a block's
 * underside. The texture's core is opaque and only its ragged edges are half alpha, so the two sheets crossing at the middle hide little of each other
 * whichever is drawn first. Each sheet is cut at every block, to take that block's light, and where the texture wraps, so its UVs never leave the
 * texture. Per sandfall and frame: up to about 160 quads for a 32-block drop, nothing cached.
 */
public class SandfallRender implements BlockEntityRenderer<SandfallSourceTile, SandfallRender.State>
{
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/sandfall_sheet.png");
    private static final RenderType TYPE = RenderTypes.entityTranslucentCull(TEXTURE);

    /** How many blocks of sheet the texture covers before it repeats: 64 pixels at 16 a block, 32 across the sheet's two blocks. */
    private static final float TEXTURE_BLOCKS = 4;
    /** How fast the sand in the sheet runs down, in blocks a tick. */
    public static final float SCROLL_SPEED = 0.55F;
    private static final float HALF = (float) SandfallSourceTile.SHEET_HALF;
    private static final int VIEW_DISTANCE = 96;

    public static class State extends BlockEntityRenderState
    {
        /** Blocks below the source's underside where the sheet starts and ends, or a negative bottom while dry. */
        public float top;
        public float bottom = -1;
        public float scroll;
        public final int[] lights = new int[SandfallCycle.MAX_LENGTH + 1];
    }

    public SandfallRender(BlockEntityRendererProvider.Context context)
    {
    }

    @Override
    public State createRenderState()
    {
        return new State();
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

    @Override
    public void extractRenderState(SandfallSourceTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        var level = tile.getLevel();
        state.bottom = -1;
        if (level == null)
            return;

        float[] sheet = SandfallCycle.sheet(tile.seed(), level.getGameTime(), partialTicks, tile.length());
        if (sheet == null || sheet[1] <= sheet[0])
            return;
        state.top = sheet[0];
        state.bottom = sheet[1];
        state.scroll = GameClock.looping(level.getGameTime(), partialTicks) * SCROLL_SPEED;

        var cursor = tile.getBlockPos().mutable();
        int blocks = Math.min(SandfallCycle.MAX_LENGTH, Mth.ceil(sheet[1]));
        for (int block = (int) sheet[0]; block < blocks; block++)
            state.lights[block] = LightCoordsUtil.getLightCoords(level, cursor.setY(tile.getBlockPos().getY() - 1 - block));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.bottom <= state.top)
            return;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0, 0.5F);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> sheets(pose, buffer, state));
        poseStack.popPose();
    }

    private static void sheets(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        float depth = state.top;
        while (depth < state.bottom)
        {
            int block = (int) Math.floor(depth);
            // Where the texture runs at this depth, scrolling down with the sand
            float textureAt = Mth.positiveModulo((depth - state.scroll) / TEXTURE_BLOCKS, 1);
            float toWrap = (1 - textureAt) * TEXTURE_BLOCKS;
            float next = Math.min(state.bottom, Math.min(block + 1, depth + toWrap));
            if (next - depth < 1.0E-4F)
            {
                depth = next + 1.0E-4F;
                continue;
            }
            float v0 = textureAt;
            float v1 = textureAt + (next - depth) / TEXTURE_BLOCKS;
            int light = state.lights[Math.min(block, SandfallCycle.MAX_LENGTH)];
            float y0 = -depth, y1 = -next;
            // Each sheet once per side, the back wound the other way and mirrored, as the sand would show through
            SolidQuads.quad(pose, buffer, light, -HALF, y0, 0, -HALF, y1, 0, HALF, y1, 0, HALF, y0, 0, 0, v0, 1, v1, 0, 1, 0);
            SolidQuads.quad(pose, buffer, light, HALF, y0, 0, HALF, y1, 0, -HALF, y1, 0, -HALF, y0, 0, 1, v0, 0, v1, 0, 1, 0);
            SolidQuads.quad(pose, buffer, light, 0, y0, -HALF, 0, y1, -HALF, 0, y1, HALF, 0, y0, HALF, 0, v0, 1, v1, 0, 1, 0);
            SolidQuads.quad(pose, buffer, light, 0, y0, HALF, 0, y1, HALF, 0, y1, -HALF, 0, y0, -HALF, 1, v0, 0, v1, 0, 1, 0);
            depth = next;
        }
    }
}
