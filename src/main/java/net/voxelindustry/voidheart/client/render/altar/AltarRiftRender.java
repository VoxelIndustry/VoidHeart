package net.voxelindustry.voidheart.client.render.altar;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.math.Bezier;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.VoidAltarRenderState;
import net.voxelindustry.voidheart.common.content.altar.AltarRibbon;
import net.voxelindustry.voidheart.common.content.altar.AltarStreams;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tear a void altar opens over itself for a rite, see {@link RiftTimeline} for how it opens and closes and {@link RiftShape} for its outline.
 * <p>
 * It is built in depth like the Klein Star: the void inside it, its edge and its rim are solid, writing depth, so the offerings streaming into it vanish
 * behind it; light is added over the edge and rim, and as a frayed halo around them, so the glow keeps its hue on the dark pixels under it against a
 * bright sky. The streams and the pour are built the same way, a dark body with light laid over and around it. It faces the
 * camera, a hole in the air that looks the same from every side. Offerings rise into it along curving streams from the pillars and skulls, it pours a
 * thin stream down into the catalyst, and it closes in a flash that throws a ring across the floor.
 * <p>
 * Render types. The void is {@link RenderTypes#entityCutout}, opaque at full light. Edge, rim, halo, streams, pour, flash and ring are
 * {@link VoidHeartRenderTypes#radiant}, never writing depth, so their layers add in any order without flicker. A tinted sheath blended under the glow
 * was drawn after it and greyed it, so the dark under the glow is solid instead, drawn with the opaque pass before any light. The glow lies
 * {@value #LAYER_GAP} before the solid plane so it never ties with it in the depth test.
 * <p>
 * Per frame, worked out while extracting and only emitted when submitting: about 30 rows of runs for the tear, up to a few hundred quads in all, two
 * streams of {@value #RIBBON_SEGMENTS} segments, a pour of about fifteen and a ring of {@value #RING_SEGMENTS}.
 */
public final class AltarRiftRender
{
    private static final Identifier CORE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/altar_rift_core.png");
    private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/altar_rift_glow.png");

    private static final RenderType CORE_TYPE   = RenderTypes.entityCutout(CORE_TEXTURE);
    private static final RenderType GLOW_TYPE   = VoidHeartRenderTypes.radiant(GLOW_TEXTURE);

    private static final float PIXEL     = 1 / 16F;
    private static final float LAYER_GAP = 0.004F;

    // The core texture holds this many frames, one above the other, each shown this many ticks
    private static final int CORE_FRAMES      = 4;
    private static final int CORE_FRAME_TICKS = 5;

    public static final int  RIFT_COLOR       = 0x5EF2A6;
    public static final int  EXPERIENCE_COLOR = 0xB8F25E;
    private static final int WHITE            = 0xFFFFFF;

    // How far toward white each layer's color goes, and its alpha
    private static final float EDGE_WHITENESS = 0.55F;
    private static final int   EDGE_ALPHA     = 255;
    private static final int   RIM_ALPHA      = 200;
    private static final int   HALO_ALPHA     = 60;

    // Streams: segments, pixels wide, ticks to reach the rift and to draw back into it, and the pulses running up them
    private static final int   RIBBON_SEGMENTS    = 24;
    private static final float RIBBON_BODY        = PIXEL;
    private static final float RIBBON_WIDTH       = 3 * PIXEL;
    // A stream stops short of the rift's middle so it doesn't lie across the void, fading out over its last stretch
    private static final float RIBBON_END         = 0.86F;
    private static final float RIBBON_FADE_FROM   = 0.68F;
    private static final float RIBBON_FORM_TICKS  = 10;
    private static final float RIBBON_DRAW_TICKS  = VoidAltarTile.RIBBON_LINGER_TICKS;
    private static final float RIBBON_PULSES      = 7;
    private static final float RIBBON_PULSE_SPEED = 0.35F;
    private static final float RIBBON_SOURCE_FADE = 0.35F;
    private static final float RIBBON_WHITENESS   = 0.3F;

    // The pour into the catalyst: where it ends, its width, and how fast its pattern falls
    private static final float POUR_BOTTOM       = 1 + 7 / 16F;
    private static final float POUR_BODY       = PIXEL;
    private static final float POUR_WIDTH      = 3 * PIXEL;
    private static final float POUR_FALL_SPEED = 0.6F;

    // The flash it closes in, in pixels, and the ring thrown across the floor
    private static final int   FLASH_REACH     = 12;
    private static final float FLASH_WHITENESS = 0.5F;
    // Its alpha as it fades from 1, a step at a time
    private static final int[] FLASH_ALPHAS    = {255, 190, 110};
    private static final int   RING_SEGMENTS = 64;
    private static final float RING_FROM     = 0.9F;
    private static final float RING_TO       = 4.3F;
    private static final float RING_WIDTH    = 2 * PIXEL;
    private static final float RING_LIFT     = 0.03F;
    private static final float RING_WHITENESS = 0.35F;
    // Its alpha as it spreads, a step at a time, and the brightness a piece needs to be drawn at all
    private static final int[] RING_ALPHAS    = {230, 150, 70};
    private static final int   RING_MIN_LIT   = 120;

    // The three flat steps of light a pulse picks between, and of every ten pulses how many take the brightest and the middle step
    private static final int[] PULSE_ALPHAS = {255, 170, 105};
    private static final int   PULSE_BRIGHT = 3;
    private static final int   PULSE_MIDDLE = 7;

    private static final RiftShape SHAPE = new RiftShape();

    private AltarRiftRender()
    {
    }

    /**
     * Reads the altar's rite into the state: the tear's pixels, and the streams, pour and ring placed around the camera.
     *
     * @param facing the camera's orientation, which the tear will be turned by
     */
    public static void extract(VoidAltarTile altar, VoidAltarRenderState state, float partialTicks, Vec3 camera, Quaternionfc facing)
    {
        float time = state.worldTime;
        long now = altar.getLevel().getGameTime();
        boolean crafting = altar.isCrafting();
        float warm = altar.getWarmProgress() + (crafting && altar.getWarmProgress() < VoidAltarTile.WARMING_TIME ? partialTicks : 0);
        float cool = altar.getCoolProgress() > 0 ? Math.max(altar.getCoolProgress() - partialTicks, 0.001F) : 0;
        float sinceSwallow = altar.getSwallowedAt() < 0 ? -1 : now - altar.getSwallowedAt() + partialTicks;
        float sinceClosed = altar.getClosedAt() < 0 ? -1 : now - altar.getClosedAt() + partialTicks;

        var pose = RiftTimeline.pose(warm, cool, crafting, time, sinceSwallow, sinceClosed);
        // The rite's hue, held through its closing, flash and ring after the rite itself has ended
        var aspect = altar.getRiteAspect();
        int color = aspect == null ? RIFT_COLOR : VoidBeamRender.aspectColor(aspect);
        extractRift(state, pose, state.seed, time, color);

        state.riftGlow.clear();
        state.riftSolid.clear();
        var origin = altar.getBlockPos();
        var eye = new Vector3f((float) (camera.x - origin.getX()), (float) (camera.y - origin.getY()), (float) (camera.z - origin.getZ()));

        for (var ribbon : altar.getRibbons())
            ribbon(state, ribbon, origin.getX(), origin.getY(), origin.getZ(), eye, now + partialTicks, time);
        if (pose.visible() && pose.pour() > 0)
            pour(state, pose, eye, facing, time, color);
        if (pose.ring() >= 0)
            ring(state, pose.ring(), color);
    }

    /**
     * Lays the tear out for the given pose, for an altar in the world or one shown in a research scene.
     */
    public static void extractRift(VoidAltarRenderState state, RiftTimeline.Pose pose, long seed, float time, int color)
    {
        state.riftPose = pose;
        state.riftColor = color;
        state.riftFrame = Math.floorMod((int) (time / CORE_FRAME_TICKS), CORE_FRAMES);
        state.riftRuns.clear();
        if (!pose.visible())
            return;
        SHAPE.build(seed, time, pose.length(), pose.open(), pose.halo());
        SHAPE.runs((kind, fromX, toX, y) ->
        {
            state.riftRuns.add(kind);
            state.riftRuns.add(fromX);
            state.riftRuns.add(toX);
            state.riftRuns.add(y);
        });
    }

    /**
     * Draws the tear and its flash, turned to face along the given rotation's +Z.
     */
    public static void submitRift(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, Quaternionfc facing)
    {
        var pose = state.riftPose;
        if (pose == null || (state.riftRuns.isEmpty() && pose.flash() <= 0))
            return;

        poseStack.pushPose();
        poseStack.translate(0.5, AltarStreams.RIFT_HEIGHT, 0.5);
        poseStack.rotate(facing);

        var runs = state.riftRuns;
        int frame = state.riftFrame;
        int color = state.riftColor;
        float glow = pose.glow();
        int edge = ARGB.color(Math.min(255, Math.round(EDGE_ALPHA * glow)),
                ARGB.srgbLerp(Math.min(1, EDGE_WHITENESS + (glow - 1) * 0.5F), color, WHITE));
        int rim = ARGB.color(Math.min(255, Math.round(RIM_ALPHA * glow)), color);
        int halo = ARGB.color(Math.min(255, Math.round(HALO_ALPHA * glow)), color);

        if (!runs.isEmpty())
        {
            collector.submitCustomGeometry(poseStack, CORE_TYPE, (matrix, buffer) ->
            {
                for (int i = 0; i < runs.size(); i += 4)
                {
                    if (runs.getInt(i) != RiftShape.HALO)
                        run(matrix, buffer, runs.getInt(i + 1), runs.getInt(i + 2), runs.getInt(i + 3), 0, 0xFFFFFFFF, frame, CORE_FRAMES);
                }
            });
        }
        collector.submitCustomGeometry(poseStack, GLOW_TYPE, (matrix, buffer) ->
        {
            for (int i = 0; i < runs.size(); i += 4)
            {
                byte kind = (byte) runs.getInt(i);
                if (kind == RiftShape.CORE)
                    continue;
                int tint = kind == RiftShape.EDGE ? edge : kind == RiftShape.RIM ? rim : halo;
                run(matrix, buffer, runs.getInt(i + 1), runs.getInt(i + 2), runs.getInt(i + 3), LAYER_GAP, tint, 0, 1);
            }
            if (pose.flash() > 0)
                flash(matrix, buffer, pose.flash(), color);
        });

        poseStack.popPose();
    }

    /**
     * Draws the streams, pour and ring laid out in the world while extracting.
     */
    public static void submitWorld(VoidAltarRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var solid = state.riftSolid;
        var glow = state.riftGlow;
        if (!solid.isEmpty())
            collector.submitCustomGeometry(poseStack, CORE_TYPE, (matrix, buffer) -> emit(matrix, buffer, solid));
        if (!glow.isEmpty())
            collector.submitCustomGeometry(poseStack, GLOW_TYPE, (matrix, buffer) -> emit(matrix, buffer, glow));
    }

    /**
     * A run of one row of pixels, its texture taken from where it lies so neighbouring runs carry on the same grain.
     */
    private static void run(PoseStack.Pose matrix, VertexConsumer buffer, int fromX, int toX, int y, float z, int color, int frame, int frames)
    {
        float x0 = fromX * PIXEL;
        float x1 = toX * PIXEL;
        float y0 = y * PIXEL;
        float y1 = y0 + PIXEL;
        float u0 = Math.clamp((fromX + 8) / 16F, 0, 1);
        float u1 = Math.clamp((toX + 8) / 16F, 0, 1);
        int row = Math.floorMod(-y - 1, 16);
        float v0 = (frame * 16 + row) / (16F * frames);
        float v1 = (frame * 16 + row + 1) / (16F * frames);

        vertex(matrix, buffer, x0, y0, z, u0, v1, color, 0, 0, 1);
        vertex(matrix, buffer, x1, y0, z, u1, v1, color, 0, 0, 1);
        vertex(matrix, buffer, x1, y1, z, u1, v0, color, 0, 0, 1);
        vertex(matrix, buffer, x0, y1, z, u0, v0, color, 0, 0, 1);
    }

    /**
     * Light thrown out of the closing tear in four arms, longer up and down as the tear was. Each arm frays into loose pixels toward its end, so it
     * reads as the tear's light breaking out rather than a clean star.
     */
    private static void flash(PoseStack.Pose matrix, VertexConsumer buffer, float flash, int color)
    {
        int reach = Math.max(1, Math.round(FLASH_REACH * flash));
        int alpha = FLASH_ALPHAS[flash > 0.66F ? 0 : flash > 0.33F ? 1 : 2];
        int bright = ARGB.color(alpha, ARGB.srgbLerp(FLASH_WHITENESS, color, WHITE));
        int soft = ARGB.color(alpha * 2 / 3, color);
        float z = 2 * LAYER_GAP;

        rect(matrix, buffer, -2, -2, 2, 2, z, bright);
        for (int step = 2; step < reach * 3 / 2; step++)
        {
            float out = step / (reach * 1.5F);
            for (int side = 0; side < 4; side++)
            {
                boolean upright = side < 2;
                int sign = side % 2 == 0 ? 1 : -1;
                if (!upright && step >= reach)
                    continue;
                float along = upright ? out : step / (float) reach;
                // Solid near the middle, then fewer pixels kept the further out
                if (along > 0.35F && pulse(step * 4 + side, 59) < (along > 0.7F ? PULSE_ALPHAS[0] : PULSE_ALPHAS[1]))
                    continue;
                int width = along < 0.5F ? 1 : 0;
                int tint = along < 0.6F ? bright : soft;
                if (upright)
                    rect(matrix, buffer, -width, sign > 0 ? step : -step - 1, width + 1, sign > 0 ? step + 1 : -step, z, tint);
                else
                    rect(matrix, buffer, sign > 0 ? step : -step - 1, -width, sign > 0 ? step + 1 : -step, width + 1, z, tint);
            }
        }
    }

    private static void rect(PoseStack.Pose matrix, VertexConsumer buffer, int fromX, int fromY, int toX, int toY, float z, int color)
    {
        float x0 = fromX * PIXEL;
        float x1 = toX * PIXEL;
        float y0 = fromY * PIXEL;
        float y1 = toY * PIXEL;
        vertex(matrix, buffer, x0, y0, z, 0, 1, color, 0, 0, 1);
        vertex(matrix, buffer, x1, y0, z, 1, 1, color, 0, 0, 1);
        vertex(matrix, buffer, x1, y1, z, 1, 0, color, 0, 0, 1);
        vertex(matrix, buffer, x0, y1, z, 0, 0, color, 0, 0, 1);
    }

    /**
     * A stream from its pillar or skull to the rift: it runs out to the rift as it starts and draws back up into it when it ends, pulses climbing it
     * and fading toward where it comes from.
     */
    private static void ribbon(VoidAltarRenderState state, AltarRibbon ribbon, int originX, int originY, int originZ, Vector3f eye, float now, float time)
    {
        float head = RIBBON_END * Math.clamp((now - ribbon.startedAt()) / RIBBON_FORM_TICKS, 0, 1);
        float tail = RIBBON_END * (ribbon.endedAt() < 0 ? 0 : Math.clamp((now - ribbon.endedAt()) / RIBBON_DRAW_TICKS, 0, 1));
        if (head <= tail)
            return;
        int color = ribbon.experience() ? EXPERIENCE_COLOR : RIFT_COLOR;

        var controls = new Vector3fc[]{
                local(ribbon.from(), originX, originY, originZ), local(ribbon.first(), originX, originY, originZ),
                local(ribbon.second(), originX, originY, originZ), local(ribbon.to(), originX, originY, originZ)};

        Vector3f previous = null;
        Vector3f previousSide = null;
        float previousAlong = 0;
        for (int i = 0; i <= RIBBON_SEGMENTS; i++)
        {
            float along = tail + (head - tail) * i / RIBBON_SEGMENTS;
            var point = new Vector3f(Bezier.pointOfBezier4f(controls, along));
            var ahead = new Vector3f(Bezier.pointOfBezier4f(controls, Math.min(1, along + 0.02F)));
            var behind = new Vector3f(Bezier.pointOfBezier4f(controls, Math.max(0, along - 0.02F)));
            var tangent = ahead.sub(behind);
            var toEye = new Vector3f(eye).sub(point);
            var side = tangent.cross(toEye);
            if (side.lengthSquared() < 1.0E-8F)
                side.set(1, 0, 0);
            side.normalize();

            if (previous != null)
            {
                float middle = (along + previousAlong) / 2;
                int pulse = pulse(middle * RIBBON_PULSES - time * RIBBON_PULSE_SPEED, ribbon.startedAt());
                float fade = RIBBON_SOURCE_FADE + (1 - RIBBON_SOURCE_FADE) * stepped(middle);
                fade *= 1 - stepped(Math.clamp((middle - RIBBON_FADE_FROM) / (RIBBON_END - RIBBON_FADE_FROM), 0, 1));
                int alpha = Math.round(pulse * fade);
                var near = new Vector3f(toEye).normalize().mul(LAYER_GAP * 2);
                if (middle < RIBBON_FADE_FROM)
                    strip(state.riftSolid, previous, point, previousSide, side, RIBBON_BODY, new Vector3f(), 0xFFFFFFFF);
                strip(state.riftGlow, previous, point, previousSide, side, RIBBON_WIDTH, near, ARGB.color(alpha, ARGB.srgbLerp(RIBBON_WHITENESS, color, WHITE)));
            }
            previous = point;
            previousSide = side;
            previousAlong = along;
        }
    }

    /**
     * A thin fall from the bottom of the tear into the catalyst, turned to the camera about the vertical so it stays upright, its pattern falling.
     */
    private static void pour(VoidAltarRenderState state, RiftTimeline.Pose pose, Vector3f eye, Quaternionfc facing, float time, int color)
    {
        // It leaves the tear's lowest row wherever the tear's turn to the camera has carried it, and falls to the catalyst's middle
        var top = new Vector3f(0, -RiftShape.bottomOffset() * PIXEL * pose.length(), 0).rotate(facing).add(0.5F, AltarStreams.RIFT_HEIGHT, 0.5F);
        var bottom = new Vector3f(0.5F, POUR_BOTTOM, 0.5F);
        var side = new Vector3f(eye.z - 0.5F, 0, -(eye.x - 0.5F));
        if (side.lengthSquared() < 1.0E-6F)
            side.set(1, 0, 0);
        side.normalize();
        // Toward the camera across the ground, or anywhere when it looks straight down the fall
        var near = new Vector3f(eye.x - 0.5F, 0, eye.z - 0.5F);
        if (near.lengthSquared() < 1.0E-6F)
            near.set(0, 1, 0);
        near.normalize().mul(LAYER_GAP * 2);

        int segments = Math.max(1, Math.round(top.distance(bottom) / PIXEL));
        int bright = ARGB.srgbLerp(EDGE_WHITENESS, color, WHITE);
        for (int i = 0; i < segments; i++)
        {
            int pulse = pulse(i + time * POUR_FALL_SPEED, 17);
            var upper = new Vector3f(top).lerp(bottom, i / (float) segments);
            var lower = new Vector3f(top).lerp(bottom, (i + 1) / (float) segments);
            strip(state.riftSolid, upper, lower, side, side, POUR_BODY, new Vector3f(), 0xFFFFFFFF);
            strip(state.riftGlow, upper, lower, side, side, POUR_BODY, near, ARGB.color(pulse, bright));
            strip(state.riftGlow, upper, lower, side, side, POUR_WIDTH, near, ARGB.color(pulse / 3, color));
        }
    }

    /**
     * The ring thrown across the floor as the tear closes, fading in steps as it spreads.
     */
    private static void ring(VoidAltarRenderState state, float progress, int color)
    {
        float radius = RING_FROM + (RING_TO - RING_FROM) * RiftTimeline.easeOut(progress);
        int alpha = RING_ALPHAS[progress < 0.45F ? 0 : progress < 0.75F ? 1 : 2];
        int rgb = ARGB.srgbLerp(RING_WHITENESS, color, WHITE);
        for (int i = 0; i < RING_SEGMENTS; i++)
        {
            // Each piece of the ring is lit to its own step, some not at all, and sits a pixel in or out, so it reads as a wave over the ground
            int lit = pulse(i, 41);
            if (lit < RING_MIN_LIT)
                continue;
            int tint = ARGB.color(alpha * lit / 255, rgb);
            int step = pulse(i, 73);
            float wobble = (step == PULSE_ALPHAS[0] ? 1 : step == PULSE_ALPHAS[1] ? 0 : -1) * PIXEL;
            double a0 = 2 * Math.PI * i / RING_SEGMENTS;
            double a1 = 2 * Math.PI * (i + 1) / RING_SEGMENTS;
            float inner = radius + wobble - RING_WIDTH / 2;
            float outer = radius + wobble + RING_WIDTH / 2;
            quad(state.riftGlow,
                    0.5F + (float) Math.cos(a0) * inner, RING_LIFT, 0.5F + (float) Math.sin(a0) * inner,
                    0.5F + (float) Math.cos(a0) * outer, RING_LIFT, 0.5F + (float) Math.sin(a0) * outer,
                    0.5F + (float) Math.cos(a1) * outer, RING_LIFT, 0.5F + (float) Math.sin(a1) * outer,
                    0.5F + (float) Math.cos(a1) * inner, RING_LIFT, 0.5F + (float) Math.sin(a1) * inner,
                    tint);
        }
    }

    /**
     * A strip between two points, each with its own side so neighbouring strips share their edges and curves don't notch.
     */
    private static void strip(FloatArrayList quads, Vector3fc from, Vector3fc to, Vector3fc fromSide, Vector3fc toSide, float width, Vector3fc offset,
                              int color)
    {
        float half = width / 2;
        quad(quads,
                from.x() - fromSide.x() * half + offset.x(), from.y() - fromSide.y() * half + offset.y(), from.z() - fromSide.z() * half + offset.z(),
                from.x() + fromSide.x() * half + offset.x(), from.y() + fromSide.y() * half + offset.y(), from.z() + fromSide.z() * half + offset.z(),
                to.x() + toSide.x() * half + offset.x(), to.y() + toSide.y() * half + offset.y(), to.z() + toSide.z() * half + offset.z(),
                to.x() - toSide.x() * half + offset.x(), to.y() - toSide.y() * half + offset.y(), to.z() - toSide.z() * half + offset.z(),
                color);
    }

    private static void quad(FloatArrayList quads, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, int color)
    {
        float colorBits = Float.intBitsToFloat(color);
        quads.add(x0); quads.add(y0); quads.add(z0); quads.add(0); quads.add(0); quads.add(colorBits);
        quads.add(x1); quads.add(y1); quads.add(z1); quads.add(1); quads.add(0); quads.add(colorBits);
        quads.add(x2); quads.add(y2); quads.add(z2); quads.add(1); quads.add(1); quads.add(colorBits);
        quads.add(x3); quads.add(y3); quads.add(z3); quads.add(0); quads.add(1); quads.add(colorBits);
    }

    private static void emit(PoseStack.Pose matrix, VertexConsumer buffer, FloatArrayList quads)
    {
        for (int i = 0; i < quads.size(); i += 6)
            vertex(matrix, buffer, quads.getFloat(i), quads.getFloat(i + 1), quads.getFloat(i + 2), quads.getFloat(i + 3), quads.getFloat(i + 4),
                    Float.floatToRawIntBits(quads.getFloat(i + 5)), 0, 1, 0);
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer buffer, float x, float y, float z, float u, float v, int color,
                               float normalX, float normalY, float normalZ)
    {
        buffer.addVertex(matrix, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(matrix, normalX, normalY, normalZ);
    }

    private static Vector3f local(Vector3fc point, int originX, int originY, int originZ)
    {
        return new Vector3f(point.x() - originX, point.y() - originY, point.z() - originZ);
    }

    /**
     * @return one of three flat alphas for a place along a pattern, so a pulse is a few whole steps of light rather than a smooth gradient
     */
    private static int pulse(float position, long salt)
    {
        long cell = (long) Math.floor(position);
        long hash = (cell * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        hash ^= hash >>> 31;
        int pick = (int) Math.floorMod(hash, 10);
        return PULSE_ALPHAS[pick < PULSE_BRIGHT ? 0 : pick < PULSE_MIDDLE ? 1 : 2];
    }

    private static float stepped(float value)
    {
        return Math.round(value * 4) / 4F;
    }
}
