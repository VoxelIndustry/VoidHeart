package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.PendulumModel;
import net.voxelindustry.voidheart.client.render.state.PendulumRenderState;
import net.voxelindustry.voidheart.common.content.mob.Pendulum;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.Phase;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Pendulum, its eye lit, with the chain it hangs on and the winch it is wound on. The chain is two crossed strips of the iron chain's texture from its
 * shackle to the winch, a block a piece, in the entity cutout type, which culls nothing, so each strip shows from both sides without a reversed copy to
 * fight it; at its longest, down a sixteen-tier atrium, about 250 quads. The winch is its own model part, drawn at the anchor with its drum turned by the
 * pose rather than the part, so no two Pendulums share a turn. Through its tell and swing its shadow lies on the walkway it will strike: vanilla's soft
 * shadow stretched over the lash's reach in the entity shadow type, a little over the walkway so it never fights its floor, darkening as the tell goes on.
 */
public class PendulumRender extends MobRenderer<Pendulum, PendulumRenderState, PendulumModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/pendulum.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/pendulum_glow.png");
    private static final Identifier CHAIN   = Identifier.withDefaultNamespace("textures/block/iron_chain.png");
    private static final RenderType CHAIN_TYPE  = RenderTypes.entityCutout(CHAIN);
    private static final RenderType WINCH_TYPE  = RenderTypes.entityCutout(TEXTURE);
    private static final RenderType SHADOW_TYPE = RenderTypes.entityShadow(Identifier.withDefaultNamespace("textures/misc/shadow.png"));
    private static final float SHADOW = 0.7F;

    /** Half the width of each strip of chain, as the chain block's is. */
    private static final float CHAIN_HALF = 1.5F / 16;
    /** The chain's two strips on its texture: one from u 0 to 3/16, the other from 3/16 to 6/16. */
    private static final float CHAIN_U = 3 / 16F;
    /** The furthest its body leans along its chain, in radians; past it, it would hang on its side at the ends of a wide, short swing. */
    private static final float MAX_LEAN = 0.6F;
    /** How fast its winch's drum turns while it winds, in radians a tick. */
    private static final float DRUM_RATE = 0.35F;
    /** How far over the walkway its shadow lies, and how dark it grows by the end of its tell. */
    private static final float SHADOW_LIFT  = 0.02F;
    private static final float SHADOW_ALPHA = 0.85F;
    /** The fraction of the lash's reach the shadow covers, as vanilla's shadow fades to nothing at its rim. */
    private static final float SHADOW_SPREAD = 1.3F;

    private final ModelPart hangers;
    private final ModelPart drum;

    public PendulumRender(EntityRendererProvider.Context context)
    {
        super(context, new PendulumModel(context.bakeLayer(PendulumModel.LAYER)), SHADOW);
        addLayer(new WhenGlowLayer<>(this, GLOW, state -> state.hung));
        var winch = context.bakeLayer(PendulumModel.WINCH);
        hangers = winch.getChild("hangers");
        drum = winch.getChild("drum");
    }

    @Override
    public PendulumRenderState createRenderState()
    {
        return new PendulumRenderState();
    }

    @Override
    public Identifier getTextureLocation(PendulumRenderState state)
    {
        return TEXTURE;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Pendulum pendulum, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(pendulum, partialTicks);
        var anchor = pendulum.anchor();
        if (anchor.lengthSquared() == 0)
            return box;
        box = box.minmax(new AABB(anchor.x() - 1, anchor.y() - 1, anchor.z() - 1, anchor.x() + 1, anchor.y() + 1, anchor.z() + 1));
        var span = pendulum.span();
        // The walkways round the well, where its shadow may lie
        return box.minmax(new AABB(anchor.x() - span.x() - span.y(), pendulum.floorY(), anchor.z() - span.z() - span.y(),
                anchor.x() + span.x() + span.y(), pendulum.floorY() + 2, anchor.z() + span.z() + span.y()));
    }

    @Override
    public void extractRenderState(Pendulum pendulum, PendulumRenderState state, float partialTicks)
    {
        super.extractRenderState(pendulum, state, partialTicks);
        var anchor = pendulum.anchor();
        state.hung = pendulum.deathTime <= 0 && anchor.lengthSquared() > 0;
        state.anchorX = (float) (anchor.x() - state.x);
        state.anchorY = (float) (anchor.y() - state.y);
        state.anchorZ = (float) (anchor.z() - state.z);

        var phase = pendulum.phase();
        float age = pendulum.phaseAge() + partialTicks;
        state.lash = phase == Phase.LASH ? Math.clamp(age / PendulumSwing.LASH_TICKS, 0, 1) : 0;
        state.drum = phase == Phase.WINCH ? age * DRUM_RATE : 0;
        // Its drum lies across the plane it swings in, and turns with it while it turns its swing
        float settled = pendulum.axis() == PendulumSwing.ALONG_X ? Mth.HALF_PI : 0;
        if (phase == Phase.TURN)
        {
            float turned = Math.clamp(age / PendulumSwing.TURN_TICKS, 0, 1);
            state.winchYaw = Mth.lerp(turned * turned * (3 - 2 * turned), settled, Mth.HALF_PI - settled);
        }
        else
            state.winchYaw = settled;
        lean(state);
        shadow(pendulum, state, phase, age);
    }

    /** Its body leans along its chain, from the shackle toward the winch. */
    private static void lean(PendulumRenderState state)
    {
        if (!state.hung)
        {
            state.leanForward = 0;
            state.leanRight = 0;
            return;
        }
        float up = state.anchorY - (float) PendulumSwing.HEIGHT;
        float yaw = state.bodyRot * Mth.DEG_TO_RAD;
        float forward = -Mth.sin(yaw) * state.anchorX + Mth.cos(yaw) * state.anchorZ;
        float right = -Mth.cos(yaw) * state.anchorX - Mth.sin(yaw) * state.anchorZ;
        state.leanForward = Math.clamp((float) Math.atan2(forward, Math.max(up, 0.1F)), -MAX_LEAN, MAX_LEAN);
        state.leanRight = Math.clamp((float) Math.atan2(right, Math.max(up, 0.1F)), -MAX_LEAN, MAX_LEAN);
    }

    /** Through its tell and its swing, its shadow lies on the walkway across the well from the end it tells at. */
    private static void shadow(Pendulum pendulum, PendulumRenderState state, Phase phase, float age)
    {
        state.shadowAlpha = 0;
        if (!state.hung || phase != Phase.TELL && phase != Phase.SWING)
            return;
        var anchor = pendulum.anchor();
        var span = pendulum.span();
        int axis = pendulum.axis();
        int strike = -pendulum.side();
        float half = axis == PendulumSwing.ALONG_X ? span.x() : span.z();
        float ring = span.y();
        // From the well's edge out across the walkway, the soft end running on into the wall beyond rather than out over the well
        float reach = ring / 2 * SHADOW_SPREAD;
        float along = (axis == PendulumSwing.ALONG_X ? anchor.x() : anchor.z()) + strike * (half + reach);
        float across = (float) PendulumSwing.LASH_HALF_WIDTH * SHADOW_SPREAD;
        state.shadowX = (axis == PendulumSwing.ALONG_X ? along : anchor.x()) - (float) state.x;
        state.shadowZ = (axis == PendulumSwing.ALONG_Z ? along : anchor.z()) - (float) state.z;
        state.shadowY = pendulum.floorY() + 1 + SHADOW_LIFT - (float) state.y;
        state.shadowHalfX = axis == PendulumSwing.ALONG_X ? reach : across;
        state.shadowHalfZ = axis == PendulumSwing.ALONG_Z ? reach : across;
        float grown = phase == Phase.TELL ? Math.clamp(age / PendulumSwing.TELL_TICKS, 0, 1) : 1;
        state.shadowAlpha = SHADOW_ALPHA * grown;
    }

    @Override
    public void submit(PendulumRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.anchorX == 0 && state.anchorY == 0 && state.anchorZ == 0)
            return;
        int winchLight = state.lightCoords;
        submitWinch(state, poseStack, collector, winchLight);
        if (state.hung)
            submitChain(state, poseStack, collector);
        if (state.shadowAlpha > 0)
            submitShadow(state, poseStack, collector);
    }

    private void submitWinch(PendulumRenderState state, PoseStack poseStack, SubmitNodeCollector collector, int light)
    {
        poseStack.pushPose();
        poseStack.translate(state.anchorX, state.anchorY, state.anchorZ);
        poseStack.rotate(Axis.YP.rotation(state.winchYaw));
        poseStack.scale(-1, -1, 1);
        collector.submitModelPart(hangers, poseStack, WINCH_TYPE, light, OverlayTexture.NO_OVERLAY, null);
        // The drum turns about its own middle, 3 pixels over the point the chain leaves it
        poseStack.translate(0, -3 / 16F, 0);
        poseStack.rotate(Axis.XP.rotation(state.drum));
        poseStack.translate(0, 3 / 16F, 0);
        collector.submitModelPart(drum, poseStack, WINCH_TYPE, light, OverlayTexture.NO_OVERLAY, null);
        poseStack.popPose();
    }

    /** Two crossed strips of chain from the top of its shackle, where its body leans from, to the winch. */
    private static void submitChain(PendulumRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        submitChain(poseStack, collector, new Vec3(0, PendulumSwing.HEIGHT, 0), new Vec3(state.anchorX, state.anchorY, state.anchorZ), state.lightCoords);
    }

    /** Two crossed strips of chain between two points, as the Pendulum's own; Pendulum's Swing hangs its caster from one. */
    public static void submitChain(PoseStack poseStack, SubmitNodeCollector collector, Vec3 from, Vec3 to, int light)
    {
        var along = to.subtract(from);
        double length = along.length();
        if (length < 0.05)
            return;
        var direction = along.scale(1 / length);
        var helper = Math.abs(direction.z) < 0.9 ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        var first = direction.cross(helper).normalize().scale(CHAIN_HALF);
        var second = direction.cross(first).normalize().scale(CHAIN_HALF);
        collector.submitCustomGeometry(poseStack, CHAIN_TYPE, (pose, buffer) ->
        {
            for (double start = 0; start < length; start += 1)
            {
                double end = Math.min(length, start + 1);
                var a = from.add(direction.scale(start));
                var b = from.add(direction.scale(end));
                float v = (float) (end - start);
                strip(pose, buffer, a, b, first, 0, v, light);
                strip(pose, buffer, a, b, second, CHAIN_U, v, light);
            }
        });
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 side, float u, float v, int light)
    {
        var normal = side.normalize();
        vertex(pose, buffer, a.subtract(side), u, v, light, normal);
        vertex(pose, buffer, a.add(side), u + CHAIN_U, v, light, normal);
        vertex(pose, buffer, b.add(side), u + CHAIN_U, 0, light, normal);
        vertex(pose, buffer, b.subtract(side), u, 0, light, normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int light, Vec3 normal)
    {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static void submitShadow(PendulumRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        int color = ARGB.white(state.shadowAlpha);
        float x0 = state.shadowX - state.shadowHalfX, x1 = state.shadowX + state.shadowHalfX;
        float z0 = state.shadowZ - state.shadowHalfZ, z1 = state.shadowZ + state.shadowHalfZ;
        float y = state.shadowY;
        collector.submitCustomGeometry(poseStack, SHADOW_TYPE, (pose, buffer) ->
        {
            // Wound counter-clockwise seen from above, as vanilla's shadow is
            shadowVertex(pose, buffer, x0, y, z0, 0, 0, color);
            shadowVertex(pose, buffer, x0, y, z1, 0, 1, color);
            shadowVertex(pose, buffer, x1, y, z1, 1, 1, color);
            shadowVertex(pose, buffer, x1, y, z0, 1, 0, color);
        });
    }

    private static void shadowVertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
