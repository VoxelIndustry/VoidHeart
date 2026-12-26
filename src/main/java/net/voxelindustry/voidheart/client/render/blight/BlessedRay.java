package net.voxelindustry.voidheart.client.render.blight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The light falling on a blessed contraption, lying on the ground or where a boss's fall left it: a leaning bundle of uneven shafts in a faint
 * veil, spreading as it comes down and fading out above, a worn pool of light where it lands, and dust and a few small feathers drifting down it.
 * <p>
 * The beam is one sheet facing the eye, worked out on a grid of square pixels {@value #PIXEL} of a block wide that all its shafts share: drawn as a
 * strip each, their pixels would cut one another into slivers far finer than the world's. Every layer is {@link VoidHeartRenderTypes#radiant} over a
 * gold {@link VoidHeartRenderTypes#tint} that keeps its hue by day; none writes depth, so they cross in any order without flicker. A ray tries some
 * 5000 pixels a frame and draws them as several hundred quads, runs of one brightness joined, and takes two block clips to find its ceiling and ground.
 */
public final class BlessedRay
{
    public static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> "voidheart:blessed_ray");

    private static final RenderType POOL       = VoidHeartRenderTypes.radiant(texture("pool"));
    private static final RenderType POOL_TINT  = VoidHeartRenderTypes.tint(texture("pool"));
    private static final RenderType DISH       = VoidHeartRenderTypes.radiant(texture("pool_small"));
    private static final RenderType DISH_TINT  = VoidHeartRenderTypes.tint(texture("pool_small"));
    private static final RenderType DRIFT      = VoidHeartRenderTypes.radiant(texture("drift"));
    private static final RenderType DRIFT_TINT = VoidHeartRenderTypes.tint(texture("drift"));

    private static final int EDGE_RGB = 0xFFCF70, CORE_RGB = 0xFFEDBE, POOL_RGB = 0xFFDF9A, MOTE_RGB = 0xFFF3CF, FEATHER_RGB = 0xFFFBEF;
    private static final int TINT_RGB = 0xF7BC48;
    private static final float BEAM_ALPHA = 0.38F, POOL_ALPHA = 0.7F, MOTE_ALPHA = 0.9F, FEATHER_ALPHA = 0.25F;
    private static final float BEAM_TINT_ALPHA = 0.55F, POOL_TINT_ALPHA = 0.35F, FEATHER_TINT_ALPHA = 0.8F;

    /** How far up it reaches under an open sky, and how far down it looks for the ground. */
    private static final float REACH = 14;
    private static final float GROUND_REACH = 4;
    /** How far the light leans for each block up, as light through a high window does. */
    private static final float LEAN = 0.14F;
    /** The side of one of the beam's pixels, and how many brightnesses they come in. */
    private static final float PIXEL = 1 / 12F;
    private static final int LEVELS = 7;

    private static final int SHAFTS = 5;
    private static final float SHAFT_TOP_RING = 0.12F, SHAFT_FOOT_RING = 0.72F;
    private static final float SHAFT_TOP_HALF = 0.14F, SHAFT_FOOT_HALF = 0.3F;
    private static final float SHAFT_TURN = 0.0035F;
    /** Each shaft swells and dims on a beat of its own, never quite going out. */
    private static final float SHAFT_BREATH = 0.045F, SHAFT_DIMMEST = 0.35F;
    private static final float VEIL_TOP_HALF = 0.35F, VEIL_FOOT_HALF = 1.15F;
    /** How bright a shaft and the veil are in their middles, of the brightest level. */
    private static final float SHAFT_LIGHT = 0.52F, VEIL_LIGHT = 0.26F;
    /** The light keeps at least this far behind what it falls on, as the eye sees it, so it never washes the item out. */
    private static final float BEHIND = 0.28F;
    /** The pool a full spread of light leaves; one held over a smaller dish is gathered to suit, down to this share of the spread. */
    private static final float FULL_POOL = 0.8F, LEAST_SPREAD = 0.35F;
    /** The share of its height over which it softens at its foot, and how bright it still is there. */
    private static final float FOOT_FADE = 0.12F, FOOT_LEAST = 0.45F;
    /** Pixels between the brighter and dimmer stretches of a shaft, how much they differ, and how fast they sink along the light, in pixels a tick. */
    private static final float STRETCH = 9, STRETCH_DEPTH = 0.45F, SINK = 0.05F;
    /** The share of its height over which it fades away at the top, and over which its front comes down as it first falls. */
    private static final float TOP_FADE = 0.65F, FRONT = 0.4F;
    /** Seen from right above, a shaft narrows to nothing: it fades as the eye nears its axis. */
    private static final float AXIS_FADE = 2.5F;

    private static final float POOL_LIFT = 0.012F;
    /** A pool no wider than this takes the texture of half as many pixels, so they stay as large. */
    private static final float DISH_POOL = 0.5F;
    private static final float POOL_BREATH = 0.12F;

    /** The middle of the drift texture's one whole white pixel, the mote, which the beam's pixels are filled from. */
    private static final float WHITE_U = 19.5F / 24, WHITE_V = 3.5F / 8;

    private static final int MOTES = 14, FEATHERS = 3;
    /** Half of a cell of 8 pixels, each a sixteenth of a block. */
    private static final float MOTE_HALF = 0.25F, FEATHER_HALF = 0.25F;
    private static final float MOTE_TICKS = 170, FEATHER_TICKS = 260;
    private static final float MOTE_FROM = 4.5F, FEATHER_FROM = 5.5F;
    private static final float DRIFT_RING = 0.55F;
    private static final float FEATHER_SWAY = 0.28F, FEATHER_ROCK = 0.7F;

    /**
     * @param origin where in the world the pose it is drawn in stands
     * @param height how high over it the light starts
     * @param drop   how far under it the light lands
     * @param pool   the half width of the pool it leaves there, 0 for none
     * @param shown  how far it has come down, from 0 to 1
     */
    public record Look(Vec3 origin, float time, int seed, float height, float drop, float pool, float shown)
    {
    }

    private BlessedRay()
    {
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/misc/blessed_ray_" + name + ".png");
    }

    public static boolean fallsOn(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(VoidHeartTags.BLESSED_CONTRAPTIONS);
    }

    /** The light on something lying loose in the world, down to whatever ground is under it. */
    public static Look onGround(Level level, Vec3 origin, float partialTicks, int seed, float pool, float shown)
    {
        var from = origin.add(0, 0.1, 0);
        var hit = level.clip(new ClipContext(from, from.subtract(0, GROUND_REACH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        boolean grounded = hit.getType() != HitResult.Type.MISS;
        float drop = grounded ? (float) (origin.y - hit.getLocation().y) : 0;
        return at(level, origin, partialTicks, seed, drop, grounded ? pool : 0, shown);
    }

    /** The light on something held in place, landing where its holder says. */
    public static Look at(Level level, Vec3 origin, float partialTicks, int seed, float drop, float pool, float shown)
    {
        var from = origin.add(0, 0.5, 0);
        var hit = level.clip(new ClipContext(from, from.add(0, REACH, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        float height = hit.getType() == HitResult.Type.MISS ? REACH : (float) Math.min(REACH, hit.getLocation().y - origin.y);
        return new Look(origin, GameClock.looping(level.getGameTime(), partialTicks), seed, height, drop, pool, Mth.clamp(shown, 0, 1));
    }

    /** All a ray may cover, for culling what it falls on. */
    public static AABB bounds(Vec3 origin)
    {
        double side = REACH * LEAN + VEIL_FOOT_HALF;
        return new AABB(origin.x - side, origin.y - GROUND_REACH, origin.z - side, origin.x + side, origin.y + REACH, origin.z + side);
    }

    public static void submit(Look look, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (look.shown <= 0)
            return;
        var eye = camera.pos.subtract(look.origin).toVector3f();

        if (look.pool > 0)
        {
            float landed = Mth.clamp(look.shown * 3 - 2, 0, 1) * (1 - POOL_BREATH + POOL_BREATH * Mth.sin(look.time * SHAFT_BREATH));
            collector.submitCustomGeometry(poseStack, look.pool <= DISH_POOL ? DISH_TINT : POOL_TINT, (pose, buffer) -> pool(look, pose, buffer, color(TINT_RGB, POOL_TINT_ALPHA * landed)));
            collector.submitCustomGeometry(poseStack, look.pool <= DISH_POOL ? DISH : POOL, (pose, buffer) -> pool(look, pose, buffer, color(POOL_RGB, POOL_ALPHA * landed)));
        }
        var beam = beam(look, eye);
        if (beam != null)
        {
            collector.submitCustomGeometry(poseStack, DRIFT_TINT, (pose, buffer) -> beam(beam, pose, buffer, true));
            collector.submitCustomGeometry(poseStack, DRIFT, (pose, buffer) -> beam(beam, pose, buffer, false));
        }
        collector.submitCustomGeometry(poseStack, DRIFT_TINT, (pose, buffer) -> feathers(look, pose, buffer, eye, FEATHER_TINT_ALPHA));
        collector.submitCustomGeometry(poseStack, DRIFT, (pose, buffer) ->
        {
            feathers(look, pose, buffer, eye, FEATHER_ALPHA);
            motes(look, pose, buffer, eye);
        });
    }

    private static float spread(Look look)
    {
        return look.pool <= 0 ? 1 : Mth.clampedLerp(look.pool / FULL_POOL, LEAST_SPREAD, 1);
    }

    /**
     * The beam's pixels, each a level from 0 for none, column by column from its left and its foot up.
     *
     * @param foot   the middle of its foot
     * @param facing how much of it shows from where the eye stands
     */
    private record Beam(byte[] levels, int columns, int rows, Vector3f foot, Vector3f along, Vector3f across, float facing)
    {
        boolean changes(int column, int row)
        {
            return column >= 0 && column < columns && levels[column * rows + row] != levels[column * rows + row - 1];
        }
    }

    private static @Nullable Beam beam(Look look, Vector3f eye)
    {
        // The sheet stands behind the item as the eye sees it
        float away = Mth.sqrt(eye.x * eye.x + eye.z * eye.z);
        float back = away > 1.0E-3F ? BEHIND * Math.min(1, away) / away : 0;
        var foot = new Vector3f(-eye.x * back, -look.drop + POOL_LIFT, -eye.z * back);
        var along = new Vector3f(lean(look, true), 1, lean(look, false)).normalize();
        float length = (look.height + look.drop) / along.y;
        var toEye = new Vector3f(eye).sub(foot);
        var across = new Vector3f(along).cross(toEye);
        float off = across.length();
        if (off < 1.0E-4F || length <= 0)
            return null;
        across.div(off);

        float spread = spread(look), time = look.time;
        float veilFoot = VEIL_FOOT_HALF * spread;
        int columns = 2 * Mth.ceil(Math.max(veilFoot, VEIL_TOP_HALF) / PIXEL);
        int rows = Mth.ceil(length / PIXEL);
        var levels = new byte[columns * rows];
        var shaftAt = new float[SHAFTS];
        var shaftSize = new float[SHAFTS];
        var shaftLight = new float[SHAFTS];
        for (int i = 0; i < SHAFTS; i++)
        {
            float own = random(look.seed, i, 0);
            float angle = Mth.TWO_PI * (i + own * 0.7F) / SHAFTS + time * SHAFT_TURN;
            // Where the shaft stands across the sheet, however far before or behind it
            shaftAt[i] = (Mth.cos(angle) * across.x + Mth.sin(angle) * across.z) * (0.5F + 0.5F * random(look.seed, i, 1));
            shaftSize[i] = 0.7F + 0.6F * random(look.seed, i, 2);
            float breath = 0.5F + 0.5F * Mth.sin(time * SHAFT_BREATH * (0.6F + 0.8F * own) + own * 40);
            shaftLight[i] = SHAFT_LIGHT * Mth.lerp(breath, SHAFT_DIMMEST, 1);
        }

        for (int row = 0; row < rows; row++)
        {
            float up = (row + 0.5F) / rows;
            float strength = strength(look, up);
            if (strength <= 0)
                continue;
            float veilHalf = Mth.lerp(up, veilFoot, VEIL_TOP_HALF);
            float ring = Mth.lerp(up, SHAFT_FOOT_RING * spread, SHAFT_TOP_RING);
            float half = Mth.lerp(up, SHAFT_FOOT_HALF * Mth.sqrt(spread), SHAFT_TOP_HALF);
            for (int column = 0; column < columns; column++)
            {
                float x = (column + 0.5F - columns / 2F) * PIXEL;
                float light = VEIL_LIGHT * Math.max(0, 1 - Math.abs(x) / veilHalf);
                for (int i = 0; i < SHAFTS; i++)
                {
                    float d = (x - shaftAt[i] * ring) / (half * shaftSize[i]);
                    if (d * d < 1)
                        light += (1 - d * d) * shaftLight[i] * (1 - STRETCH_DEPTH * stretch(look.seed, i, column, row + time * SINK));
                }
                levels[column * rows + row] = (byte) Math.min(LEVELS, Math.round(light * strength * LEVELS));
            }
        }
        return new Beam(levels, columns, rows, foot, along, across, Math.min(1, off / toEye.length() * AXIS_FADE));
    }

    /** How dim a shaft is at a pixel, from 0 to 1, in stretches along it that differ from one column to the next. */
    private static float stretch(int seed, int shaft, int column, float row)
    {
        float at = row / STRETCH + random(seed, column, 40 + shaft);
        int cell = Mth.floor(at);
        float part = at - cell;
        return Mth.lerp(part * part * (3 - 2 * part), random(seed, cell, 50 + shaft), random(seed, cell + 1, 50 + shaft));
    }

    private static void beam(Beam beam, PoseStack.Pose pose, VertexConsumer buffer, boolean tint)
    {
        for (int column = 0; column < beam.columns; column++)
        {
            float left = (column - beam.columns / 2F) * PIXEL;
            int start = 0;
            for (int row = 1; row <= beam.rows; row++)
            {
                int level = beam.levels[column * beam.rows + start];
                // Cut where the columns beside it are too, or the corners they don't share leave pinholes
                if (row < beam.rows && !beam.changes(column, row) && !beam.changes(column - 1, row) && !beam.changes(column + 1, row))
                    continue;
                if (level > 0)
                {
                    float share = level / (float) LEVELS;
                    int color = tint ? color(TINT_RGB, BEAM_TINT_ALPHA * share * beam.facing)
                            : color(ARGB.srgbLerp(share, EDGE_RGB, CORE_RGB), BEAM_ALPHA * share * beam.facing);
                    corner(beam, pose, buffer, left, start, color);
                    corner(beam, pose, buffer, left + PIXEL, start, color);
                    corner(beam, pose, buffer, left + PIXEL, row, color);
                    corner(beam, pose, buffer, left, row, color);
                }
                start = row;
            }
        }
    }

    private static void corner(Beam beam, PoseStack.Pose pose, VertexConsumer buffer, float x, int row, int color)
    {
        float y = row * PIXEL;
        vertex(pose, buffer, beam.foot.x + beam.across.x * x + beam.along.x * y, beam.foot.y + beam.across.y * x + beam.along.y * y,
                beam.foot.z + beam.across.z * x + beam.along.z * y, WHITE_U, WHITE_V, color);
    }

    /** How bright the light is at a share of its height: gone at its top, and only as far down as it has come. */
    private static float strength(Look look, float up)
    {
        float fade = Mth.clamp((1 - up) / TOP_FADE, 0, 1);
        float front = Mth.clamp((look.shown * (1 + FRONT) - (1 - up)) / FRONT, 0, 1);
        return fade * fade * (3 - 2 * fade) * front * Mth.lerp(Math.min(1, up / FOOT_FADE), FOOT_LEAST, 1);
    }

    private static float lean(Look look, boolean x)
    {
        float angle = Mth.TWO_PI * random(look.seed, 31, 7);
        return LEAN * (x ? Mth.cos(angle) : Mth.sin(angle));
    }

    private static void pool(Look look, PoseStack.Pose pose, VertexConsumer buffer, int color)
    {
        float y = -look.drop + POOL_LIFT, half = look.pool;
        vertex(pose, buffer, -half, y, half, 0, 1, color);
        vertex(pose, buffer, half, y, half, 1, 1, color);
        vertex(pose, buffer, half, y, -half, 1, 0, color);
        vertex(pose, buffer, -half, y, -half, 0, 0, color);
    }

    private static void motes(Look look, PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye)
    {
        for (int i = 0; i < MOTES; i++)
        {
            float age = Mth.frac(look.time / MOTE_TICKS * (0.7F + 0.6F * random(look.seed, i, 10)) + random(look.seed, i, 11));
            drifting(look, pose, buffer, eye, i, 12, age, Math.min(MOTE_FROM, look.height), 0.06F, MOTE_HALF, 0, 2, color(MOTE_RGB, MOTE_ALPHA * passing(age) * look.shown));
        }
    }

    private static void feathers(Look look, PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, float alpha)
    {
        for (int i = 0; i < FEATHERS; i++)
        {
            float age = Mth.frac(look.time / FEATHER_TICKS + (i + 0.6F * random(look.seed, i, 21)) / FEATHERS);
            // It rocks as it swings from side to side, tipping the way it goes
            float swing = age * 26 + i * 2;
            drifting(look, pose, buffer, eye, i, 22, age, Math.min(FEATHER_FROM, look.height), FEATHER_SWAY * Mth.sin(swing), FEATHER_HALF, FEATHER_ROCK * Mth.cos(swing), i % 2,
                    color(FEATHER_RGB, alpha * passing(age) * look.shown));
        }
    }

    private static float passing(float age)
    {
        return Math.min(1, Math.min(age, 1 - age) * 5);
    }

    /** A small sprite facing the eye, sinking down the light. */
    private static void drifting(Look look, PoseStack.Pose pose, VertexConsumer buffer, Vector3f eye, int index, int salt, float age, float from, float sway, float half, float roll,
                                 int sprite, int color)
    {
        float angle = Mth.TWO_PI * random(look.seed, index, salt);
        float ring = DRIFT_RING * Mth.sqrt(random(look.seed, index, salt + 1));
        float y = Mth.lerp(age, from, -look.drop + half / 2);
        float up = Math.max(0, y);
        var at = new Vector3f(Mth.cos(angle) * ring + lean(look, true) * up, y, Mth.sin(angle) * ring + lean(look, false) * up);
        var toEye = new Vector3f(eye).sub(at);
        if (toEye.lengthSquared() < 1.0E-4F)
            return;
        toEye.normalize();
        var right = new Vector3f(0, 1, 0).cross(toEye);
        if (right.lengthSquared() < 1.0E-4F)
            right.set(1, 0, 0);
        right.normalize();
        var above = new Vector3f(toEye).cross(right);
        at.fma(sway, right);
        float cos = Mth.cos(roll) * half, sin = Mth.sin(roll) * half;
        var r = new Vector3f(right).mul(cos).fma(sin, above);
        var u = new Vector3f(above).mul(cos).fma(-sin, right);
        float u0 = sprite / 3F, u1 = (sprite + 1) / 3F;
        vertex(pose, buffer, at.x - r.x - u.x, at.y - r.y - u.y, at.z - r.z - u.z, u0, 1, color);
        vertex(pose, buffer, at.x + r.x - u.x, at.y + r.y - u.y, at.z + r.z - u.z, u1, 1, color);
        vertex(pose, buffer, at.x + r.x + u.x, at.y + r.y + u.y, at.z + r.z + u.z, u1, 0, color);
        vertex(pose, buffer, at.x - r.x + u.x, at.y - r.y + u.y, at.z - r.z + u.z, u0, 0, color);
    }

    private static float random(int seed, int index, int salt)
    {
        int hash = seed * 73428767 ^ index * 912931 ^ salt * 19349663;
        hash = (hash ^ hash >>> 15) * 0x2C1B3C6D;
        hash = (hash ^ hash >>> 12) * 0x297A2D39;
        return ((hash ^ hash >>> 15) & 0xFFFF) / 65536F;
    }

    private static int color(int rgb, float alpha)
    {
        return ARGB.color(Math.round(Mth.clamp(alpha, 0, 1) * 255), rgb);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
