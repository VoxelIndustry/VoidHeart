package net.voxelindustry.voidheart.client.render.saltpits;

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
import net.voxelindustry.voidheart.common.content.saltpits.FallingTimber;

/**
 * A piece of rotten scaffolding falling, drawn as the split block it was and turning slowly about a tilted axis of its own, so it tumbles as it drops.
 */
public class FallingTimberRender extends EntityRenderer<FallingTimber, FallingTimberRender.State>
{
    /** Degrees a tick it turns, end over end. */
    private static final float TUMBLE_SPEED = 9;
    /** How far its axis leans off level, so each piece turns its own way. */
    private static final float AXIS_LEAN = 35;

    public static class State extends EntityRenderState
    {
        public final MovingBlockRenderState block = new MovingBlockRenderState();
        public float tumble;
        public float heading;
    }

    public FallingTimberRender(EntityRendererProvider.Context context)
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
    public void extractRenderState(FallingTimber timber, State state, float partialTicks)
    {
        super.extractRenderState(timber, state, partialTicks);
        var pos = BlockPos.containing(timber.getX(), timber.getBoundingBox().maxY, timber.getZ());
        state.block.randomSeedPos = pos;
        state.block.blockPos = pos;
        state.block.blockState = timber.state();
        if (timber.level() instanceof ClientLevel level)
        {
            state.block.biome = level.getBiome(pos);
            state.block.cardinalLighting = level.cardinalLighting();
            state.block.lightEngine = level.getLightEngine();
        }
        state.tumble = (timber.tickCount + partialTicks) * TUMBLE_SPEED;
        state.heading = (timber.getId() * 137) % 360;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(state.heading));
        poseStack.rotate(Axis.ZP.rotationDegrees(AXIS_LEAN));
        poseStack.rotate(Axis.XP.rotationDegrees(state.tumble));
        poseStack.translate(-0.5, -0.5, -0.5);
        collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
