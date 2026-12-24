package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.state.FloatingItemRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.client.util.MathUtil;
import org.jspecify.annotations.Nullable;

import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Render the stack of a tile floating and spinning above it.
 */
public class FloatingItemRender<T extends BlockEntity> implements BlockEntityRenderer<T, FloatingItemRenderState>
{
    private final ItemModelResolver         itemModelResolver;
    private final Function<T, ItemStack>    stackGetter;
    private final ToDoubleFunction<T>       heightGetter;
    /** The share of its durability the item has left, or below 0 for no bar. */
    private final ToDoubleFunction<T>       barGetter;

    /** Bar size and place: width and height in blocks, and how far below the item's height its middle hangs. */
    private static final float BAR_WIDTH  = 0.5F;
    private static final float BAR_HEIGHT = 0.045F;
    private static final float BAR_BORDER = 0.012F;
    private static final float BAR_DROP   = -0.02F;
    private static final int   BAR_EMPTY  = 0xD0101010;
    private static final int   BAR_FRAME  = 0xE0000000;

    public FloatingItemRender(BlockEntityRendererProvider.Context context, Function<T, ItemStack> stackGetter, double height)
    {
        this(context, stackGetter, tile -> height);
    }

    public FloatingItemRender(BlockEntityRendererProvider.Context context, Function<T, ItemStack> stackGetter, ToDoubleFunction<T> heightGetter)
    {
        this(context, stackGetter, heightGetter, tile -> -1);
    }

    public FloatingItemRender(BlockEntityRendererProvider.Context context, Function<T, ItemStack> stackGetter, double height, ToDoubleFunction<T> barGetter)
    {
        this(context, stackGetter, tile -> height, barGetter);
    }

    public FloatingItemRender(BlockEntityRendererProvider.Context context, Function<T, ItemStack> stackGetter, ToDoubleFunction<T> heightGetter,
                              ToDoubleFunction<T> barGetter)
    {
        this.barGetter = barGetter;
        this.itemModelResolver = context.itemModelResolver();
        this.stackGetter = stackGetter;
        this.heightGetter = heightGetter;
    }

    @Override
    public FloatingItemRenderState createRenderState()
    {
        return new FloatingItemRenderState();
    }

    @Override
    public void extractRenderState(T tile, FloatingItemRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);

        state.worldTime = GameClock.looping(tile.getLevel().getGameTime(), partialTicks);
        state.height = heightGetter.applyAsDouble(tile);
        state.rise = OfficiantFoldRender.rise(tile.getBlockPos());
        state.bar = (float) barGetter.applyAsDouble(tile);
        // Also lit from the air above the block: its own position is inside it, and a solid block there is dark. Whichever is brighter, so a ceiling above never darkens it
        state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(tile.getLevel(), tile.getBlockPos().above()));
        itemModelResolver.updateForTopItem(state.item, stackGetter.apply(tile), ItemDisplayContext.GROUND, tile.getLevel(), null, (int) tile.getBlockPos().asLong());
    }

    @Override
    public void submit(FloatingItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.item.isEmpty() || state.rise <= 0)
            return;

        poseStack.pushPose();

        double offset = Math.abs(Math.sin(state.worldTime / 8.0) / 24.0);

        poseStack.translate(0.5, state.height + offset, 0.5);
        if (state.rise < 1)
            OfficiantFoldRender.applyRise(poseStack, state.rise);
        poseStack.rotate(MathUtil.quatFromAngleDegrees(state.worldTime, MathUtil.NEGATIVE_Y));

        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);

        poseStack.popPose();

        if (state.bar >= 0)
            submitBar(state, poseStack, collector, camera);
    }

    /** A bar facing the camera under the item, still while the item bobs and turns. */
    private void submitBar(FloatingItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        float fill = Math.clamp(state.bar, 0F, 1F);
        int colour = 0xFF000000 | Mth.hsvToRgb(fill / 3F, 0.85F, 1F);

        poseStack.pushPose();
        poseStack.translate(0.5, state.height - BAR_DROP, 0.5);
        if (state.rise < 1)
            OfficiantFoldRender.applyRise(poseStack, state.rise);
        // Since 26.1 the camera orientation faces the other way, so flat geometry turns round Y to face it
        poseStack.rotate(camera.orientation);
        poseStack.rotate(MathUtil.quatFromAngleDegrees(180, MathUtil.POSITIVE_Y));

        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            float left = -BAR_WIDTH / 2;
            float right = BAR_WIDTH / 2;
            float top = BAR_HEIGHT / 2;
            float bottom = -BAR_HEIGHT / 2;
            float edge = left + BAR_WIDTH * fill;

            // Frame as four strips and the bar in two parts, so no two quads share a plane
            rect(pose, buffer, left - BAR_BORDER, bottom - BAR_BORDER, right + BAR_BORDER, bottom, BAR_FRAME);
            rect(pose, buffer, left - BAR_BORDER, top, right + BAR_BORDER, top + BAR_BORDER, BAR_FRAME);
            rect(pose, buffer, left - BAR_BORDER, bottom, left, top, BAR_FRAME);
            rect(pose, buffer, right, bottom, right + BAR_BORDER, top, BAR_FRAME);
            rect(pose, buffer, left, bottom, edge, top, colour);
            rect(pose, buffer, edge, bottom, right, top, BAR_EMPTY);
        });
        poseStack.popPose();
    }

    private static void rect(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float x1, float y1, int colour)
    {
        if (x1 <= x0)
            return;
        buffer.addVertex(pose, x0, y0, 0).setColor(colour);
        buffer.addVertex(pose, x1, y0, 0).setColor(colour);
        buffer.addVertex(pose, x1, y1, 0).setColor(colour);
        buffer.addVertex(pose, x0, y1, 0).setColor(colour);
    }
}
