package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.FloatingItemRender;
import net.voxelindustry.voidheart.client.render.state.FloatingItemRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleTile;
import org.jspecify.annotations.Nullable;

/** What a blessed cradle holds, floating over it, in a ray of light when it is a blessed contraption. */
public class BlessedCradleRender extends FloatingItemRender<BlessedCradleTile>
{
    private static final double ITEM_HEIGHT = 0.85;
    /** The dish the light lands in, from the block's bottom, and the pool's half width on it. */
    private static final float DISH = 7 / 16F, POOL = 5 / 16F;
    private static final float FALL_TICKS = 50;

    public BlessedCradleRender(BlockEntityRendererProvider.Context context)
    {
        super(context, BlessedCradleTile::getContents, ITEM_HEIGHT);
    }

    @Override
    public void extractRenderState(BlessedCradleTile cradle, FloatingItemRenderState state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        super.extractRenderState(cradle, state, partialTicks, cameraPosition, breakProgress);
        BlessedRay.Look ray = null;
        if (BlessedRay.fallsOn(cradle.getContents()))
        {
            var level = cradle.getLevel();
            var pos = cradle.getBlockPos();
            float shown = cradle.getFilledAt() < 0 ? 1 : (float) (GameClock.exact(level.getGameTime(), partialTicks) - cradle.getFilledAt()) / FALL_TICKS;
            ray = BlessedRay.at(level, new Vec3(pos.getX() + 0.5, pos.getY() + DISH, pos.getZ() + 0.5), partialTicks, pos.hashCode(), 0, POOL, shown);
            state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        }
        state.setData(BlessedRay.KEY, ray);
    }

    @Override
    public void submit(FloatingItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var ray = state.getData(BlessedRay.KEY);
        if (ray == null)
            return;
        poseStack.pushPose();
        poseStack.translate(0.5, DISH, 0.5);
        BlessedRay.submit(ray, poseStack, collector, camera);
        poseStack.popPose();
    }

    /** The light stands far over the cradle, and still shows when only it is in view. */
    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }
}
