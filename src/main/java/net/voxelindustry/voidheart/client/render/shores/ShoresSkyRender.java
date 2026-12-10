package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector4f;

/**
 * The Shores' sky. The dimension holds vanilla's sun low over the west, with the sunset's band and a few faint stars (its type's attributes);
 * {@code MixinSkyRendererShores} turns that sky a quarter round so the sun stands over the southern sea, dims and warms it and leaves out the moon, and
 * {@code MixinAtmosphericFogClarity} warms the fog looking south rather than west. Here, beside the sun, a faint grey shape of three peaks stands in the
 * haze on the horizon, drawn like a far light that never comes nearer.
 * <p>
 * The shape is additive {@link VoidHeartRenderTypes#THRONE_LIGHT}, so it brightens the sky and band behind it a little rather than painting over them,
 * and the render distance's fog doesn't hide it; it follows the camera at a fixed bearing and height, and is a strip of {@link #COLUMNS} quads a frame.
 */
@Environment(EnvType.CLIENT)
public final class ShoresSkyRender
{
    /** How far round the sky is turned, so vanilla's west is the Shores' south. */
    public static final float TURN       = (float) (Math.PI / 2);
    /** The sun's colour and how much of its light is left. */
    private static final float SUN_RED   = 1F;
    private static final float SUN_GREEN = 0.62F;
    private static final float SUN_BLUE  = 0.44F;
    private static final float SUN_DIM   = 0.55F;
    /** How much of the sunset's colour the fog takes looking toward the sun, against vanilla's. */
    public static final float FOG_TOWARD_SUN = 0.45F;

    /** Where the shape stands: its bearing east of due south, how far off it is drawn, how wide and tall it spans and where its foot is, in degrees. */
    private static final double BEARING   = Math.toRadians(15);
    private static final double DISTANCE  = 700;
    private static final double WIDTH     = Math.toRadians(14);
    private static final double HEIGHT    = Math.toRadians(7.5);
    private static final double FOOT      = Math.toRadians(-1.2);
    private static final int    COLUMNS   = 72;
    /** The peaks across the shape, from -1 to 1, with each one's height and half width as shares of the shape's, and the plinth they rise from. */
    private static final double[][] PEAKS = { { -0.5, 0.66, 0.2 }, { 0, 1, 0.24 }, { 0.5, 0.66, 0.2 } };
    private static final double PLINTH    = 0.3;
    private static final double SHOULDER  = 0.78;
    /** How bright its top edge glows, out of 255, fading to nothing at its foot in the haze. */
    private static final int    ALPHA     = 30;
    private static final int    COLOR     = 0xA8A2B4;

    private ShoresSkyRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ShoresSkyRender::collectSubmits);
    }

    public static boolean inShores()
    {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension() == VoidShores.WORLD_KEY;
    }

    /** The sun's colour modulator, warmed and dimmed. */
    public static Vector4f sunColor(Vector4f color)
    {
        return new Vector4f(color.x() * SUN_RED * SUN_DIM, color.y() * SUN_GREEN * SUN_DIM, color.z() * SUN_BLUE * SUN_DIM, color.w() * SUN_DIM);
    }

    /** The shape's height at a place across it, from -1 to 1, as a share of its full height. */
    static double profile(double u)
    {
        double height = 0;
        for (var peak : PEAKS)
        {
            double off = Math.abs(u - peak[0]) / peak[2];
            if (off < 1)
                height = Math.max(height, peak[1] * Math.pow(1 - off, 0.85));
        }
        double shoulder = Math.abs(u) < SHOULDER ? 1 : Math.max(0, 1 - (Math.abs(u) - SHOULDER) / (1 - SHOULDER));
        return Math.max(height, PLINTH * shoulder);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        if (!inShores())
            return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.THRONE_LIGHT, (pose, buffer) ->
        {
            int clear = COLOR & 0xFFFFFF;
            for (int i = 0; i < COLUMNS; i++)
            {
                double u0 = -1 + 2.0 * i / COLUMNS;
                double u1 = -1 + 2.0 * (i + 1) / COLUMNS;
                double top0 = profile(u0);
                double top1 = profile(u1);
                if (top0 <= 0 && top1 <= 0)
                    continue;
                corner(pose, buffer, u0, FOOT, clear);
                corner(pose, buffer, u1, FOOT, clear);
                corner(pose, buffer, u1, FOOT + top1 * HEIGHT, ARGB.color((int) Math.round(ALPHA * Math.min(1, top1 * 2)), COLOR));
                corner(pose, buffer, u0, FOOT + top0 * HEIGHT, ARGB.color((int) Math.round(ALPHA * Math.min(1, top0 * 2)), COLOR));
            }
        });
    }

    /** A point of the shape, at a place across it and an elevation, as far off the camera as it is drawn. */
    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, double u, double elevation, int color)
    {
        double bearing = BEARING + u * WIDTH / 2;
        double flat = Math.cos(elevation) * DISTANCE;
        buffer.addVertex(pose, (float) (Math.sin(bearing) * flat), (float) (Math.sin(elevation) * DISTANCE), (float) (Math.cos(bearing) * flat)).setColor(color);
    }
}
