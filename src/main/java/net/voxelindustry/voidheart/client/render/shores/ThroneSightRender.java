package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.List;

/**
 * Throne sight as a lighthouse's light: a pale green glow in the spire's face, a shaft spreading from it over the land and down to the strand's edge, and
 * a soft band where it lies on the land near the camera, all following {@link ThroneSight}'s bearing. While the light halts on someone it burns brighter,
 * and whoever it sees flares for a moment.
 * <p>
 * Everything is additive glow, which writes no depth, so its overlapping sheets can't flicker. The eye, shaft and flares are
 * {@link VoidHeartRenderTypes#THRONE_LIGHT}, which the render distance's fog doesn't end, so the spire's light reads from the strand far past the land
 * drawn; the band is {@link VoidHeartRenderTypes#GLOW}, fogged like the land it lies on. A shaft or band stops at its dominion's edge, since only that dominion's throne watches there. Each frame
 * builds two sheets of {@link #SHAFT_SEGMENTS} quads per eye in reach, a top quad per column of band within {@link #BAND_REACH} of the camera, a few
 * thousand at most, and a handful per flare.
 */
public final class ThroneSightRender
{
    /** How far from an eye the camera may be and still see its light. */
    private static final double VIEW_REACH      = 900;
    private static final int    SHAFT_SEGMENTS  = 48;
    /** How bright the shaft's core starts at the eye, out of 255, how much of that it loses by its far end, and over how much of its end it fades out. */
    private static final int    SHAFT_ALPHA     = 95;
    private static final double SHAFT_FADE      = 0.5;
    private static final double SHAFT_FOOT_FADE = 0.06;
    /** The least the shaft spans seen from afar, as an angle from the camera, so it stays a line of light rather than vanishing. */
    private static final double SHAFT_LEAST     = 0.01;
    /** How far off its own line the camera must look along the shaft before it shows whole; looked straight down, it is only the eye's glare. */
    private static final double SHAFT_FACING    = 0.25;
    /**
     * How near the camera the shaft is gone, and how far past that it comes in whole, in blocks and in the shaft's half widths there: near the camera its
     * faces turn sharply from one length to the next and would cut hard edges across the view, so there the band on the land and the eye's glare carry
     * it.
     */
    private static final double SHAFT_NEAR      = 8;
    private static final double SHAFT_NEAR_FADE = 30;
    private static final double SHAFT_NEAR_HALF = 1;
    private static final double SHAFT_FADE_HALF = 2;
    /** The height the shaft comes down to at its far end, the strand's top. */
    private static final double SHAFT_FOOT      = ShoresTerrain.STRAND_TOP + 1;
    private static final int    SHAFT_COLOR     = 0xA6F2BE;
    /**
     * The eye's bright core in blocks, the least it spans seen from afar as an angle from the camera, the halo round it against the core, and how bright
     * each burns, out of 255.
     */
    private static final double EYE_SIZE        = 3;
    private static final double EYE_LEAST       = 0.02;
    private static final double EYE_HALO        = 4;
    private static final int    EYE_ALPHA       = 235;
    private static final int    EYE_HALO_ALPHA  = 70;
    /** How much of its brightness the eye keeps between sweeps. */
    private static final double EYE_IDLE        = 0.35;
    private static final int    EYE_COLOR       = 0xD9FFE2;
    /** How far from the camera the band is laid on the land, and how bright. */
    private static final int    BAND_REACH      = 72;
    private static final int    BAND_ALPHA      = 95;
    private static final int    BAND_COLOR      = 0x86E3A2;
    private static final double BAND_LIFT       = 0.02;
    /** Where across the light's half width the band starts to fade, and where it is gone, past the edge that catches. */
    private static final double BAND_FULL       = 0.7;
    private static final double BAND_GONE       = 1.3;
    /** How much of the band's brightness is left at the light's furthest reach. */
    private static final double BAND_FAR        = 0.75;
    /** How much brighter everything burns while the light halts on someone. */
    private static final double HALT_BOOST      = 1.8;
    /** How much of the shaft and band the sea-fret takes away round an eye deep in it; the eye itself is lost all the way. */
    private static final double FRET_DIMS       = 0.85;
    private static final int    FLARE_TICKS     = 30;
    /** How wide the flare's glow and its two rays stand round whoever it lights, in blocks, and how bright its glow and rays burn, out of 255. */
    private static final double FLARE_SIZE      = 1.4;
    private static final double FLARE_RAY       = 3.6;
    private static final double FLARE_RAY_WIDTH = 0.22;
    private static final int    FLARE_ALPHA     = 150;
    private static final int    FLARE_RAY_ALPHA = 190;
    /** How many sides a round glow is drawn with. */
    private static final int    DISC_SIDES      = 16;
    private static final int    FLARE_COLOR     = 0xD4FFDC;

