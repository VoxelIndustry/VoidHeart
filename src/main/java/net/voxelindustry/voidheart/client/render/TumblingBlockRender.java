package net.voxelindustry.voidheart.client.render;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Function;

/** A block sent flying, such as a piece a Wreck-engine hurled or a block a machine kicked out of a wall, drawn a little shrunk, tumbling end over end about a leaning axis of its own. */
public class TumblingBlockRender<T extends Entity> extends EntityRenderer<T, TumblingBlockRender.State>
{
    /** Degrees a tick it turns, how far its axis leans off level, and how big it is against a whole block. */
    private static final float TUMBLE_SPEED = 14;
    private static final float AXIS_LEAN    = 30;
    private static final float SIZE         = 0.85F;

    public static class State extends EntityRenderState
    {
        public final MovingBlockRenderState block = new MovingBlockRenderState();
        public float tumble;
        public float heading;
    }

    private final Function<T, BlockState> block;

    public TumblingBlockRender(EntityRendererProvider.Context context, Function<T, BlockState> block)
    {
        super(context);
        this.block = block;
        shadowRadius = 0.4F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(T debris, State state, float partialTicks)
    {
        super.extractRenderState(debris, state, partialTicks);
        var pos = BlockPos.containing(debris.getX(), debris.getBoundingBox().maxY, debris.getZ());
        state.block.randomSeedPos = pos;
        state.block.blockPos = pos;
        state.block.blockState = block.apply(debris);
        if (debris.level() instanceof ClientLevel level)
        {
            state.block.biome = level.getBiome(pos);
            state.block.cardinalLighting = level.cardinalLighting();
            state.block.lightEngine = level.getLightEngine();
        }
        state.tumble = (debris.tickCount + partialTicks) * TUMBLE_SPEED;
        state.heading = (debris.getId() * 137) % 360;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(0, 0.45, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(state.heading));
        poseStack.rotate(Axis.ZP.rotationDegrees(AXIS_LEAN));
        poseStack.rotate(Axis.XP.rotationDegrees(state.tumble));
        poseStack.scale(SIZE, SIZE, SIZE);
        poseStack.translate(-0.5, -0.5, -0.5);
        collector.submitMovingBlock(poseStack, state.block, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
