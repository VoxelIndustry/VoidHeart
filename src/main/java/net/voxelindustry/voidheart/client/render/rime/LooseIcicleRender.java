package net.voxelindustry.voidheart.client.render.rime;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.rime.LooseIcicle;
import net.voxelindustry.voidheart.common.content.rime.RimeIcicleBlock;

/**
 * A loosened icicle, drawn as the blocks it was. While it hangs it shakes: a jerk to a new spot every {@link #JERK_TICKS}, growing from
 * {@link #MIN_SHAKE} to {@link #MAX_SHAKE} pixels as it comes free, so it reads as ice working loose rather than a smooth wobble.
 */
public class LooseIcicleRender extends EntityRenderer<LooseIcicle, LooseIcicleRender.State>
{
    private static final float PIXEL = 1F / 16;
    private static final float MIN_SHAKE = 0.25F;
    private static final float MAX_SHAKE = 0.75F;
    private static final int JERK_TICKS = 2;

    public static class State extends EntityRenderState
    {
        public final MovingBlockRenderState[] segments = new MovingBlockRenderState[RimeIcicleBlock.MAX_LENGTH];
        public int length;
        public float shakeX;
        public float shakeZ;

        public State()
        {
            for (int i = 0; i < segments.length; i++)
                segments[i] = new MovingBlockRenderState();
        }
    }

    public LooseIcicleRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(LooseIcicle icicle, State state, float partialTicks)
    {
        super.extractRenderState(icicle, state, partialTicks);
        state.length = Mth.clamp(icicle.length(), 1, RimeIcicleBlock.MAX_LENGTH);
        var base = BlockPos.containing(icicle.getX(), icicle.getY() + 0.5, icicle.getZ());
        for (int i = 0; i < state.length; i++)
        {
            var segment = state.segments[i];
            var pos = base.above(i);
            segment.randomSeedPos = pos;
            segment.blockPos = pos;
            segment.blockState = icicle.segment(i);
            if (icicle.level() instanceof ClientLevel level)
            {
                segment.biome = level.getBiome(pos);
                segment.cardinalLighting = level.cardinalLighting();
                segment.lightEngine = level.getLightEngine();
            }
        }

        state.shakeX = 0;
        state.shakeZ = 0;
        if (icicle.isHanging())
        {
            float grown = Math.min(1, icicle.tickCount / (float) LooseIcicle.HOLD_TICKS);
            float amount = Mth.lerp(grown, MIN_SHAKE, MAX_SHAKE) * PIXEL;
            int jerk = icicle.tickCount / JERK_TICKS;
            long hash = HashCommon.murmurHash3((long) icicle.getId() * 0x9E3779B97F4A7C15L + jerk);
            float angle = (hash & 0xFFFF) / 65536F * Mth.TWO_PI;
            float reach = 0.5F + ((hash >>> 16) & 0xFF) / 510F;
            state.shakeX = Mth.cos(angle) * amount * reach;
            state.shakeZ = Mth.sin(angle) * amount * reach;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        for (int i = 0; i < state.length; i++)
        {
            poseStack.pushPose();
            poseStack.translate(-0.5 + state.shakeX, i, -0.5 + state.shakeZ);
            collector.submitMovingBlock(poseStack, state.segments[i], state.outlineColor);
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
