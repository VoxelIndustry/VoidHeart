package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.flask.FlaskLayout;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfBlock;
import net.voxelindustry.voidheart.common.content.hoard.shelf.HoardShelfTile;
import net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfLayout;
import org.jspecify.annotations.Nullable;

/**
 * What stands on a Hoard Shelf, each as its 3D item model on its board. The models are opaque and stand apart, so nothing overlaps or sorts.
 */
public class HoardShelfRender implements BlockEntityRenderer<HoardShelfTile, HoardShelfRender.State>
{
    /** Item models are a block tall, so this leaves them a little under the next board. */
    private static final float SCALE = 0.42F;

    private final ItemModelResolver itemModelResolver;

    public HoardShelfRender(BlockEntityRendererProvider.Context context)
    {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState
    {
        public final ItemStackRenderState[] items = new ItemStackRenderState[ShelfLayout.PLACES];
        public final boolean[] stands = new boolean[ShelfLayout.PLACES];
        public Direction facing = Direction.NORTH;
        public long seed;

        public State()
        {
            for (int place = 0; place < items.length; place++)
                items[place] = new ItemStackRenderState();
        }
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(HoardShelfTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);

        state.facing = tile.getBlockState().getValue(HoardShelfBlock.FACING);
        state.seed = tile.getBlockPos().asLong();
        for (int place = 0; place < ShelfLayout.PLACES; place++)
        {
            var kind = tile.shown(place);
            state.stands[place] = kind != null;
            if (kind != null)
                itemModelResolver.updateForTopItem(state.items[place], FlaskModels.forDisplay(kind.toStack()), ItemDisplayContext.FIXED, tile.getLevel(), null,
                        (int) state.seed + place);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        for (int place = 0; place < ShelfLayout.PLACES; place++)
        {
            if (!state.stands[place])
                continue;
            poseStack.pushPose();
            poseStack.translate(0.5F, 0, 0.5F);
            poseStack.rotate(Axis.YP.rotationDegrees(-state.facing.toYRot()));
            // Item models are centered, so lift by half the drawn height to stand on the board
            poseStack.translate(ShelfLayout.across(place) - 0.5, ShelfLayout.floor(place) + SCALE / 2, 0.5 - ShelfLayout.behind());
            poseStack.rotate(Axis.YP.rotationDegrees(FlaskLayout.turn(state.seed, place, ShelfLayout.PLACES)));
            poseStack.scale(SCALE, SCALE, SCALE);
            state.items[place].submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
