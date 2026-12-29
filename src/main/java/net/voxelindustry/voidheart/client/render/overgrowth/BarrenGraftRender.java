package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A Barren graft: the one thing on a Monstrance that is no colour to begin with. Its shoot grows a little as it takes, and its linen comes off a turn at a
 * time as it is beaten.
 */
public class BarrenGraftRender extends EntityRenderer<BarrenGraft, BarrenGraftRender.State>
{
    /** How far up the stem the cut is, in blocks. */
    static final float              CUT  = BarrenGraft.UP + 0.4F;
    private static final RenderType TYPE = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/barren_graft"));
    /** How its sheet's patches repeat, and where each kind's is. */
    private static final int        TILE = 8;
    private static final int[][]    AT   = { { 0, 0 }, { 32, 0 }, { 64, 0 }, { 96, 0 }, { 0, 32 }, { 32, 32 } };
    /** What a blow tints it, how far that shakes it, in degrees, and at what share of its health a turn of its linen is off. */
    private static final int        STRUCK = 0xFFFF9088;
    private static final float      SHAKES = 5, TORN = 0.66F, TORN_MORE = 0.33F;

    private record Shape(float half, int grown, int torn)
    {
    }

    private static final Map<Shape, List<Lumps.Face<GraftShape.Kind>>> SHAPES = new HashMap<>();

    public static class State extends EntityRenderState
    {
        float yaw, shaken;
        Shape shape = new Shape(4, 0, 0);
    }

    public BarrenGraftRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BarrenGraft graft, State state, float partialTicks)
    {
        super.extractRenderState(graft, state, partialTicks);
        var stem = graft.stem();
        state.yaw = graft.side() * 90 + (stem == null ? 0 : stem.yaw(partialTicks));
        state.shaken = Math.max(0, graft.hurtTime - partialTicks);
        float health = graft.getHealth() / graft.getMaxHealth();
        int torn = health > TORN ? 0 : health > TORN_MORE ? 1 : GraftShape.TORN;
        if (stem == null)
            return;
        var posture = stem.posture(partialTicks);
        // In halves of a pixel, so that a flower still growing doesn't have it worked out anew every frame
        float half = Mth.ceil(GreatStemRender.half(CUT / posture.stem().length(), posture.thick()) * 2) / 2F;
        state.shape = new Shape(half, Math.round(stem.dull(partialTicks) * GraftShape.GROWN), torn);
    }

    @Override
    protected AABB getBoundingBoxForCulling(BarrenGraft graft, float partialTicks)
    {
        return super.getBoundingBoxForCulling(graft, partialTicks).inflate(1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var faces = SHAPES.computeIfAbsent(state.shape, shape -> GraftShape.of(shape.half, shape.grown, shape.torn));
        int light = state.lightCoords, color = state.shaken > 0 ? STRUCK : -1;
        poseStack.pushPose();
        poseStack.translate(0, CUT - BarrenGraft.UP, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw + Mth.sin(state.shaken * 1.7F) * state.shaken / 10 * SHAKES));
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            for (var face : faces)
            {
                var at = AT[face.kind().ordinal()];
                LumpRender.tiled(pose, buffer, face, TILE, at[0], at[1], color, light);
            }
        });
        poseStack.popPose();
    }
}
