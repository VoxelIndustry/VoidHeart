package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.CaptiveModel;
import net.voxelindustry.voidheart.client.render.state.CaptiveRenderState;
import net.voxelindustry.voidheart.client.shores.CoffleRopes;
import net.voxelindustry.voidheart.common.content.shores.army.Captive;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A captive in its origin's texture, the Taken's, which holds its bare head and its cord too. In a coffle it draws the tarred rope from its wrists to
 * the captive ahead, two crossed strips sagging between them, and what is left of a rope cut from it as {@link CoffleRopes} lays it.
 */
public class CaptiveRender extends MobRenderer<Captive, CaptiveRenderState, CaptiveModel>
{
    private static final float SHADOW = 0.4F;

    private static final Identifier ROPE      = Identifier.fromNamespaceAndPath(MODID, "textures/entity/taken/coffle_rope.png");
    private static final RenderType ROPE_TYPE = RenderTypes.entityCutout(ROPE);
    /** Half the width of each of the rope's two strips, and where each lies across its texture. */
    private static final double     ROPE_HALF = 0.75 / 16;
    private static final float      STRIP_U   = 2 / 16F;
    /** How much of the texture's height a block of rope takes. */
    private static final float      V_A_BLOCK = 1;

    public CaptiveRender(EntityRendererProvider.Context context)
    {
        super(context, new CaptiveModel(context.bakeLayer(CaptiveModel.LAYER)), SHADOW);
    }

    @Override
    public CaptiveRenderState createRenderState()
    {
        return new CaptiveRenderState();
    }

    @Override
    public boolean shouldRender(Captive captive, Frustum frustum, double camX, double camY, double camZ, float partialTicks)
    {
        if (super.shouldRender(captive, frustum, camX, camY, camZ, partialTicks))
            return true;
        // Its rope shows while either end is in sight
        var ahead = captive.level() instanceof ClientLevel level ? CoffleRopes.ahead(level, captive) : null;
        return ahead != null && frustum.isVisible(captive.getBoundingBox().minmax(ahead.getBoundingBox()));
    }

    @Override
    public void extractRenderState(Captive captive, CaptiveRenderState state, float partialTicks)
    {
        super.extractRenderState(captive, state, partialTicks);
        state.origin = captive.origin();
        state.rope = null;
        state.loose.clear();
        if (!(captive.level() instanceof ClientLevel level))
            return;
        var at = new Vec3(state.x, state.y, state.z);
        var ahead = CoffleRopes.ahead(level, captive);
        if (ahead != null)
            state.rope = relative(CoffleRopes.hanging(CoffleRopes.wrist(captive, partialTicks), CoffleRopes.knot(ahead, partialTicks)), at);
        long now = level.getGameTime();
        for (var loose : CoffleRopes.looseFrom(captive.getId()))
        {
            if (CoffleRopes.gone(loose, now))
                continue;
            float age = now - loose.cutAt() + partialTicks;
            var points = CoffleRopes.loose(loose.hangsFrom(captive, partialTicks), state.y, loose.end(), age);
            if (points.length > 1)
                state.loose.add(relative(points, at));
        }
    }

    private static Vec3[] relative(Vec3[] points, Vec3 at)
    {
        var moved = new Vec3[points.length];
        for (int index = 0; index < points.length; index++)
            moved[index] = points[index].subtract(at);
        return moved;
    }

    @Override
    public void submit(CaptiveRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.rope == null && state.loose.isEmpty())
            return;
        var rope = state.rope;
        var loose = java.util.List.copyOf(state.loose);
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, ROPE_TYPE, (pose, buffer) ->
        {
            if (rope != null)
                rope(pose, buffer, rope, light);
            for (var points : loose)
                rope(pose, buffer, points, light);
        });
    }

    /** Two crossed strips along a rope's points, each joint's edges shared by the pieces either side of it, so it bends without gaps. */
    private static void rope(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, int light)
    {
        int count = points.length;
        var first = new Vec3[count];
        var second = new Vec3[count];
        var v = new float[count];
        for (int index = 0; index < count; index++)
        {
            var along = points[Math.min(count - 1, index + 1)].subtract(points[Math.max(0, index - 1)]);
            if (along.lengthSqr() < 1e-8)
                along = new Vec3(0, 0, 1);
            along = along.normalize();
            var helper = Math.abs(along.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            first[index] = along.cross(helper).normalize().scale(ROPE_HALF);
            second[index] = along.cross(first[index]).normalize().scale(ROPE_HALF);
            v[index] = index == 0 ? 0 : v[index - 1] + (float) points[index].distanceTo(points[index - 1]) * V_A_BLOCK;
        }
        for (int index = 0; index + 1 < count; index++)
        {
            strip(pose, buffer, points[index], points[index + 1], first[index], first[index + 1], 0, v[index], v[index + 1], light);
            strip(pose, buffer, points[index], points[index + 1], second[index], second[index + 1], STRIP_U, v[index], v[index + 1], light);
        }
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 sideA, Vec3 sideB, float u, float va, float vb, int light)
    {
        vertex(pose, buffer, a.subtract(sideA), u, va, light);
        vertex(pose, buffer, a.add(sideA), u + STRIP_U, va, light);
        vertex(pose, buffer, b.add(sideB), u + STRIP_U, vb, light);
        vertex(pose, buffer, b.subtract(sideB), u, vb, light);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int light)
    {
        // Lit from above whichever way the strip turns, so neither of its faces goes dark as a block's underside
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    @Override
    public Identifier getTextureLocation(CaptiveRenderState state)
    {
        return TakenRender.texture(state.origin);
    }
}