    private record Flare(int entity, long start, boolean halted)
    {
    }

    private static final List<Flare> FLARES = new ArrayList<>();
    private static ClientLevel       flaresOf;

    private ThroneSightRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ThroneSightRender::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(ThroneWatch.Seen.TYPE, (payload, context) ->
        {
            var level = Minecraft.getInstance().level;
            if (level != null)
                FLARES.add(new Flare(payload.entity(), level.getGameTime(), payload.halted()));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ThroneSightRender::forget));
    }

    private static void forget()
    {
        FLARES.clear();
        flaresOf = null;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
        {
            if (flaresOf != null)
                forget();
            return;
        }
        if (level != flaresOf)
        {
            forget();
            flaresOf = level;
        }
        var levelState = context.levelState();
        double time = GameClock.exact(level.getGameTime(), levelState.worldPartialTicks);
        Vec3 camera = levelState.cameraRenderState.pos;
        var times = ShoresClient.times();
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        // Deep in the sea-fret or a censer court's smoke the eye is lost and its light comes through only as a soft glow
        double veil = Math.max(FretRender.veil(level, camera), CenserSmokeRender.veil(level, camera));

        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            var eyePos = times.eye(dominion);
            if (eyePos == null || !times.stands(dominion))
                continue;
            var eye = Vec3.atCenterOf(eyePos);
            if (Math.abs(eye.x - camera.x) > VIEW_REACH || Math.abs(eye.z - camera.z) > VIEW_REACH)
                continue;
            double bearing = ThroneSight.bearing(times.sight(dominion, time));
            double boost = (times.sightHalted(dominion, time) ? HALT_BOOST : 1) * (1 - FRET_DIMS * veil);
            int d = dominion;
            double lit = (Double.isNaN(bearing) ? EYE_IDLE : boost) * (1 - veil);
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.THRONE_LIGHT, (pose, buffer) ->
            {
                double core = Math.max(EYE_SIZE, eye.distanceTo(camera) * EYE_LEAST);
                disc(pose, buffer, eye, camera, core * EYE_HALO / 2, EYE_COLOR, scaled(EYE_HALO_ALPHA, lit));
                disc(pose, buffer, eye, camera, core / 2, EYE_COLOR, scaled(EYE_ALPHA, lit));
                if (!Double.isNaN(bearing))
                    shaft(pose, buffer, d, eye, bearing, camera, boost);
            });
            if (!Double.isNaN(bearing) && camera.z > eye.z)
                collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) -> band(pose, buffer, level, d, eye, bearing, camera, boost));
        }

        FLARES.removeIf(flare -> level.getGameTime() - flare.start() > FLARE_TICKS);
        if (FLARES.isEmpty())
            return;
        var self = minecraft.getCameraEntity();
        boolean firstPerson = minecraft.options.getCameraType().isFirstPerson();
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.THRONE_LIGHT, (pose, buffer) ->
        {
            for (var flare : FLARES)
            {
                var entity = level.getEntity(flare.entity());
                if (entity == null || entity == self && firstPerson)
                    continue;
                double age = Math.clamp((time - flare.start()) / FLARE_TICKS, 0, 1);
                double fade = (1 - age) * (1 - age);
                var at = entity.getPosition(levelState.worldPartialTicks).add(0, entity.getBbHeight() * 0.55, 0);
                double grow = 0.7 + 0.6 * Math.sqrt(age);
                double bright = fade * (flare.halted() ? 1 : 0.8);
                disc(pose, buffer, at, camera, FLARE_SIZE * grow, FLARE_COLOR, scaled(FLARE_ALPHA, bright));
                star(pose, buffer, at, camera, FLARE_RAY * grow / 2, FLARE_RAY_WIDTH / 2, FLARE_COLOR, scaled(FLARE_RAY_ALPHA, bright));
            }
        });
    }

    /** How far the shaft runs along a bearing: to the strand's edge, its dominion's edge or the light's reach, whichever comes first. */
    private static double shaftLength(int dominion, Vec3 eye, double bearing)
    {
        double sin = Math.sin(bearing);
        double cos = Math.cos(bearing);
        double length = ThroneSight.RANGE;
        if (cos > 1e-4)
            length = Math.min(length, -eye.z / cos);
        double west = VoidShores.dominionWest(dominion);
        if (sin > 1e-4)
            length = Math.min(length, (west + VoidShores.DOMINION_WIDTH - eye.x) / sin);
        else if (sin < -1e-4)
            length = Math.min(length, (west - eye.x) / sin);
        return Math.max(0, length);
    }

    /**
     * The shaft as a ribbon turned to face the camera about its own line, bright down its middle and fading to nothing at its edges, as wide as the light
     * or a little wider seen from afar, coming down from the eye to the strand and fading as it goes.
     */
    private static void shaft(PoseStack.Pose pose, VertexConsumer buffer, int dominion, Vec3 eye, double bearing, Vec3 camera, double boost)
    {
        double length = shaftLength(dominion, eye, bearing);
        if (length <= 0)
            return;
        double drop = eye.y - SHAFT_FOOT;
        var axis = new Vec3(Math.sin(bearing) * length, -drop, Math.cos(bearing) * length);
        var along = axis.normalize();
        double spread = Math.tan(ThroneSight.HALF_WIDTH);
        Vec3 lastCore = null, lastLeft = null, lastRight = null;
        int lastColor = 0;
        for (int i = 0; i <= SHAFT_SEGMENTS; i++)
        {
            double t = (double) i / SHAFT_SEGMENTS;
            var core = eye.add(axis.scale(t));
            var toCamera = camera.subtract(core);
            double distance = toCamera.length();
            var side = distance < 1e-3 ? Vec3.ZERO : along.cross(toCamera.scale(1 / distance));
            double facing = Math.clamp(side.length() / SHAFT_FACING, 0, 1);
            double half = Math.max(spread * t * length, distance * SHAFT_LEAST);
            var offset = side.lengthSqr() < 1e-8 ? Vec3.ZERO : side.normalize().scale(half);
            var left = core.subtract(offset);
            var right = core.add(offset);
            double near = smooth(Math.clamp((distance - SHAFT_NEAR - SHAFT_NEAR_HALF * half) / (SHAFT_NEAR_FADE + SHAFT_FADE_HALF * half), 0, 1));
            int color = ARGB.color(scaled(SHAFT_ALPHA * shaftShare(t) * facing * near, boost), SHAFT_COLOR);
            if (lastCore != null)
            {
                int clearLast = lastColor & 0xFFFFFF;
                int clear = color & 0xFFFFFF;
                vertex(pose, buffer, camera, lastLeft, clearLast);
                vertex(pose, buffer, camera, lastCore, lastColor);
                vertex(pose, buffer, camera, core, color);
                vertex(pose, buffer, camera, left, clear);
                vertex(pose, buffer, camera, lastCore, lastColor);
                vertex(pose, buffer, camera, lastRight, clearLast);
                vertex(pose, buffer, camera, right, clear);
                vertex(pose, buffer, camera, core, color);
            }
            lastCore = core;
            lastLeft = left;
            lastRight = right;
            lastColor = color;
        }
    }

    /** How much of the shaft's brightness is left a share of the way along it. */
    private static double shaftShare(double t)
    {
        return (1 - SHAFT_FADE * t) * Math.min(1, (1 - t) / SHAFT_FOOT_FADE);
    }

    /** The light lying on the land: a quad over each column's top within reach of the camera, each corner as bright as its place in the light. */
    private static void band(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, int dominion, Vec3 eye, double bearing, Vec3 camera,
                             double boost)
    {
        double half = ThroneSight.HALF_WIDTH;
        double west = VoidShores.dominionWest(dominion);
        int fromZ = (int) Math.max(Math.floor(camera.z) - BAND_REACH, Math.floor(eye.z) + 1);
        int toZ = (int) Math.floor(camera.z) + BAND_REACH;
        for (int z = fromZ; z <= toZ; z++)
        {
            double dz = z + 0.5 - eye.z;
            double left = eye.x + dz * Math.tan(Math.clamp(bearing - half * BAND_GONE, -1.55, 1.55));
            double right = eye.x + dz * Math.tan(Math.clamp(bearing + half * BAND_GONE, -1.55, 1.55));
            int fromX = (int) Math.max(Math.max(Math.floor(Math.min(left, right)) - 1, Math.floor(camera.x) - BAND_REACH), west);
            int toX = (int) Math.min(Math.min(Math.ceil(Math.max(left, right)) + 1, Math.floor(camera.x) + BAND_REACH), west + VoidShores.DOMINION_WIDTH - 1);
            for (int x = fromX; x <= toX; x++)
            {
                if (!level.hasChunk(x >> 4, z >> 4))
                    continue;
                double reach = Math.hypot(x + 0.5 - eye.x, dz);
                if (reach > ThroneSight.RANGE)
                    continue;
                double far = 1 - (1 - BAND_FAR) * reach / ThroneSight.RANGE;
                int a00 = bandAlpha(eye, bearing, x, z, far, boost);
                int a10 = bandAlpha(eye, bearing, x + 1, z, far, boost);
                int a11 = bandAlpha(eye, bearing, x + 1, z + 1, far, boost);
                int a01 = bandAlpha(eye, bearing, x, z + 1, far, boost);
                if ((a00 | a10 | a11 | a01) == 0)
                    continue;
                double y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + BAND_LIFT;
                vertex(pose, buffer, camera, x, y, z, ARGB.color(a00, BAND_COLOR));
                vertex(pose, buffer, camera, x, y, z + 1, ARGB.color(a01, BAND_COLOR));
                vertex(pose, buffer, camera, x + 1, y, z + 1, ARGB.color(a11, BAND_COLOR));
                vertex(pose, buffer, camera, x + 1, y, z, ARGB.color(a10, BAND_COLOR));
            }
        }
    }

    private static int bandAlpha(Vec3 eye, double bearing, double x, double z, double far, double boost)
    {
        double off = Math.abs(ThroneSight.bearingTo(eye.x, eye.z, x, z) - bearing) / ThroneSight.HALF_WIDTH;
        double share = off <= BAND_FULL ? 1 : off >= BAND_GONE ? 0 : 1 - smooth((off - BAND_FULL) / (BAND_GONE - BAND_FULL));
        return scaled(BAND_ALPHA * share * far, boost);
    }

    private static double smooth(double t)
    {
        return t * t * (3 - 2 * t);
    }

    /** The two directions across the camera's view of a place, each as long as given, or null where the camera stands on it. */
    private static Vec3 @org.jspecify.annotations.Nullable [] facing(Vec3 at, Vec3 camera)
    {
        var toCamera = camera.subtract(at);
        if (toCamera.lengthSqr() < 1e-6)
            return null;
        var side = toCamera.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6)
            side = new Vec3(1, 0, 0);
        side = side.normalize();
        var up = side.cross(toCamera).normalize();
        return new Vec3[] { side, up };
    }

    /** A round glow facing the camera, bright at its middle and fading to nothing at its rim. */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 camera, double radius, int rgb, int alpha)
    {
        var axes = facing(at, camera);
        if (alpha <= 0 || axes == null)
            return;
        int middle = ARGB.color(alpha, rgb);
        int rim = rgb & 0xFFFFFF;
        var last = at.add(axes[0].scale(radius));
        for (int i = 1; i <= DISC_SIDES; i++)
        {
            double angle = Math.TAU * i / DISC_SIDES;
            var next = at.add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
            vertex(pose, buffer, camera, at, middle);
            vertex(pose, buffer, camera, last, rim);
            vertex(pose, buffer, camera, next, rim);
            vertex(pose, buffer, camera, at, middle);
            last = next;
        }
    }

    /** Two thin rays crossing at a place, facing the camera, bright where they cross and tapering to nothing at their tips. */
    private static void star(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 camera, double reach, double width, int rgb, int alpha)
    {
        var axes = facing(at, camera);
        if (alpha <= 0 || axes == null)
            return;
        int middle = ARGB.color(alpha, rgb);
        int clear = rgb & 0xFFFFFF;
        for (int ray = 0; ray < 2; ray++)
        {
            var along = axes[ray].scale(reach);
            var across = axes[1 - ray].scale(width);
            var tipA = at.subtract(along);
            var tipB = at.add(along);
            var sideA = at.subtract(across);
            var sideB = at.add(across);
            vertex(pose, buffer, camera, tipA, clear);
            vertex(pose, buffer, camera, sideA, clear);
            vertex(pose, buffer, camera, at, middle);
            vertex(pose, buffer, camera, sideB, clear);
            vertex(pose, buffer, camera, at, middle);
            vertex(pose, buffer, camera, sideA, clear);
            vertex(pose, buffer, camera, tipB, clear);
            vertex(pose, buffer, camera, sideB, clear);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, Vec3 at, int color)
    {
        vertex(pose, buffer, camera, at.x, at.y, at.z, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, double x, double y, double z, int color)
    {
        buffer.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z)).setColor(color);
    }

    private static int scaled(double alpha, double boost)
    {
        return (int) Math.clamp(Math.round(alpha * boost), 0, 255);
    }
}
