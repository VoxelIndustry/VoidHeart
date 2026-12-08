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
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.saltpits.CartRun;
import net.voxelindustry.voidheart.common.content.saltpits.RunawayCart;

/**
 * A runaway cart, drawn as the loaded tub it was on its platform. It tips forward down a slope and rocks from side to side, harder the faster it runs.
 */
public class RunawayCartRender extends EntityRenderer<RunawayCart, RunawayCartRender.State>
{
    private static final float SLOPE_PITCH = 45;
    private static final float MAX_SWAY = 4;
    private static final float SWAY_RATE = 1.7F;

    public static class State extends EntityRenderState
    {
        public final MovingBlockRenderState block = new MovingBlockRenderState();
        public Direction facing = Direction.NORTH;
        public float pitch;
        public float sway;
    }

    public RunawayCartRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(RunawayCart cart, State state, float partialTicks)
    {
        super.extractRenderState(cart, state, partialTicks);
        var pos = BlockPos.containing(cart.getX(), cart.getY() + 0.5, cart.getZ());
        state.block.randomSeedPos = pos;
        state.block.blockPos = pos;
        state.block.blockState = cart.state();
        if (cart.level() instanceof ClientLevel level)
        {
            state.block.biome = level.getBiome(pos);
            state.block.cardinalLighting = level.cardinalLighting();
            state.block.lightEngine = level.getLightEngine();
        }
        state.facing = cart.facing();
        state.pitch = cart.slope() * SLOPE_PITCH;
        float speed = Math.min(1, cart.speed() / (float) CartRun.MAX_SPEED);
        state.sway = Mth.sin((cart.tickCount + partialTicks) * SWAY_RATE) * MAX_SWAY * speed;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        // Turned so its run is local north, tipped about its axle and rocked about its run, then drawn as the block facing north
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        poseStack.rotate(Axis.XP.rotationDegrees(-state.pitch));
        poseStack.rotate(Axis.ZP.rotationDegrees(state.sway));
        poseStack.translate(-0.5, 0, -0.5);
        collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
