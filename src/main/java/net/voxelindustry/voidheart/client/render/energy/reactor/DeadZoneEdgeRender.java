package net.voxelindustry.voidheart.client.render.energy.reactor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The seam where a failed reactor's dead zone meets the ground: a faint dark-red hairline laid on the surface round it, wandering a little and broken
 * by gaps, short stretches of it dimming out a few ticks now and then like a bad contact. It draws in over the pulse's first second, follows the
 * edge as it closes in over the zone's last third, and fades over its last two seconds.
 * <p>
 * Render type: additive {@code GLOW}, writing no depth, laid {@value #LIFT} over the ground so it never fights it. The line is one strip per run of
 * ground at one height, broken where the ground steps, so it never hangs in the air across a step. The points are worked out from the heightmap once
 * per {@value #RADIUS_STEP} of radius and kept; per frame, at most some 800 short quads per scar at 32 blocks.
 */
public final class DeadZoneEdgeRender
{
    private static final int   HALO_RGB    = PulseArcsRender.HALO_RGB;
    private static final int   CORE_RGB    = 0xE0606A;
    private static final float CORE_ALPHA  = 0.55F;
    private static final float HALO_ALPHA  = 0.16F;
    /** Half-widths: a hairline core and a narrow glow round it. */
    private static final float CORE_WIDTH  = 0.018F;
    private static final float HALO_WIDTH  = 0.07F;
    private static final float LIFT        = 0.02F;

    /** Distance between the line's points along the edge, in blocks. */
    private static final float STEP        = 0.3F;
    /** How far the line wanders off the true edge, in blocks. */
    private static final float WANDER      = 0.3F;
    /** Above this the gap noise breaks the line. */
    private static final float GAP_FROM    = 1.15F;
    /** Stretches that dim on their own, in blocks, how often one is out, and for how many ticks at a time. */
    private static final float STRETCH     = 3;
    private static final float DIM_CHANCE  = 0.12F;
    private static final int   DIM_TICKS   = 4;
    private static final float DIMMED      = 0.2F;

    private static final int   DRAW_IN     = 20;
    private static final int   FADE_OUT    = 40;
    private static final float RADIUS_STEP = 0.1F;
    private static final double DRAW_RANGE = 96;

    /** A point of the line on the ground, with its distance along the edge and whether the line breaks before it. */
    private record Point(double x, double y, double z, float along, boolean breakBefore)
    {
    }

    private record Laid(float radius, List<Point> points)
    {
    }

    private static final Map<Integer, Laid> LAID = new HashMap<>();
    private static ClientLevel laidIn;

    private DeadZoneEdgeRender()
    {
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var scars = ShownReactorScars.shown();
        var level = Minecraft.getInstance().level;
        if (level != laidIn)
        {
            LAID.clear();
            laidIn = level;
        }
        if (scars.isEmpty() || level == null)
        {
            LAID.clear();
            return;
        }
        var levelState = context.levelState();
        long now = levelState.gameTime;
        var camera = levelState.cameraRenderState.pos;

        var seen = new java.util.HashSet<Integer>();
        var lines = new ArrayList<Object[]>();
        for (var scar : scars)
        {
            var radius = scar.radiusAt(now);
            if (radius <= 0 || camera.distanceTo(new Vec3(scar.x() + 0.5, scar.y() + 0.5, scar.z() + 0.5)) > DRAW_RANGE + radius)
                continue;
            seen.add(scar.id());
            var laid = LAID.get(scar.id());
            if (laid == null || Math.abs(laid.radius() - radius) >= RADIUS_STEP)
            {
                laid = new Laid(radius, lay(level, scar, radius));
                LAID.put(scar.id(), laid);
            }
            lines.add(new Object[]{ laid, presence(scar, now) });
        }
        LAID.keySet().retainAll(seen);
        if (lines.isEmpty())
            return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var line : lines)
                draw(pose, buffer, ((Laid) line[0]).points(), (float) line[1], now, camera);
        });
    }

    /** How much of the line shows: drawing in over the pulse's first second, fading over the zone's last two. */
    private static float presence(ReactorScar scar, long now)
    {
        var age = now - scar.start();
        var left = scar.start() + scar.deadTicks() - now;
        return Mth.clamp(Math.min(age / (float) DRAW_IN, left / (float) FADE_OUT), 0, 1);
    }

    /**
     * The line's points on the ground round the edge, where the sphere meets the surface: at each angle, the edge's radius at the ground's height
     * there, the line wandering a little off it, and gaps where the noise says.
     */
    private static List<Point> lay(ClientLevel level, ReactorScar scar, float radius)
    {
        var points = new ArrayList<Point>();
        int count = Math.max(24, Mth.ceil(Mth.TWO_PI * radius / STEP));
        var seed = scar.id() * 1.37F;
        double lastY = Double.NaN;
        boolean broken = true;
        for (int i = 0; i <= count; i++)
        {
            var angle = Mth.TWO_PI * i / count;
            var along = radius * angle;
            var gap = Mth.sin(along * 0.9F + seed) + 0.6F * Mth.sin(along * 2.3F + seed * 3);
            if (gap > GAP_FROM)
            {
                broken = true;
                continue;
            }
            var wander = WANDER * (0.6F * Mth.sin(along * 1.7F + seed * 5) + 0.4F * Mth.sin(along * 4.1F + seed * 7));
            var cos = Mth.cos(angle);
            var sin = Mth.sin(angle);
            // The ground at the full radius, then the sphere's radius at that height, and the ground there again
            var ground = ground(level, scar.x() + 0.5 + cos * radius, scar.z() + 0.5 + sin * radius);
            var dy = ground - (scar.y() + 0.5);
            if (Math.abs(dy) >= radius)
            {
                broken = true;
                continue;
            }
            var reach = Math.sqrt(radius * radius - dy * dy) + wander;
            var x = scar.x() + 0.5 + cos * reach;
            var z = scar.z() + 0.5 + sin * reach;
            var y = ground(level, x, z);
            var steps = !Double.isNaN(lastY) && Math.abs(y - lastY) > 0.01;
            points.add(new Point(x, y + LIFT, z, along, broken || steps));
            lastY = y;
            broken = false;
        }
        return points;
    }

    private static double ground(ClientLevel level, double x, double z)
    {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, List<Point> points, float presence, long now, Vec3 camera)
    {
        if (presence <= 0)
            return;
        int start = 0;
        for (int i = 1; i <= points.size(); i++)
        {
            if (i == points.size() || points.get(i).breakBefore())
            {
                run(pose, buffer, points.subList(start, i), presence, now, camera);
                start = i;
            }
        }
    }

    /** One unbroken run of the line, a strip lying flat on the ground whose pieces share their joints. */
    private static void run(PoseStack.Pose pose, VertexConsumer buffer, List<Point> run, float presence, long now, Vec3 camera)
    {
        if (run.size() < 2)
            return;
        var xs = new float[run.size()];
        var zs = new float[run.size()];
        var sx = new float[run.size()];
        var sz = new float[run.size()];
        for (int i = 0; i < run.size(); i++)
        {
            xs[i] = (float) (run.get(i).x() - camera.x);
            zs[i] = (float) (run.get(i).z() - camera.z);
        }
        for (int i = 0; i < run.size(); i++)
        {
            int before = Math.max(0, i - 1);
            int after = Math.min(run.size() - 1, i + 1);
            float tx = xs[after] - xs[before];
            float tz = zs[after] - zs[before];
            float length = Mth.sqrt(tx * tx + tz * tz);
            // Flat on the ground: the side is the tangent turned a quarter about the vertical
            sx[i] = length < 1e-5F ? 0 : -tz / length;
            sz[i] = length < 1e-5F ? 0 : tx / length;
        }
        for (var layer = 0; layer < 2; layer++)
        {
            var width = layer == 0 ? HALO_WIDTH : CORE_WIDTH;
            var alpha = (layer == 0 ? HALO_ALPHA : CORE_ALPHA) * presence;
            var rgb = layer == 0 ? HALO_RGB : CORE_RGB;
            for (int i = 0; i + 1 < run.size(); i++)
            {
                var a = run.get(i);
                var b = run.get(i + 1);
                var color = ARGB.color(Math.round(255 * alpha * contact(a.along(), now)), rgb);
                float ya = (float) (a.y() - camera.y);
                float yb = (float) (b.y() - camera.y);
                buffer.addVertex(pose, xs[i] - sx[i] * width, ya, zs[i] - sz[i] * width).setColor(color);
                buffer.addVertex(pose, xs[i] + sx[i] * width, ya, zs[i] + sz[i] * width).setColor(color);
                buffer.addVertex(pose, xs[i + 1] + sx[i + 1] * width, yb, zs[i + 1] + sz[i + 1] * width).setColor(color);
                buffer.addVertex(pose, xs[i + 1] - sx[i + 1] * width, yb, zs[i + 1] - sz[i + 1] * width).setColor(color);
            }
        }
    }

    /** A stretch of the line flickering out now and then for a few ticks, like a bad contact. */
    private static float contact(float along, long now)
    {
        long stretch = (long) Math.floor(along / STRETCH);
        long window = now / DIM_TICKS;
        long hash = stretch * 0x9E3779B97F4A7C15L ^ window * 0xC2B2AE3D27D4EB4FL;
        hash ^= hash >>> 29;
        hash *= 0xBF58476D1CE4E5B9L;
        hash ^= hash >>> 32;
        var roll = (hash & 0xFFFF) / 65535F;
        return roll < DIM_CHANCE ? DIMMED : 1;
    }
}
