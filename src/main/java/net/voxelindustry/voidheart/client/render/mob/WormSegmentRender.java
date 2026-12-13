package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.WormSegmentModel;
import net.voxelindustry.voidheart.common.invasion.worm.JormungandrBalance;
import net.voxelindustry.voidheart.common.invasion.worm.WormSegment;

/**
 * One length of a worm's body, drawn as thick as that length is and turned the way its spine runs there. Every other length is drawn a hair thinner,
 * so two lengths lying in a straight line don't show their flanks in one plane where they overlap. A sea worm's lengths carry its fins: a fin along
 * the back of the first ten, flank fins on every third.
 */
public class WormSegmentRender extends EntityRenderer<WormSegment, WormSegmentRender.State>
{
    // Every other length a hair thinner, as a share of its girth
    private static final float ALTERNATE = 0.97F;
    private static final int   DORSAL_LENGTHS = 10;
    private static final int   FLANK_EVERY    = 3;
    // How long each length is drawn against the spacing between them, so thin ones near the tail still overlap their neighbours
    private static final float OVERLAP = 1.25F;
    // How many pixels long the model's body is
    private static final float BODY_PIXELS = 13;

    public static class State extends EntityRenderState
    {
        public int     index;
        public float   girth;
        public float   yaw;
        public float   pitch;
        public boolean dorsal;
        public boolean flankFins;
        public int     hurt;
    }

    private final WormSegmentModel model;

    public WormSegmentRender(EntityRendererProvider.Context context)
    {
        super(context);
        model = new WormSegmentModel(context.bakeLayer(WormSegmentModel.LAYER));
        shadowRadius = 0;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(WormSegment segment, State state, float partialTicks)
    {
        super.extractRenderState(segment, state, partialTicks);
        state.index = segment.index();
        state.girth = JormungandrBalance.girth(state.index);
        state.yaw = Mth.rotLerp(partialTicks, segment.yRotO, segment.getYRot());
        state.pitch = Mth.lerp(partialTicks, segment.xRotO, segment.getXRot());
        var head = segment.head();
        boolean sea = head != null && head.isSea();
        state.dorsal = sea && state.index < DORSAL_LENGTHS;
        state.flankFins = sea && state.index % FLANK_EVERY == 0 && state.index < DORSAL_LENGTHS;
        state.hurt = head != null && head.hurtTime > 0 ? OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(true)) : OverlayTexture.NO_OVERLAY;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        // The model's parts are in pixels, a block to sixteen, and it is PIXELS thick
        float scale = state.girth * 16 / WormSegmentModel.PIXELS * (state.index % 2 == 0 ? 1 : ALTERNATE);
        poseStack.translate(0, state.girth / 2, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(180 - state.yaw));
        float length = (float) (JormungandrBalance.SPACING * OVERLAP * 16 / BODY_PIXELS);
        poseStack.scale(-scale, -scale, length);
        collector.submitModel(model, state, poseStack, model.renderType(JormungandrRender.TEXTURE), state.lightCoords, state.hurt, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
