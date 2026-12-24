package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.glebe.GlebePot;

import java.util.EnumMap;
import java.util.Map;

/** A potted cutting, laid by {@link GlebePotLook} from two or three block models. Wilted, its plant browns and sags; struck, the whole of it rocks. */
public class GlebePotRender extends EntityRenderer<GlebePot, GlebePotRender.State>
{
    /** How far a blow rocks it, in degrees, and how fast it rocks. */
    private static final float ROCK       = 7;
    private static final float ROCK_SPEED = 1.9F;
    /** Ticks a blow is felt, as the game counts them. */
    private static final float HURT_TICKS = 10;

    public static class State extends EntityRenderState
    {
        final Map<GlebePotLook.Part, GlebeTints.Wilting> parts = new EnumMap<>(GlebePotLook.Part.class);
        Direction against = Direction.DOWN;
        float turn;
        float rock;

        State()
        {
            for (var part : GlebePotLook.Part.values())
                parts.put(part, new GlebeTints.Wilting());
        }
    }

    public GlebePotRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.3F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GlebePot pot, State state, float partialTicks)
    {
        super.extractRenderState(pot, state, partialTicks);
        state.against = pot.against();
        var pos = pot.blockPosition();
        var plant = pot.plant();
        state.parts.forEach((part, block) ->
        {
            block.randomSeedPos = pos;
            block.blockPos = pos;
            block.blockState = GlebePotLook.block(part, plant);
            block.wilted = pot.wilted();
            block.temper = pot.temper();
            if (pot.level() instanceof ClientLevel level)
            {
                block.biome = level.getBiome(pos);
                block.cardinalLighting = level.cardinalLighting();
                block.lightEngine = level.getLightEngine();
            }
        });
        float hurt = Math.max(0, pot.hurtTime - partialTicks);
        state.rock = Mth.sin(hurt * ROCK_SPEED) * ROCK * hurt / HURT_TICKS;
        state.turn = GlebePotLook.turn(pos);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        // From its feet to the middle of its foot, on the side it stands against
        if (state.against != Direction.DOWN)
        {
            var in = state.against.getUnitVec3().scale(state.boundingBoxWidth / 2);
            poseStack.translate(in.x, state.boundingBoxHeight / 2 + in.y, in.z);
        }
        GlebePotLook.lay(poseStack, state.against, state.parts.get(GlebePotLook.Part.PLANT).blockState, state.parts.get(GlebePotLook.Part.PLANT).wilted, state.turn,
                state.rock, (laid, part) -> collector.submitMovingBlock(laid, state.parts.get(part), state.outlineColor));
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
