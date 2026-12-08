package net.voxelindustry.voidheart.client.render.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.theatre.FallingChandelier;

/**
 * A chandelier come loose, drawn as the block it was. While it hangs it sways from its chain, wider as it works free, and falls still swinging a little.
 */
public class FallingChandelierRender extends EntityRenderer<FallingChandelier, FallingChandelierRender.State>
{
    private static final float MIN_SWAY_DEGREES = 2;
    private static final float MAX_SWAY_DEGREES = 9;
    private static final float FALL_SWAY_DEGREES = 5;
    private static final float SWAY_SPEED = 0.9F;

    public static class State extends EntityRenderState
    {
        public final MovingBlockRenderState block = new MovingBlockRenderState();
        public float swayX;
        public float swayZ;
    }

    public FallingChandelierRender(EntityRendererProvider.Context context)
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
    public void extractRenderState(FallingChandelier chandelier, State state, float partialTicks)
    {
        super.extractRenderState(chandelier, state, partialTicks);
        var pos = BlockPos.containing(chandelier.getX(), chandelier.getY() + 1.5, chandelier.getZ());
        var block = state.block;
        block.randomSeedPos = pos;
        block.blockPos = pos;
        block.blockState = chandelier.drawn();
        if (chandelier.level() instanceof ClientLevel level)
        {
            block.biome = level.getBiome(pos);
            block.cardinalLighting = level.cardinalLighting();
            block.lightEngine = level.getLightEngine();
        }

        float age = chandelier.tickCount + partialTicks;
        float sway = chandelier.isHanging()
                ? Mth.lerp(Math.min(1, age / FallingChandelier.HOLD_TICKS), MIN_SWAY_DEGREES, MAX_SWAY_DEGREES)
                : FALL_SWAY_DEGREES;
        float phase = (chandelier.getId() & 0xFF) / 40F;
        state.swayX = Mth.sin(age * SWAY_SPEED + phase) * sway;
        state.swayZ = Mth.cos(age * SWAY_SPEED * 0.7F + phase) * sway * 0.6F;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        // Swinging from the top of the hub, where its chain held it
        poseStack.translate(0, 2, 0);
        poseStack.rotateDegrees(Axis.XP, state.swayX);
        poseStack.rotateDegrees(Axis.ZP, state.swayZ);
        poseStack.translate(-0.5, -1, -0.5);
        collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
