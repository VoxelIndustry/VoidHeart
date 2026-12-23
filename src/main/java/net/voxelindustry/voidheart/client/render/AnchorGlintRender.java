package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorGlints;
import net.voxelindustry.voidheart.client.util.MathUtil;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Awake Old Anchors glint over the land: a dim pale point above the cap that keeps a few pixels on screen however far it is, throwing a
 * short cross flare every few seconds. Something shining over there, not a beacon nor a waypoint. Past the land the client has loaded,
 * the point is drawn at the edge of it in the anchor's direction, where nothing stands to hide it.
 */
public final class AnchorGlintRender
{
    private static final Identifier POINT_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_point.png");
    private static final Identifier FLARE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_flare.png");
    private static final Identifier TINT_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_tint.png");

    private static final RenderType POINT_TYPE = VoidHeartRenderTypes.radiant(POINT_TEXTURE);
    private static final RenderType FLARE_TYPE = VoidHeartRenderTypes.radiant(FLARE_TEXTURE);
    private static final RenderType TINT_TYPE  = VoidHeartRenderTypes.tint(TINT_TEXTURE);

    /** Above the lower block, the top of the cap. */
    private static final double CAP_HEIGHT = 2.35;
    /** Half the sprite's side per block of distance, so the point holds its size on screen. */
    private static final float ANGULAR_HALF_SIZE = 0.018F;
    /** Half the sprite's side up close, about the cap's own width. */
    private static final float MIN_HALF_SIZE = 0.3F;
    /** The share of the loaded land's radius past which the point is drawn at its edge. */
    private static final double PIN_SHARE = 0.8;
    private static final double MIN_PIN = 32;

    private static final float POINT_ALPHA = 0.75F;
    private static final float TINT_ALPHA = 0.55F;
    private static final float SHIMMER = 0.15F;
    private static final float SHIMMER_SPEED = 0.23F;

    private static final int FLARE_MIN_INTERVAL = 60;
    private static final int FLARE_INTERVAL_SPREAD = 60;
    private static final int FLARE_TICKS = 10;
    /** The flare grows and fades in whole steps, never smoothly. */
    private static final float[] FLARE_SCALE = { 1.4F, 2.0F, 2.4F };
    private static final float[] FLARE_ALPHA = { 0.9F, 0.6F, 0.3F };

    private static volatile List<AnchorGlints.Glint> glints = List.of();

    private AnchorGlintRender()
    {
    }

    public static void receive(AnchorGlints.Payload payload, ClientPlayNetworking.Context context)
    {
        glints = payload.glints();
    }

    public static void clear()
    {
        glints = List.of();
    }

    public static List<AnchorGlints.Glint> glints()
    {
        return glints;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var current = glints;
        var minecraft = Minecraft.getInstance();
        if (current.isEmpty() || minecraft.level == null || minecraft.level.dimension() != Level.OVERWORLD)
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState;
        double time = GameClock.exact(minecraft.level.getGameTime(), levelState.worldPartialTicks);
        double pin = Math.max(MIN_PIN, minecraft.options.getEffectiveRenderDistance() * 16 * PIN_SHARE);
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();

        for (var glint : current)
        {
            var target = new Vec3(glint.x() + 0.5, glint.y() + CAP_HEIGHT, glint.z() + 0.5);
            var offset = target.subtract(camera.pos);
            double distance = offset.length();
            if (distance > AnchorGlints.RANGE + 16)
                continue;
            double shown = Math.min(distance, pin);
            if (distance > pin)
                offset = offset.scale(pin / distance);

            int seed = Mth.murmurHash3Mixer(glint.x() * 31 + glint.z());
            float half = Math.max(MIN_HALF_SIZE, (float) shown * ANGULAR_HALF_SIZE);
            float shimmer = 1 - SHIMMER + SHIMMER * Mth.sin(time * SHIMMER_SPEED + (seed & 0xFF));

            poseStack.pushPose();
            poseStack.translate(offset.x, offset.y, offset.z);
            // Since 26.1 the camera orientation faces the other way, so sprites turn round Y to face it
            poseStack.rotate(camera.orientation);
            poseStack.rotate(MathUtil.quatFromAngleDegrees(180, MathUtil.POSITIVE_Y));

            submit(collector, poseStack, TINT_TYPE, half * 1.1F, TINT_ALPHA);
            submit(collector, poseStack, POINT_TYPE, half, POINT_ALPHA * shimmer);

            int interval = FLARE_MIN_INTERVAL + Math.floorMod(seed >> 8, FLARE_INTERVAL_SPREAD);
            int since = (int) Math.floorMod((long) time + (seed >>> 16), interval);
            if (since < FLARE_TICKS)
            {
                int step = since * FLARE_SCALE.length / FLARE_TICKS;
                submit(collector, poseStack, FLARE_TYPE, half * FLARE_SCALE[step], FLARE_ALPHA[step]);
            }
            poseStack.popPose();
        }
    }

    private static void submit(net.minecraft.client.renderer.SubmitNodeCollector collector, PoseStack poseStack, RenderType type, float half, float alpha)
    {
        int color = ARGB.white(alpha);
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> quad(pose, buffer, half, color));
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float half, int color)
    {
        vertex(pose, buffer, -half, -half, 0, 1, color);
        vertex(pose, buffer, half, -half, 1, 1, color);
        vertex(pose, buffer, half, half, 1, 0, color);
        vertex(pose, buffer, -half, half, 0, 0, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, 0)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 0, 1);
    }
}
