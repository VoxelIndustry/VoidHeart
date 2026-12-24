package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.palatine.SocketWakeClient;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.palatine.SocketWake;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A kindled socket's light: its hollow filled from deep inside, laid additively just proud of each of its faces open to the air, mapped as the block's
 * own texture is so the light sits in the facets. Writes no depth, so it never hides what is behind it.
 */
public final class SocketWakeRender
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/palatine/socket_kindled.png");
    private static final RenderType TYPE = VoidHeartRenderTypes.radiant(TEXTURE);
    /** How far proud of the face the light lies, enough to clear it at the edge of reach. */
    private static final float PROUD = 0.01F;
    /** The light's strength at its brightest. */
    private static final float MOST = 1;
    /** Below this a socket's light is not drawn at all. */
    private static final float LEAST = 0.004F;

    private static int drawn;

    private SocketWakeRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(SocketWakeRender::collectSubmits);
    }

    /** How many sockets were drawn kindled last frame, for tests. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || SocketWakeClient.sockets().isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double seconds = GameClock.exact(minecraft.level.getGameTime(), partialTick) / 20;
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        for (var socket : SocketWakeClient.sockets())
        {
            float light = socket.light(partialTick);
            if (light < LEAST || socket.open == 0)
                continue;
            float alpha = MOST * light * (float) SocketWake.shimmer(seconds, Mth.murmurHash3Mixer((int) (socket.pos.asLong() ^ socket.pos.asLong() >>> 32)));
            int color = ARGB.white(Mth.clamp(alpha, 0, 1));
            int open = socket.open;
            poseStack.pushPose();
            // In double, then cast, so the faces don't jitter far from the world's origin
            poseStack.translate((float) (socket.pos.getX() - camera.x), (float) (socket.pos.getY() - camera.y), (float) (socket.pos.getZ() - camera.z));
            collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
            {
                for (var direction : Direction.values())
                {
                    if ((open & 1 << direction.ordinal()) != 0)
                        face(pose, buffer, direction, color);
                }
            });
            poseStack.popPose();
            drawn++;
        }
    }

    /** One face, its texture laid as a full cube's default face is, so the hollow matches the block's. */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Direction direction, int color)
    {
        vertex(pose, buffer, direction, 0, 1, color);
        vertex(pose, buffer, direction, 1, 1, color);
        vertex(pose, buffer, direction, 1, 0, color);
        vertex(pose, buffer, direction, 0, 0, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Direction direction, float u, float v, int color)
    {
        float x, y, z;
        switch (direction)
        {
            case NORTH ->
            {
                x = 1 - u;
                y = 1 - v;
                z = -PROUD;
            }
            case SOUTH ->
            {
                x = u;
                y = 1 - v;
                z = 1 + PROUD;
            }
            case WEST ->
            {
                x = -PROUD;
                y = 1 - v;
                z = u;
            }
            case EAST ->
            {
                x = 1 + PROUD;
                y = 1 - v;
                z = 1 - u;
            }
            case UP ->
            {
                x = u;
                y = 1 + PROUD;
                z = v;
            }
            default ->
            {
                x = u;
                y = -PROUD;
                z = 1 - v;
            }
        }
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }
}
