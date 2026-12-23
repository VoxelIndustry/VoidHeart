package net.voxelindustry.voidheart.client.render.oculus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import org.joml.Vector3f;

/**
 * The sun and moon over each table, on the arc they travel through the sky: rising east, setting west.
 * They share that arc in Minecraft, half a turn apart, so it is drawn once.
 * <p>
 * Over the grid view's blueprint they are drawn as on a chart: the arc a thin ruled line ticked every hour, the sun a hollow circle with centre
 * marks and still rays, the moon a hollow circle whose lit part is shaded, all in the blueprint's inks and with no halo.
 */
public final class OculusSky
{
    private static final float MIN_RADIUS = 1;
    private static final float MAX_RADIUS = 3;
    private static final int ARC_SEGMENTS = 48;
    private static final float ARC_HALF_WIDTH = 0.006F;
    private static final int ARC_COLOR = ARGB.color(55, 214, 170, 255);

    private static final float SUN_RADIUS = 0.09F;
    private static final int SUN_COLOR = 0xFFFFF1C4;
    private static final int SUN_HALO = ARGB.color(60, 255, 196, 120);
    private static final int SUN_RUNES = 8;

    private static final float MOON_RADIUS = 0.07F;
    private static final int MOON_COLOR = 0xFFE2DAFF;
    private static final int MOON_HALO = ARGB.color(40, 190, 160, 255);
    private static final int MOON_SHADOW = 0xFF120A1C;

    private static final int DISC_SEGMENTS = 16;

    // The blueprint's chart: its inks, and the arc's hour ticks, every third one longer
    private static final int   CHART_WHITE          = 0xFFF4FAFF;
    private static final int   CHART_STEEL          = ARGB.color(170, 0x5A86B8);
    private static final int   CHART_PAPER          = ARGB.color(235, 0x081A30);
    private static final int   CHART_MOON_LIT       = ARGB.color(235, 0x9CC3E6);
    private static final float CHART_ARC_HALF_WIDTH = 0.004F;
    private static final int   CHART_HOURS          = 12;
    private static final float CHART_TICK           = 0.045F;
    private static final float CHART_LONG_TICK      = 0.085F;
    private static final float CHART_LINE           = 0.0055F;
    private static final float CHART_SUN_RADIUS     = 0.075F;
    private static final int   CHART_RAYS           = 8;
    // How far past the circle the centre marks reach, and where the rays start and end, by the radius
    private static final float CHART_MARKS          = 1.45F;
    private static final float CHART_RAY_FROM       = 1.25F;
    private static final float CHART_RAY_TO         = 1.75F;
    private static final float CHART_MOON_RADIUS    = 0.06F;
    // Outlines sit this far toward the eye from what they ring, so sorting never hides them
    private static final float CHART_NUDGE          = 0.004F;

    private OculusSky()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var levelState = context.levelState();
        var sky = levelState.skyRenderState;
        if (sky.skybox != DimensionType.Skybox.OVERWORLD || OculusRenderer.projectors().isEmpty())
            return;

        var camera = levelState.cameraRenderState;
        var right = new Vector3f(1, 0, 0).rotate(camera.orientation);
        var up = new Vector3f(0, 1, 0).rotate(camera.orientation);
        float seconds = GameClock.looping(levelState.gameTime, levelState.worldPartialTicks) / 20F;

