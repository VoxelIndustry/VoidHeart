package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.palatine.LampWakeClient;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.palatine.SocketWake;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A kindled lamp: its body drawn again lit, a solid shell just proud of its glass, since the glass is drawn after it and would put out any light laid on
 * it, and a soft halo round it, additive and writing no depth. The shell comes up out of the glass's own black.
 */
public final class LampWakeRender
{
    private static final RenderType BODY = RenderTypes.beaconBeam(Identifier.fromNamespaceAndPath(MODID, "textures/block/palatine/lamp_kindled.png"), false);
    /** How far proud of the glass the lit body lies, enough to clear it at the edge of reach. */
    private static final float PROUD = 0.02F;
    /** Half the body's width, from the middle of its middle block. */
    private static final float HALF = 1.5F;
    private static final float[] HALO_RADII = { 0, 1.5F, 2.6F, 4.5F };
    private static final float[] HALO = { 0.34F, 0.24F, 0.08F, 0 };
    private static final int HALO_COLOR = 0x2E966B;
    /** Below this a lamp's light is not drawn at all. */
    private static final float LEAST = 0.02F;

    private static int drawn;

    private record Lit(float x, float y, float z, float light)
    {
    }

    private LampWakeRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(LampWakeRender::collectSubmits);
    }

    /** How many lamps were drawn kindled last frame, for tests. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || LampWakeClient.lamps().isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double seconds = GameClock.exact(minecraft.level.getGameTime(), partialTick) / 20;
        var lit = new ArrayList<Lit>();
        for (var lamp : LampWakeClient.lamps())
        {
            float light = lamp.light(partialTick);
            if (light < LEAST)
                continue;
            long seed = lamp.middle.asLong();
            light *= (float) SocketWake.shimmer(seconds, Mth.murmurHash3Mixer((int) (seed ^ seed >>> 32)));
            // In double, then cast, so they don't jitter far from the world's origin
            lit.add(new Lit((float) (lamp.middle.getX() + 0.5 - camera.x), (float) (lamp.middle.getY() + 0.5 - camera.y),
                    (float) (lamp.middle.getZ() + 0.5 - camera.z), light));
        }
        drawn = lit.size();
        if (lit.isEmpty())
            return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), BODY, (pose, buffer) ->
        {
            for (var lamp : lit)
                body(pose, buffer, lamp);
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var lamp : lit)
            {
                var strength = new float[HALO.length];
                for (int ring = 0; ring < strength.length; ring++)
                    strength[ring] = HALO[ring] * lamp.light();
                SoftGlow.draw(pose, buffer, lamp.x(), lamp.y(), lamp.z(), HALO_RADII, strength, HALO_COLOR);
            }
        });
    }

    /** The body's four sides and its underside; its cap covers its top. */
    private static void body(PoseStack.Pose pose, VertexConsumer buffer, Lit lamp)
    {
        int color = ARGB.colorFromFloat(1, lamp.light(), lamp.light(), lamp.light());
        float h = HALF;
        float p = HALF + PROUD;
        // Each face's corners counter-clockwise seen from outside, from its top left down
        face(pose, buffer, lamp, color, new float[] { h, h, -p, h, -h, -p, -h, -h, -p, -h, h, -p }, 0, 0, -1);
        face(pose, buffer, lamp, color, new float[] { -h, h, p, -h, -h, p, h, -h, p, h, h, p }, 0, 0, 1);
        face(pose, buffer, lamp, color, new float[] { -p, h, -h, -p, -h, -h, -p, -h, h, -p, h, h }, -1, 0, 0);
        face(pose, buffer, lamp, color, new float[] { p, h, h, p, -h, h, p, -h, -h, p, h, -h }, 1, 0, 0);
        face(pose, buffer, lamp, color, new float[] { -h, -p, h, -h, -p, -h, h, -p, -h, h, -p, h }, 0, -1, 0);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Lit lamp, int color, float[] at, float nx, float ny, float nz)
    {
        for (int corner = 0; corner < 4; corner++)
        {
            buffer.addVertex(pose, lamp.x() + at[corner * 3], lamp.y() + at[corner * 3 + 1], lamp.z() + at[corner * 3 + 2])
                    .setColor(color)
                    .setUv(corner < 2 ? 0 : 1, corner == 0 || corner == 3 ? 0 : 1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, nx, ny, nz);
        }
    }
}
