package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.rune.RootSpread;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Treant's Rooting's roots on the ground: one sheet of roots seen from above, lying just over the floor under its caster, lit by the world. It spreads out
 * from their feet, turning a little as it grows, and draws back into nothing as it withers.
 */
public class RootSpreadRender extends EntityRenderer<RootSpread, RootSpreadRender.State>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/litany/rooting.png");
    private static final RenderType TYPE    = RenderTypes.entityTranslucent(TEXTURE);
    /** Its radius in blocks once spread, how far over the floor it lies, and how far it turns as it spreads, in degrees. */
    private static final float RADIUS = 1.6F;
    private static final float LIFT   = 0.02F;
    private static final float TWIST  = 25;

    public static class State extends EntityRenderState
    {
        public float spread;
        public float heading;
    }

    public RootSpreadRender(EntityRendererProvider.Context context)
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
    public void extractRenderState(RootSpread roots, State state, float partialTicks)
    {
        super.extractRenderState(roots, state, partialTicks);
        float age = roots.tickCount + partialTicks;
        float grown = ease(age / RootSpread.SPREADS);
        int since = roots.witheringSince();
        float withered = since < 0 ? 0 : ease((age - since) / RootSpread.WITHERS);
        state.spread = grown * (1 - withered);
        state.heading = roots.getYRot() + (1 - grown) * TWIST;
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.spread <= 0)
            return;
        float r = RADIUS * state.spread;
        int light = state.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0, LIFT, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(state.heading));
        // Faces up only, wound counter-clockwise seen from above
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            buffer.addVertex(pose, -r, 0, -r).setColor(-1).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            buffer.addVertex(pose, -r, 0, r).setColor(-1).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            buffer.addVertex(pose, r, 0, r).setColor(-1).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            buffer.addVertex(pose, r, 0, -r).setColor(-1).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
