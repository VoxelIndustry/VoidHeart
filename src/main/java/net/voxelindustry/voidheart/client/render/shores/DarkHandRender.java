package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.BackwashModel;
import net.voxelindustry.voidheart.client.render.state.BackwashRenderState;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.DarkHand;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplighterHands;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hand reaching up out of the Lamplighter's dark: the Backwash's pale arm cut down to its forearm and hand, its upper arm always under the floor. Its
 * fingertips break through once the dark has stirred and it rises clawing, rears its hand open in the last ticks before it closes, strikes down at whoever
 * it faces with its fingers clenched, holds, and sinks back with its hand closing. Sunk into the floor, which hides what is under it.
 */
public class DarkHandRender extends EntityRenderer<DarkHand, DarkHandRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/backwash.png");
    /** How big it is against a Backwash, and how many of the arm's pixels stay under the floor, its upper arm, of how many it has. */
    private static final float SCALE  = 0.6F;
    private static final float UNDER  = 24;
    private static final float WHOLE  = BackwashModel.HEIGHT * 16;
    /** How many ticks before it closes it rears its hand open. */
    private static final float REARS  = 4;

    public static class State extends BackwashRenderState
    {
        public float heading;
        /** How much of what shows of it is still under the floor, from 0 risen to 1 unseen. */
        public float sunk;
    }

    private final BackwashModel model;

    public DarkHandRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new BackwashModel(context.bakeLayer(BackwashModel.LAYER));
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(DarkHand hand, State state, float partialTicks)
    {
        super.extractRenderState(hand, state, partialTicks);
        float age = hand.age(partialTicks);
        state.ageInTicks = age;
        state.heading = hand.getYRot();
        float rearFrom = LamplighterHands.CLOSES - REARS;
        float sinkFrom = LamplighterHands.CLOSES + LamplighterHands.HOLD;
        if (age < rearFrom)
        {
            state.state = Backwash.RISING;
            state.stateAge = age;
            state.sunk = 1 - ease((age - LamplighterHands.STIR) / (rearFrom - LamplighterHands.STIR));
        }
        else if (age < LamplighterHands.CLOSES)
        {
            state.state = Backwash.REARING;
            state.stateAge = (age - rearFrom) / REARS * Backwash.REAR_TICKS;
            state.sunk = 0;
        }
        else if (age < sinkFrom)
        {
            state.state = Backwash.HOLDING;
            state.stateAge = age - LamplighterHands.CLOSES;
            state.sunk = 0;
        }
        else
        {
            state.state = Backwash.SINKING;
            float sink = (age - sinkFrom) / LamplighterHands.SINK;
            state.stateAge = sink * Backwash.SINK_TICKS;
            state.sunk = ease(sink);
        }
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.sunk >= 1)
            return;
        poseStack.pushPose();
        float shown = WHOLE - UNDER;
        poseStack.translate(0, -(UNDER + state.sunk * shown) / 16 * SCALE, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.heading));
        poseStack.scale(-SCALE, -SCALE, SCALE);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, state, poseStack, model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