        for (var projector : OculusRenderer.projectors())
        {
            if (projector.view().dormant())
                continue;
            var footprint = projector.footprint();
            float radius = Mth.clamp(Math.max(footprint.width(), footprint.depth()) / 2F + 0.25F, MIN_RADIUS, MAX_RADIUS);
            var center = new Vec3(footprint.centerX(), projector.hologramTop() - 1, footprint.centerZ()).subtract(camera.pos).toVector3f();
            var sun = bodyAt(center, radius, sky.sunAngle);
            var moon = bodyAt(center, radius, sky.moonAngle);

            if (projector.blueprint())
            {
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
                {
                    chartArc(pose, buffer, center, radius);
                    if (sun.y > center.y)
                        chartSun(pose, buffer, sun, right, up);
                    if (moon.y > center.y)
                        chartMoon(pose, buffer, moon, right, up, sky.moonPhase);
                });
                continue;
            }
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                drawArc(pose, buffer, center, radius);
                if (sun.y > center.y)
                    disc(pose, buffer, sun, right, up, SUN_RADIUS * 2.6F, SUN_HALO);
                if (moon.y > center.y)
                    disc(pose, buffer, moon, right, up, MOON_RADIUS * 2.6F, MOON_HALO);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                if (sun.y > center.y)
                    drawSun(pose, buffer, sun, right, up, seconds);
                if (moon.y > center.y)
                    drawMoon(pose, buffer, moon, right, up, sky.moonPhase);
            });
        }
    }

    /**
     * Where a body stands on the arc. As in the sky, an angle of zero is straight up and the arc runs east to west.
     */
    private static Vector3f bodyAt(Vector3f center, float radius, float angle)
    {
        return new Vector3f(center).add(-Mth.sin(angle) * radius, Mth.cos(angle) * radius, 0);
    }

    /**
     * The half of the arc above the table, dotted so it stays faint.
     */
    private static void drawArc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, float radius)
    {
        for (int segment = 0; segment < ARC_SEGMENTS; segment += 2)
        {
            double from = Math.PI * segment / ARC_SEGMENTS;
            double to = Math.PI * (segment + 1) / ARC_SEGMENTS;
            var start = new Vector3f(center).add((float) Math.cos(from) * radius, (float) Math.sin(from) * radius, 0);
            var end = new Vector3f(center).add((float) Math.cos(to) * radius, (float) Math.sin(to) * radius, 0);

            // Across the arc and the view, so the stroke faces the camera
            var side = new Vector3f(end).sub(start).cross(new Vector3f(start).add(end).mul(-0.5F));
            if (side.lengthSquared() < 1.0E-12F)
                continue;
            side.normalize(ARC_HALF_WIDTH);
            buffer.addVertex(pose, start.x - side.x, start.y - side.y, start.z - side.z).setColor(ARC_COLOR);
            buffer.addVertex(pose, start.x + side.x, start.y + side.y, start.z + side.z).setColor(ARC_COLOR);
            buffer.addVertex(pose, end.x + side.x, end.y + side.y, end.z + side.z).setColor(ARC_COLOR);
            buffer.addVertex(pose, end.x - side.x, end.y - side.y, end.z - side.z).setColor(ARC_COLOR);
        }
    }

    /**
     * A pale disc ringed by rune marks slowly turning around it.
     */
    private static void drawSun(PoseStack.Pose pose, VertexConsumer buffer, Vector3f sun, Vector3f right, Vector3f up, float seconds)
    {
        disc(pose, buffer, sun, right, up, SUN_RADIUS, SUN_COLOR);
        for (int rune = 0; rune < SUN_RUNES; rune++)
        {
            double angle = seconds * 0.3 + rune * Math.PI * 2 / SUN_RUNES;
            float inner = SUN_RADIUS * (rune % 2 == 0 ? 1.35F : 1.5F);
            float outer = SUN_RADIUS * 1.85F;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            var from = new Vector3f(sun).add(new Vector3f(right).mul(cos * inner)).add(new Vector3f(up).mul(sin * inner));
            var to = new Vector3f(sun).add(new Vector3f(right).mul(cos * outer)).add(new Vector3f(up).mul(sin * outer));
            var side = new Vector3f(right).mul(-sin * 0.006F).add(new Vector3f(up).mul(cos * 0.006F));
            buffer.addVertex(pose, from.x - side.x, from.y - side.y, from.z - side.z).setColor(SUN_COLOR);
            buffer.addVertex(pose, to.x - side.x, to.y - side.y, to.z - side.z).setColor(SUN_COLOR);
            buffer.addVertex(pose, to.x + side.x, to.y + side.y, to.z + side.z).setColor(SUN_COLOR);
            buffer.addVertex(pose, from.x + side.x, from.y + side.y, from.z + side.z).setColor(SUN_COLOR);
        }
    }

    /**
     * A disc darkened by a shadow sliding across it with the phase: off the disc at full moon, over it at new moon.
     */
    private static void drawMoon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f moon, Vector3f right, Vector3f up, MoonPhase phase)
    {
        disc(pose, buffer, moon, right, up, MOON_RADIUS, MOON_COLOR);

        int index = phase.index();
        if (index == 0)
            return;
        // Waning phases darken from one side, waxing ones uncover from the other
        float offset = MOON_RADIUS * 2 * (Math.abs(index - 4) / 4F) * (index < 4 ? -1 : 1);
        // Positions are relative to the camera: pulled toward it, the shadow is sorted in front of the disc
        var shadow = new Vector3f(moon).add(new Vector3f(right).mul(offset)).add(new Vector3f(moon).normalize(-0.004F));
        disc(pose, buffer, shadow, right, up, MOON_RADIUS * 1.02F, MOON_SHADOW);
    }

    /**
     * The arc as a chart's ruled line, solid, with a tick outward at every hour of the half day it spans.
     */
    private static void chartArc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, float radius)
    {
        int segments = ARC_SEGMENTS;
        for (int segment = 0; segment < segments; segment++)
            line(pose, buffer, arcPoint(center, radius, Math.PI * segment / segments), arcPoint(center, radius, Math.PI * (segment + 1) / segments),
                    CHART_ARC_HALF_WIDTH, CHART_STEEL);
        for (int hour = 0; hour <= CHART_HOURS; hour++)
        {
            double angle = Math.PI * hour / CHART_HOURS;
            float length = hour % 3 == 0 ? CHART_LONG_TICK : CHART_TICK;
            line(pose, buffer, arcPoint(center, radius, angle), arcPoint(center, radius + length, angle), CHART_ARC_HALF_WIDTH, CHART_STEEL);
        }
    }

    private static Vector3f arcPoint(Vector3f center, float radius, double angle)
    {
        return new Vector3f(center).add((float) Math.cos(angle) * radius, (float) Math.sin(angle) * radius, 0);
    }

    /**
     * The sun as a chart marks it: a hollow circle, open to the sky, centre marks crossing it, and still rays round it.
     */
    private static void chartSun(PoseStack.Pose pose, VertexConsumer buffer, Vector3f sun, Vector3f right, Vector3f up)
    {
        var front = sun;
        circleLine(pose, buffer, front, right, up, CHART_SUN_RADIUS, CHART_WHITE);
        float marks = CHART_SUN_RADIUS * CHART_MARKS;
        line(pose, buffer, at(front, right, up, -marks, 0), at(front, right, up, marks, 0), CHART_LINE * 0.6F, CHART_WHITE);
        line(pose, buffer, at(front, right, up, 0, -marks), at(front, right, up, 0, marks), CHART_LINE * 0.6F, CHART_WHITE);
        for (int ray = 0; ray < CHART_RAYS; ray++)
        {
            double angle = Math.PI / CHART_RAYS + ray * Math.PI * 2 / CHART_RAYS;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            line(pose, buffer, at(front, right, up, cos * CHART_SUN_RADIUS * CHART_RAY_FROM, sin * CHART_SUN_RADIUS * CHART_RAY_FROM),
                    at(front, right, up, cos * CHART_SUN_RADIUS * CHART_RAY_TO, sin * CHART_SUN_RADIUS * CHART_RAY_TO), CHART_LINE, CHART_WHITE);
        }
    }

    /**
     * The moon as a hollow circle, its lit part shaded and the shadow paper, the circle drawn over both.
     */
    private static void chartMoon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f moon, Vector3f right, Vector3f up, MoonPhase phase)
    {
        disc(pose, buffer, moon, right, up, CHART_MOON_RADIUS, CHART_MOON_LIT);
        int index = phase.index();
        if (index != 0)
        {
            float offset = CHART_MOON_RADIUS * 2 * (Math.abs(index - 4) / 4F) * (index < 4 ? -1 : 1);
            disc(pose, buffer, toward(new Vector3f(moon).add(new Vector3f(right).mul(offset)), CHART_NUDGE / 2), right, up, CHART_MOON_RADIUS * 1.02F,
                    CHART_PAPER);
        }
        circleLine(pose, buffer, toward(moon, CHART_NUDGE), right, up, CHART_MOON_RADIUS, CHART_WHITE);
    }

    private static void circleLine(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int color)
    {
        for (int i = 0; i < DISC_SEGMENTS * 2; i++)
        {
            double from = i * Math.PI / DISC_SEGMENTS;
            double to = (i + 1) * Math.PI / DISC_SEGMENTS;
            line(pose, buffer, at(center, right, up, (float) Math.cos(from) * radius, (float) Math.sin(from) * radius),
                    at(center, right, up, (float) Math.cos(to) * radius, (float) Math.sin(to) * radius), CHART_LINE, color);
        }
    }

    private static Vector3f at(Vector3f center, Vector3f right, Vector3f up, float alongRight, float alongUp)
    {
        return new Vector3f(center).add(new Vector3f(right).mul(alongRight)).add(new Vector3f(up).mul(alongUp));
    }

    /**
     * A point pulled toward the camera, positions being relative to it.
     */
    private static Vector3f toward(Vector3f point, float distance)
    {
        float length = point.length();
        return length < 1.0E-6F ? new Vector3f(point) : new Vector3f(point).mul(1 - distance / length);
    }

    /**
     * A stroke from one point to the next, facing the camera.
     */
    private static void line(PoseStack.Pose pose, VertexConsumer buffer, Vector3f start, Vector3f end, float halfWidth, int color)
    {
        var side = new Vector3f(end).sub(start).cross(new Vector3f(start).add(end).mul(-0.5F));
        if (side.lengthSquared() < 1.0E-12F)
            return;
        side.normalize(halfWidth);
        buffer.addVertex(pose, start.x - side.x, start.y - side.y, start.z - side.z).setColor(color);
        buffer.addVertex(pose, start.x + side.x, start.y + side.y, start.z + side.z).setColor(color);
        buffer.addVertex(pose, end.x + side.x, end.y + side.y, end.z + side.z).setColor(color);
        buffer.addVertex(pose, end.x - side.x, end.y - side.y, end.z - side.z).setColor(color);
    }

    /**
     * A disc facing the camera, as a fan of triangles folded into quads.
     */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, Vector3f right, Vector3f up, float radius, int color)
    {
        for (int i = 0; i < DISC_SEGMENTS; i++)
        {
            double from = i * Math.PI * 2 / DISC_SEGMENTS;
            double to = (i + 1) * Math.PI * 2 / DISC_SEGMENTS;
            var a = new Vector3f(center).add(new Vector3f(right).mul((float) Math.cos(from) * radius)).add(new Vector3f(up).mul((float) Math.sin(from) * radius));
            var b = new Vector3f(center).add(new Vector3f(right).mul((float) Math.cos(to) * radius)).add(new Vector3f(up).mul((float) Math.sin(to) * radius));
            buffer.addVertex(pose, center.x, center.y, center.z).setColor(color);
            buffer.addVertex(pose, center.x, center.y, center.z).setColor(color);
            buffer.addVertex(pose, b.x, b.y, b.z).setColor(color);
            buffer.addVertex(pose, a.x, a.y, a.z).setColor(color);
        }
    }
}
