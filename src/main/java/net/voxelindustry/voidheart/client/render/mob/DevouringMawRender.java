package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.DevouringMawModel;
import net.voxelindustry.voidheart.common.content.rune.DevouringMaw;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The devouring bite's maw round its creature: it swells up gaping, snaps shut across the creature's middle, and either holds, opens again and sinks away, or,
 * devouring, stays shut and shrinks into nothing where the creature stood. Its jaws are stretched to the creature, wide enough to close round it and as tall
 * as it up to a squat clamp round its middle, and drawn in the gorger's own skin, lit by the world.
 */
public class DevouringMawRender extends EntityRenderer<DevouringMaw, DevouringMawRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/gorger.png");

    /** How far apart the jaws swing, in radians, risen and at their widest just before they shut. */
    private static final float RISEN_GAPE = 0.5F;
    private static final float WIDE_GAPE  = 1.35F;
    /** How much wider than its creature the shut jaws are, and the least they span, in blocks; how much taller; and their depth against their width. */
    private static final float WIDER      = 1.6F;
    private static final float LEAST_W    = 0.9F;
    private static final float TALLER     = 1.05F;
    private static final float LEAST_H    = 0.6F;
    private static final float DEPTH      = 0.6F;
    /** The tallest its jaws are stretched against their width, so a tall creature is clamped round its middle rather than walled in. */
    private static final float SQUAT      = 1.6F;
    /** How small it rises from. */
    private static final float RISES_FROM = 0.3F;

    public static class State extends EntityRenderState
    {
        public float gape;
        public float size;
        public float heading;
        public float width;
        public float height;
    }

    private final DevouringMawModel model;

    public DevouringMawRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new DevouringMawModel(context.bakeLayer(DevouringMawModel.LAYER));
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(DevouringMaw maw, State state, float partialTicks)
    {
        super.extractRenderState(maw, state, partialTicks);
        float age = maw.tickCount + partialTicks;
        state.heading = maw.getYRot();
        state.width = maw.preyWidth();
        state.height = maw.preyHeight();
        boolean devoured = maw.devoured();
        float shut = age - DevouringMaw.CLOSES;
        if (age < DevouringMaw.GAPE)
        {
            float t = age / DevouringMaw.GAPE;
            state.size = Mth.lerp(ease(t), RISES_FROM, 1);
            state.gape = Mth.lerp(t, RISEN_GAPE, WIDE_GAPE);
        }
        else if (shut < 0)
        {
            // Snaps faster the nearer it is to shut
            float t = (age - DevouringMaw.GAPE) / (DevouringMaw.CLOSES - DevouringMaw.GAPE);
            state.size = 1;
            state.gape = WIDE_GAPE * (1 - t * t);
        }
        else if (devoured)
        {
            state.gape = 0;
            state.size = 1 - ease(shut / DevouringMaw.SHRINKS);
        }
        else
        {
            float opening = shut - DevouringMaw.BITE_HOLD;
            state.gape = opening <= 0 ? 0 : RISEN_GAPE * ease(Math.min(1, opening / DevouringMaw.OPENS));
            float sinking = opening - DevouringMaw.OPENS;
            state.size = sinking <= 0 ? 1 : 1 - Math.min(1, sinking / DevouringMaw.SINKS);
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
        if (state.size <= 0)
            return;
        float wide = Math.max(LEAST_W, state.width * WIDER) / (DevouringMawModel.WIDTH / 16);
        float tall = Math.min(wide * SQUAT, Math.max(LEAST_H, state.height * TALLER) / (DevouringMawModel.HEIGHT / 16));
        poseStack.pushPose();
        // Its middle at the creature's, sinking toward the floor as it shrinks
        poseStack.translate(0, state.height * 0.5F * state.size, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.heading));
        poseStack.scale(-wide * state.size, -tall * state.size, wide * DEPTH * state.size);
        poseStack.translate(0, -DevouringMawModel.MIDDLE_Y / 16, -DevouringMawModel.MIDDLE_Z / 16);
        collector.submitModel(model, state, poseStack, model.renderType(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
