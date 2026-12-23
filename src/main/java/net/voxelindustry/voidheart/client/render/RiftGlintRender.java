package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.client.util.MathUtil;
import net.voxelindustry.voidheart.common.content.armillary.RiftGlints;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The rift back out of a dungeon or the Daedalus glints over the walls between, in its theme's colour, as an awake anchor glints over the land:
 * a point that holds a few pixels on screen however far it is, and a cross flare that comes faster as the connection runs out. Faint behind
 * walls, bright in sight, and gone up close, where the rift itself shows.
 */
public final class RiftGlintRender
{
    private static final Identifier POINT_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_point.png");
    private static final Identifier FLARE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/misc/anchor_glint_flare.png");

    private static final RenderType POINT_TYPE         = VoidHeartRenderTypes.radiant(POINT_TEXTURE);
    private static final RenderType POINT_THROUGH_TYPE = VoidHeartRenderTypes.radiantThrough(POINT_TEXTURE);
    private static final RenderType FLARE_TYPE         = VoidHeartRenderTypes.radiant(FLARE_TEXTURE);
    private static final RenderType FLARE_THROUGH_TYPE = VoidHeartRenderTypes.radiantThrough(FLARE_TEXTURE);

    /** Above the rift's block, clear of the rift's own sphere. */
    private static final double HOVER = 1.6;
    private static final float  ANGULAR_HALF_SIZE = 0.04F;
    private static final float  MIN_HALF_SIZE     = 0.4F;
    private static final double PIN_SHARE = 0.8;
    private static final double MIN_PIN   = 32;
    /** The glint is pinned inside this share of the place's own fog, so a rift far off across a Daedalus district isn't fogged out. */
    private static final double FOG_PIN_SHARE = 0.6;
    private static final double MIN_FOG_PIN   = 12;

    /** Within this distance the glint is gone, the rift being in plain view; it grows back over the next stretch. */
    private static final double HIDE_NEAR = 6;
    private static final double FADE_SPAN = 6;

    private static final float POINT_ALPHA   = 1F;
    /** What shows of the glint through walls, against what shows in sight. */
    private static final float THROUGH_SHARE = 0.7F;
    /** Lifts the theme's colour toward white, so dark themes still glint. */
    private static final float WHITEN        = 0.35F;
    private static final float SHIMMER       = 0.15F;
    private static final float SHIMMER_SPEED = 0.23F;

    /** Ticks between flares with the connection whole, and with it all but spent. */
    private static final int     CALM_INTERVAL   = 80;
    private static final int     URGENT_INTERVAL = 16;
    private static final int     FLARE_TICKS     = 10;
    private static final float[] FLARE_SCALE     = { 1.4F, 2.0F, 2.4F };
    private static final float[] FLARE_ALPHA     = { 0.9F, 0.6F, 0.3F };

    private static volatile RiftGlints.@Nullable Glint glint;

    private RiftGlintRender()
    {
    }

    public static void receive(RiftGlints.Payload payload, ClientPlayNetworking.Context context)
    {
        glint = payload.glint().orElse(null);
    }

    public static void clear()
    {
        glint = null;
    }

    public static RiftGlints.@Nullable Glint current()
    {
        return glint;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var current = glint;
        var minecraft = Minecraft.getInstance();
        if (current == null || minecraft.level == null)
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState;
        var target = new Vec3(current.x() + 0.5, current.y() + 0.5 + HOVER, current.z() + 0.5);
        var offset = target.subtract(camera.pos);
        double distance = offset.length();
        float presence = (float) Mth.clamp((distance - HIDE_NEAR) / FADE_SPAN, 0, 1);
        if (presence <= 0)
            return;

        double pin = Math.max(MIN_PIN, minecraft.options.getEffectiveRenderDistance() * 16 * PIN_SHARE);
        float fogEnd = minecraft.gameRenderer.mainCamera().attributeProbe().getValue(EnvironmentAttributes.FOG_END_DISTANCE, levelState.worldPartialTicks);
        pin = Math.min(pin, Math.max(MIN_FOG_PIN, fogEnd * FOG_PIN_SHARE));
        double shown = Math.min(distance, pin);
        if (distance > pin)
            offset = offset.scale(pin / distance);

        double time = GameClock.exact(minecraft.level.getGameTime(), levelState.worldPartialTicks);
        float half = Math.max(MIN_HALF_SIZE, (float) shown * ANGULAR_HALF_SIZE);
        float shimmer = 1 - SHIMMER + SHIMMER * Mth.sin(time * SHIMMER_SPEED);
        int rgb = ARGB.srgbLerp(WHITEN, ArmillaryRiftRender.colorAt(minecraft.level, new BlockPos(current.x(), current.y(), current.z())), 0xFFFFFF);

        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        poseStack.pushPose();
        poseStack.translate(offset.x, offset.y, offset.z);
        // Since 26.1 the camera orientation faces the other way, so sprites turn round Y to face it
        poseStack.rotate(camera.orientation);
        poseStack.rotate(MathUtil.quatFromAngleDegrees(180, MathUtil.POSITIVE_Y));

        float point = POINT_ALPHA * shimmer * presence;
        submit(collector, poseStack, POINT_TYPE, half, rgb, point);
        submit(collector, poseStack, POINT_THROUGH_TYPE, half, rgb, point * THROUGH_SHARE);

        int interval = Math.round(Mth.lerp(current.leftShare(), URGENT_INTERVAL, CALM_INTERVAL));
        int since = (int) Math.floorMod((long) time, Math.max(FLARE_TICKS + 1, interval));
        if (since < FLARE_TICKS)
        {
            int step = since * FLARE_SCALE.length / FLARE_TICKS;
            float flare = FLARE_ALPHA[step] * presence;
            submit(collector, poseStack, FLARE_TYPE, half * FLARE_SCALE[step], rgb, flare);
            submit(collector, poseStack, FLARE_THROUGH_TYPE, half * FLARE_SCALE[step], rgb, flare * THROUGH_SHARE);
        }
        poseStack.popPose();
    }

    private static void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType type, float half, int rgb, float alpha)
    {
        int color = ARGB.color(Math.round(alpha * 255), rgb);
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
