package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.joml.Vector4f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Shores' sky. The dimension holds vanilla's sun low over the west, with the sunset's band and a few faint stars (its type's attributes);
 * {@code MixinSkyRendererShores} turns that sky a quarter round so the sun stands over the southern sea, dims and warms it and leaves out the moon, and
 * {@code MixinAtmosphericFogClarity} warms the fog looking south rather than west. Here, beside the sun, a faint grey shape of three peaks stands in the
 * haze on the horizon, drawn like a far light that never comes nearer.
 * <p>
 * The shape is additive {@link VoidHeartRenderTypes#THRONE_LIGHT}, so it brightens the sky and band behind it a little rather than painting over them,
 * and the render distance's fog doesn't hide it; it follows the camera at a fixed bearing and height, and is a strip of {@link #COLUMNS} quads a frame.
 * <p>
 * At the Precentor's fall the haze parts on what the shape is ({@link ThroneVision}): it gathers over the shape in two banks that draw aside as the great
 * throne looms up behind them, until it stands close and huge over the sea, the sun just beside its west edge; then the banks draw together over it and
 * thin away on the shape come back. Its sheets come from {@code .claude/tools/shores_vision.lua}: the body blended over the sky and its light added
 * after, each shown texel by texel as their mask says the haze parts, laid on a grid of {@link #VISION_COLUMNS} by {@link #VISION_ROWS} quads over the
 * sky's round, and the banks over them, each a grid of {@link #HAZE_CELLS} squared; all of it only while the vision lasts.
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

    private static final Identifier VISION       = Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_vision.png");
    private static final Identifier VISION_LIGHT = Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_vision_glow.png");
    private static final Identifier VISION_MASK  = Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_vision_mask.png");
    private static final RenderType VISION_BODY  = VoidHeartRenderTypes.throneVision(VISION, VISION_MASK);
    private static final RenderType VISION_GLOW  = VoidHeartRenderTypes.throneVisionLight(VISION_LIGHT, VISION_MASK);
    private static final RenderType VISION_HAZE  = VoidHeartRenderTypes.throneVisionHaze(
            Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_vision_haze.png"));
    /** How much further east the throne stands at its closest than the shape, so the sun stays just clear of its west edge. */
    private static final double VISION_EAST    = Math.toRadians(29);
    /** How far each bank of haze reaches across the throne from its middle, in its half widths, how far past the middle they overlap while together,
     * how far aside they draw, and how far over its top they reach, in its heights. */
    private static final double HAZE_REACH     = 1.3;
    private static final double HAZE_OVERLAP   = 0.3;
    private static final double HAZE_ASIDE     = 1.25;
    private static final double HAZE_OVER      = 1.1;
    private static final int    HAZE_CELLS     = 8;
    /** The grid its sheets are laid on over the sky's round. */
    private static final int    VISION_COLUMNS = 32;
    private static final int    VISION_ROWS    = 16;
    /** How far off it is drawn, as a share of the far plane: past all the land that is drawn, so the land hides it, and short of the plane. */
    private static final double VISION_REACH   = 0.5;
    /** How its light breathes while it stands: two slow swells out of step, so it never pulses evenly. */
    private static final float  BREATH         = 0.18F;
    private static final double BREATH_SLOW    = 2 * Math.PI / 97;
    private static final double BREATH_SLOWER  = 2 * Math.PI / 151;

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
        var level = Minecraft.getInstance().level;
        double time = level.getGameTime() + context.levelState().worldPartialTicks;
        long from = ShoresClient.times().visionFrom();
        float far = ThroneVision.farShape(from, time);
        submitVision(context, from, time);
        if (far <= 0)
            return;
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
                corner(pose, buffer, u1, FOOT + top1 * HEIGHT, ARGB.color((int) Math.round(ALPHA * far * Math.min(1, top1 * 2)), COLOR));
                corner(pose, buffer, u0, FOOT + top0 * HEIGHT, ARGB.color((int) Math.round(ALPHA * far * Math.min(1, top0 * 2)), COLOR));
            }
        });
    }

    /** The throne in the vision, grown from the shape's place and size, its body and then its light, and the haze's banks over it. */
    private static void submitVision(LevelRenderContext context, long from, double time)
    {
        float parted = ThroneVision.parted(from, time);
        float haze = ThroneVision.haze(from, time);
        if (parted <= 0 && haze <= 0)
            return;
        float scale = ThroneVision.scale(from, time);
        double grown = (scale - 1) / (ThroneVision.FULL - 1);
        double bearing = BEARING + VISION_EAST * grown;
        double half = WIDTH * scale / 2;
        double height = HEIGHT * scale;
        double distance = Math.min(DISTANCE, context.levelState().cameraRenderState.depthFar * VISION_REACH);
        var collector = context.submitNodeCollector();
        if (parted > 0)
        {
            int alpha = Math.round(parted * 255);
            float breath = (float) (1 - BREATH * (0.5 + 0.25 * Math.sin(time * BREATH_SLOW) + 0.25 * Math.sin(time * BREATH_SLOWER + 1.3)));
            int body = ARGB.color(alpha, 0xFFFFFF);
            int light = ARGB.color(alpha, ARGB.colorFromFloat(1, breath, breath, breath) & 0xFFFFFF);
            var sheet = new Sheet(bearing, half, -1, 1, FOOT, height, distance, VISION_COLUMNS, VISION_ROWS, false);
            collector.submitCustomGeometry(context.poseStack(), VISION_BODY, (pose, buffer) -> sheet.emit(pose, buffer, body));
            collector.submitCustomGeometry(context.poseStack(), VISION_GLOW, (pose, buffer) -> sheet.emit(pose, buffer, light));
        }
        if (haze > 0)
        {
            double aside = ThroneVision.apart(from, time) * HAZE_ASIDE;
            int color = ARGB.color(Math.round(haze * 255), 0xFFFFFF);
            var east = new Sheet(bearing, half, -HAZE_REACH - aside, HAZE_OVERLAP - aside, FOOT, height * HAZE_OVER, distance, HAZE_CELLS, HAZE_CELLS, false);
            var west = new Sheet(bearing, half, -HAZE_OVERLAP + aside, HAZE_REACH + aside, FOOT, height * HAZE_OVER, distance, HAZE_CELLS, HAZE_CELLS, true);
            collector.submitCustomGeometry(context.poseStack(), VISION_HAZE, (pose, buffer) ->
            {
                east.emit(pose, buffer, color);
                west.emit(pose, buffer, color);
            });
        }
    }

    /**
     * A sheet over the sky's round: across from {@code from} to {@code to}, in half widths either side of a bearing, with -1 to the east as the strand
     * faces south; up from an elevation by a height; its texture flipped across for a bank on the west side, whose torn edge must face the middle too.
     */
    private record Sheet(double bearing, double half, double from, double to, double foot, double height, double distance, int columns, int rows,
                         boolean flip)
    {
        void emit(PoseStack.Pose pose, VertexConsumer buffer, int color)
        {
            for (int column = 0; column < columns; column++)
                for (int row = 0; row < rows; row++)
                {
                    point(pose, buffer, column, row, color);
                    point(pose, buffer, column, row + 1, color);
                    point(pose, buffer, column + 1, row + 1, color);
                    point(pose, buffer, column + 1, row, color);
                }
        }

        private void point(PoseStack.Pose pose, VertexConsumer buffer, int column, int row, int color)
        {
            float u = column / (float) columns;
            float v = row / (float) rows;
            double across = from + (to - from) * u;
            double along = bearing - across * half;
            double elevation = foot + (1 - v) * height;
            double flat = Math.cos(elevation) * distance;
            buffer.addVertex(pose, (float) (Math.sin(along) * flat), (float) (Math.sin(elevation) * distance), (float) (Math.cos(along) * flat))
                    .setColor(color)
                    .setUv(flip ? 1 - u : u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT)
                    .setNormal(pose, 0, 0, -1);
        }
    }

    /** A point of the shape, at a place across it and an elevation, as far off the camera as it is drawn. */
    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, double u, double elevation, int color)
    {
        double bearing = BEARING + u * WIDTH / 2;
        double flat = Math.cos(elevation) * DISTANCE;
        buffer.addVertex(pose, (float) (Math.sin(bearing) * flat), (float) (Math.sin(elevation) * DISTANCE), (float) (Math.cos(bearing) * flat)).setColor(color);
    }
}
