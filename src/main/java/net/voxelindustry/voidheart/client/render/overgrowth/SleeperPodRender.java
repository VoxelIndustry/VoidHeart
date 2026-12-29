package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.invasion.overgrowth.PodSize;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SleeperPod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A pod: two leaves of the strain its overgrowth was founded by, lying open to either side of a bed, that come up and shut over a sleeper as eyelids do and
 * then rise and fall with its breath.
 */
public class SleeperPodRender extends EntityRenderer<SleeperPod, SleeperPodRender.State>
{
    private static final float PX = LumpRender.PX;
    /** How far out its near and its far leaf lie open, in degrees, and how much sooner the far one comes up. */
    private static final float NEAR_OPEN = 104, FAR_OPEN = 98, SOONER = 0.18F;
    /** How far the far one lifts with a breath, in degrees, and how long one takes, in ticks. */
    private static final float BREATHES = 3.2F, BREATH = 74;
    /** How far a blow shakes it, in degrees. */
    private static final float SHAKES = 5;
    /** How dark its two leaves are, and the inside of both. */
    private static final float FAR_SHADE = 0.84F, NEAR_SHADE = 0.7F;
    /** How shallow its leaves lie while open, for how deep they are shut. */
    private static final float FLAT = 0.6F;
    private static final int   INNER_TINT = 0xFF8C5A66, LIP_TINT = 0xFFFFC0C8;
    /** Where on the Monstrance's sheet its lips and its insides are cut from. */
    private static final int   LIP_U = 60, LIP_V = 44, INNER_U = 48, INNER_V = 32;

    private static final int                     KEPT = 48;
    private static final Map<PodSize, Lids>      SHAPES = new HashMap<>();

    private record Lids(List<Lumps.Face<PodShape.Kind>> near, List<Lumps.Face<PodShape.Kind>> far, List<Lumps.Face<PodShape.Kind>> bed)
    {
    }

    public static class State extends EntityRenderState
    {
        PodSize size = new PodSize(16, 10, 10, false);
        float   yaw, near, far, grown, wilted, shakes;
        int     green;
    }

    public SleeperPodRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(SleeperPod pod, State state, float partialTicks)
    {
        super.extractRenderState(pod, state, partialTicks);
        state.size = pod.size();
        state.yaw = pod.getYRot(partialTicks);
        state.grown = Mth.smoothstep(pod.grown(partialTicks));
        state.wilted = pod.wilted(partialTicks);
        state.shakes = pod.shakes(partialTicks);
        state.green = GlebeTints.feed(pod.feed());
        float shut = pod.shut(partialTicks), age = pod.tickCount + partialTicks;
        // Breath comes in and goes out slower, with a rest between
        float breath = shut < 1 ? 0 : Math.max(0, Mth.sin(age * Mth.TWO_PI / BREATH + pod.seed())) * BREATHES;
        state.far = -FAR_OPEN * (1 - Mth.smoothstep(Math.min(1, shut / (1 - SOONER)))) - breath;
        state.near = NEAR_OPEN * (1 - Mth.smoothstep(Math.max(0, (shut - SOONER) / (1 - SOONER)))) + breath * 0.2F;
    }

    @Override
    protected AABB getBoundingBoxForCulling(SleeperPod pod, float partialTicks)
    {
        return super.getBoundingBoxForCulling(pod, partialTicks).inflate(2, 2, 2);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (SHAPES.size() > KEPT)
            SHAPES.clear();
        var lids = SHAPES.computeIfAbsent(state.size, size -> new Lids(PodShape.lid(size, false), PodShape.lid(size, true), PodShape.bed(size)));
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.rotate(Axis.ZP.rotationDegrees(Mth.sin(state.shakes * 9) * SHAKES * state.shakes));
        // Withering, it shrinks into the ground
        float left = state.grown * (1 - Mth.smoothstep(Math.clamp((state.wilted - 0.4F) / 0.6F, 0, 1)));
        poseStack.scale(Mth.lerp(left, 0.3F, 1), left, Mth.lerp(left, 0.3F, 1));
        lid(state, poseStack, collector, lids.near, state.size.deep() * PX, state.near, state.near / NEAR_OPEN, NEAR_SHADE);
        lid(state, poseStack, collector, lids.far, -state.size.deep() * PX, state.far, -state.far / FAR_OPEN, FAR_SHADE);
        lid(state, poseStack, collector, lids.bed, 0, 0, 0, 1);
        poseStack.popPose();
    }

    private static void lid(State state, PoseStack poseStack, SubmitNodeCollector collector, List<Lumps.Face<PodShape.Kind>> faces, float hinge, float turned, float open, float shade)
    {
        int green = ARGB.linearLerp(Math.min(1, state.wilted * 1.6F), ARGB.scaleRGB(state.green, shade), GardenBudRender.DEAD), light = state.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0, 0, hinge);
        poseStack.rotate(Axis.XP.rotationDegrees(turned));
        poseStack.translate(0, 0, -hinge);
        poseStack.scale(1, Mth.lerp(Math.clamp(open, 0, 1), 1, FLAT), 1);
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) ->
        {
            for (var face : faces)
                if (face.kind() == PodShape.Kind.HUSK)
                    LumpRender.tiled(pose, buffer, face, PodShape.TILE, Math.floorMod(Math.floorDiv(LumpRender.along(face), PodShape.TILE), 2) * PodShape.TILE, 0, green, light);
        });
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) ->
        {
            for (var face : faces)
                if (face.kind() == PodShape.Kind.LIP)
                    LumpRender.tiled(pose, buffer, face, PodShape.TILE, LIP_U, LIP_V, LIP_TINT, light);
                else if (face.kind() == PodShape.Kind.INNER)
                    LumpRender.tiled(pose, buffer, face, PodShape.TILE, INNER_U, INNER_V, INNER_TINT, light);
        });
        poseStack.popPose();
    }
}
