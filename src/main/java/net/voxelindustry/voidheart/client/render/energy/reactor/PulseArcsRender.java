package net.voxelindustry.voidheart.client.render.energy.reactor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorPulsePayload;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Red arcs crawling over the blocks a failed reactor's pulse shut down, as if their power were shorted out. Each block takes two or three arcs at
 * once, then fresh ones at random, thinning out over {@value #STRIKE_WINDOW} ticks. Each arc lies a hair off one face, jagged with a branch, and may
 * wrap over an edge onto the next face; now and then one leaps to a neighbouring struck block. Dark pylons go on arcing in a short burst every few
 * seconds while a dead zone still covers them.
 * <p>
 * Render type: additive {@code GLOW}, writing no depth, so overlapping arcs blend in any order and nothing fights the face below, {@value #FACE_OFFSET}
 * off it. Each arc is one strip lying on its face, its pieces sharing their joints. Per frame: at most {@value #MAX_DRAWN} blocks near the camera, a
 * few live arcs each of about 20 quads, rebuilt from their seeds; nothing cached beyond each block's planned strikes.
 */
public final class PulseArcsRender
{
    // Void Stall's dark red, around a pale red-white core
    static final int HALO_RGB = 0xC8323A;
    static final int CORE_RGB = 0xFFA89E;

    private static final float FACE_OFFSET   = 0.02F;
    /** Half-widths: the core about half a block pixel across, the halo about a pixel and a half. */
    private static final float CORE_WIDTH    = 0.015F;
    private static final float HALO_WIDTH    = 0.045F;
    private static final float END_WIDTH     = 0.35F;
    private static final float CORE_ALPHA    = 0.9F;
    private static final float HALO_ALPHA    = 0.6F;
    private static final float FLICKER       = 0.35F;

    private static final int   JOINTS        = 6;
    private static final float JITTER        = 0.11F;
    private static final float MIN_LENGTH    = 0.6F;
    private static final float MAX_LENGTH    = 1.2F;
    private static final int   BRANCH_JOINTS = 3;
    private static final float BRANCH_LENGTH = 0.32F;

    /** How long a struck block goes on taking fresh arcs, in ticks, and how many it takes at once at first. */
    private static final int STRIKE_WINDOW = 60;
    private static final int FIRST_STRIKES_MIN = 2;
    private static final int FIRST_STRIKES_MAX = 3;
    private static final int FIRST_SPREAD      = 3;
    private static final int MIN_LIFE          = 3;
    private static final int MAX_LIFE          = 6;
    private static final float MIN_GAP         = 2;
    private static final float MAX_GAP         = 6;
    /** How much longer gaps grow toward the window's end, so strikes thin out. */
    private static final float GAP_GROWTH      = 1.5F;

    private static final float JUMP_CHANCE = 0.15F;
    private static final float JUMP_REACH  = 4;

    /** A dark pylon's bursts while a dead zone covers it: one every so many ticks, each a couple of arcs. */
    private static final int PYLON_MIN_GAP    = 80;
    private static final int PYLON_MAX_GAP    = 200;
    private static final int PYLON_BURST      = 2;

    private static final double DRAW_RANGE = 64;
    private static final int    MAX_DRAWN  = 256;

    private record Strike(int at, int life, long seed)
    {
    }

    private record Struck(BlockPos pos, long start, boolean pylon, List<Strike> strikes, @Nullable BlockPos neighbour, long seed)
    {
    }

    private static final List<Struck> STRUCK = new ArrayList<>();
    private static @Nullable ClientLevel shownIn;

    private PulseArcsRender()
    {
    }

    /** How many struck blocks are still arcing or kept to arc, and how many of those are pylons, for the game tests. */
    public static int arcing(boolean pylons)
    {
        return (int) STRUCK.stream().filter(struck -> !pylons || struck.pylon()).count();
    }

    public static void receive(ReactorPulsePayload payload)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return;
        if (shownIn != level)
        {
            STRUCK.clear();
            shownIn = level;
        }
        var now = level.getGameTime();
        var random = RandomSource.create(now * 31 + payload.shutDown().size());
        var pylons = new HashSet<>(payload.pylons());
        var struck = new LinkedHashSet<>(payload.shutDown());
        struck.addAll(payload.pylons());
        var all = List.copyOf(struck);
        for (var pos : all)
        {
            net.voxelindustry.voidheart.client.render.portal.PortalSurfaces.shudder(pos);
            var seed = random.nextLong();
            STRUCK.add(new Struck(pos, now, pylons.contains(pos), plan(RandomSource.create(seed)), neighbourOf(pos, all), seed));
        }
        StallSparks.receive(payload, now);
    }

    /**
     * The strikes a block takes: two or three at once, then fresh ones further and further apart.
     */
    private static List<Strike> plan(RandomSource random)
    {
        var strikes = new ArrayList<Strike>();
        int first = FIRST_STRIKES_MIN + random.nextInt(FIRST_STRIKES_MAX - FIRST_STRIKES_MIN + 1);
        int last = 0;
        for (int i = 0; i < first; i++)
        {
            last = random.nextInt(FIRST_SPREAD + 1);
            strikes.add(new Strike(last, life(random), random.nextLong()));
        }
        float at = last;
        while (true)
        {
            at += (MIN_GAP + random.nextFloat() * (MAX_GAP - MIN_GAP)) * (1 + GAP_GROWTH * at / STRIKE_WINDOW);
            if (at >= STRIKE_WINDOW)
                break;
            strikes.add(new Strike(Math.round(at), life(random), random.nextLong()));
        }
        return strikes;
    }

    private static int life(RandomSource random)
    {
        return MIN_LIFE + random.nextInt(MAX_LIFE - MIN_LIFE + 1);
    }

    private static @Nullable BlockPos neighbourOf(BlockPos pos, List<BlockPos> struck)
    {
        BlockPos best = null;
        double bestDistance = JUMP_REACH * JUMP_REACH;
        for (var other : struck)
        {
            var distance = other.distSqr(pos);
            if (!other.equals(pos) && distance <= bestDistance)
            {
                bestDistance = distance;
                best = other;
            }
        }
        return best;
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        if (STRUCK.isEmpty())
            return;
        var level = Minecraft.getInstance().level;
        if (level == null || level != shownIn)
        {
            STRUCK.clear();
            return;
        }
        var levelState = context.levelState();
        long now = levelState.gameTime;
        STRUCK.removeIf(struck -> now - struck.start() > STRIKE_WINDOW + MAX_LIFE && !(struck.pylon() && darkened(struck.pos(), now)));
        if (STRUCK.isEmpty())
            return;

        var camera = levelState.cameraRenderState.pos;
        var near = STRUCK.stream()
                .filter(struck -> camera.distanceToSqr(Vec3.atCenterOf(struck.pos())) <= DRAW_RANGE * DRAW_RANGE)
                .limit(MAX_DRAWN)
                .toList();
        if (near.isEmpty())
            return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var struck : near)
                draw(pose, buffer, struck, now, camera);
        });
    }

    private static boolean darkened(BlockPos pos, long now)
    {
        for (var scar : ShownReactorScars.shown())
            if (scar.deadCovers(pos.getX(), pos.getY(), pos.getZ(), now))
                return true;
        return false;
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Struck struck, long now, Vec3 camera)
    {
        long age = now - struck.start();
        for (var strike : struck.strikes())
        {
            if (age < strike.at() || age >= strike.at() + strike.life())
                continue;
            // Later strikes are fainter, so the block settles
            var settle = 1 - 0.5F * strike.at() / STRIKE_WINDOW;
            strike(pose, buffer, struck, strike.seed(), age - strike.at(), strike.life(), settle, camera);
        }

        if (struck.pylon() && age > STRIKE_WINDOW && darkened(struck.pos(), now))
        {
            // Each window of the widest gap holds one burst, somewhere in it
            long window = (age - STRIKE_WINDOW) / PYLON_MAX_GAP;
            var random = RandomSource.create(struck.seed() ^ window * 0x9E3779B97F4A7C15L);
            long burstAt = STRIKE_WINDOW + window * PYLON_MAX_GAP + random.nextInt(PYLON_MAX_GAP - PYLON_MIN_GAP + 1);
            for (int i = 0; i < PYLON_BURST; i++)
            {
                int life = life(random);
                long seed = random.nextLong();
                long into = age - burstAt - i;
                if (into >= 0 && into < life)
                    strike(pose, buffer, struck, seed, (int) into, life, 1, camera);
            }
        }
    }

    private static void strike(PoseStack.Pose pose, VertexConsumer buffer, Struck struck, long seed, long into, int life, float settle, Vec3 camera)
    {
        var random = RandomSource.create(seed);
        // Never the underside, which mostly lies on the ground
        var face = Direction.values()[1 + random.nextInt(5)];
        var flicker = 1 - FLICKER * RandomSource.create(seed + into * 7919).nextFloat();
        var fade = settle * flicker * (into >= life - 2 ? 0.55F : 1);

        // Block corner relative to the camera, subtracted in double so it holds still far from the origin
        var origin = new Vector3f((float) (struck.pos().getX() - camera.x), (float) (struck.pos().getY() - camera.y), (float) (struck.pos().getZ() - camera.z));

        float u = 0.15F + random.nextFloat() * 0.7F;
        float v = 0.15F + random.nextFloat() * 0.7F;
        var angle = random.nextFloat() * Mth.TWO_PI;
        var length = MIN_LENGTH + random.nextFloat() * (MAX_LENGTH - MIN_LENGTH);
        var points = jagged(random, u, v, angle, length, JOINTS);
        path(pose, buffer, origin, face, points, fade);

        // A short branch off one of its middle joints
        var from = points.get(2 + random.nextInt(JOINTS - 3));
        var branchAngle = angle + (random.nextBoolean() ? 1 : -1) * (0.5F + random.nextFloat() * 0.4F);
        var branch = jagged(random, from[0], from[1], branchAngle, BRANCH_LENGTH, BRANCH_JOINTS);
        path(pose, buffer, origin, face, branch, fade * 0.8F);

        if (struck.neighbour() != null && random.nextFloat() < JUMP_CHANCE)
            jump(pose, buffer, struck.pos(), struck.neighbour(), random, fade, camera);
    }

    /**
     * Joints along a line on a face, in its own two coordinates, each pushed aside at random.
     */
    private static List<float[]> jagged(RandomSource random, float u, float v, float angle, float length, int joints)
    {
        var points = new ArrayList<float[]>();
        var du = Mth.cos(angle);
        var dv = Mth.sin(angle);
        for (int i = 0; i <= joints; i++)
        {
            var along = length * i / joints;
            var aside = i == 0 ? 0 : (random.nextFloat() * 2 - 1) * JITTER;
            points.add(new float[]{u + du * along - dv * aside, v + dv * along + du * aside});
        }
        return points;
    }

    /** A joint of an arc, camera-relative, with the normal of the surface it lies on, or the way to the camera for one in the air. */
    private record Joint(Vector3f pos, Vector3f normal)
    {
    }

    /**
     * An arc on a block, laid as one strip through its joints. Where a piece crosses a face's edge a joint is set on the edge, so the strip folds round
     * it instead of cutting across the corner into the block.
     */
    private static void path(PoseStack.Pose pose, VertexConsumer buffer, Vector3f origin, Direction face, List<float[]> points, float fade)
    {
        var joints = new ArrayList<Joint>();
        for (int i = 0; i < points.size(); i++)
        {
            var point = points.get(i);
            if (i > 0)
            {
                var previous = points.get(i - 1);
                var crossings = new ArrayList<Float>();
                for (int axis = 0; axis < 2; axis++)
                    for (float edge = 0; edge <= 1; edge++)
                        if ((previous[axis] - edge) * (point[axis] - edge) < 0)
                            crossings.add((edge - previous[axis]) / (point[axis] - previous[axis]));
                crossings.sort(null);
                for (var t : crossings)
                    joints.add(onBlock(origin, face, Mth.lerp(t, previous[0], point[0]), Mth.lerp(t, previous[1], point[1])));
            }
            joints.add(onBlock(origin, face, point[0], point[1]));
        }
        strip(pose, buffer, joints, fade, HALO_WIDTH, CORE_WIDTH);
    }

    /**
     * A point of a face in its own coordinates, past its edge wrapped over onto the next face, all a hair off the block, with the normal of the face
     * it ends up on.
     */
    private static Joint onBlock(Vector3f origin, Direction face, float u, float v)
    {
        var normal = faceNormal(face);
        var a = tangent(face, true);
        var b = tangent(face, false);
        var cu = Mth.clamp(u, 0, 1);
        var cv = Mth.clamp(v, 0, 1);
        var overU = u - cu;
        var overV = v - cv;
        var point = new Vector3f(origin).add(0.5F, 0.5F, 0.5F)
                .add(new Vector3f(normal).mul(0.5F))
                .add(new Vector3f(a).mul(cu - 0.5F))
                .add(new Vector3f(b).mul(cv - 0.5F));
        // Over the edge the arc runs down the next face, back along the normal, and keeps off that face instead
        var over = Math.min(1, Math.abs(overU) + Math.abs(overV));
        point.sub(new Vector3f(normal).mul(over));
        if (over == 0)
        {
            point.add(new Vector3f(normal).mul(FACE_OFFSET));
            return new Joint(point, normal);
        }
        var outward = new Vector3f(a).mul(Math.signum(overU)).add(new Vector3f(b).mul(Math.signum(overV))).normalize();
        point.add(new Vector3f(outward).mul(FACE_OFFSET));
        return new Joint(point, outward);
    }

    private static Vector3f faceNormal(Direction face)
    {
        return new Vector3f(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    private static Vector3f tangent(Direction face, boolean first)
    {
        return switch (face.getAxis())
        {
            case X -> first ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, 1);
            case Y -> first ? new Vector3f(1, 0, 0) : new Vector3f(0, 0, 1);
            case Z -> first ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        };
    }

    /**
     * A jagged leap from the face of one struck block toward another, through the air, facing the camera.
     */
    private static void jump(PoseStack.Pose pose, VertexConsumer buffer, BlockPos from, BlockPos to, RandomSource random, float fade, Vec3 camera)
    {
        var start = faceToward(from, to, camera);
        var end = faceToward(to, from, camera);
        var axis = new Vector3f(end).sub(start);
        var side = new Vector3f(axis).cross(Math.abs(axis.normalize(new Vector3f()).y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        var up = new Vector3f(side).cross(axis).normalize();
        int count = Math.max(JOINTS, Mth.ceil(axis.length() * 3));
        var joints = new ArrayList<Joint>();
        for (int i = 0; i <= count; i++)
        {
            var point = new Vector3f(start).lerp(end, i / (float) count);
            if (i > 0 && i < count)
                point.add(new Vector3f(side).mul((random.nextFloat() * 2 - 1) * JITTER * 2))
                        .add(new Vector3f(up).mul((random.nextFloat() * 2 - 1) * JITTER * 2));
            joints.add(facingCamera(point));
        }
        strip(pose, buffer, joints, fade * 0.85F, HALO_WIDTH, CORE_WIDTH);
    }

    private static Vector3f faceToward(BlockPos from, BlockPos to, Vec3 camera)
    {
        var delta = Vec3.atLowerCornerOf(to.subtract(from));
        var face = Direction.getApproximateNearest(delta.x, delta.y, delta.z);
        return new Vector3f((float) (from.getX() + 0.5 + face.getStepX() * (0.5 + FACE_OFFSET) - camera.x),
                (float) (from.getY() + 0.5 + face.getStepY() * (0.5 + FACE_OFFSET) - camera.y),
                (float) (from.getZ() + 0.5 + face.getStepZ() * (0.5 + FACE_OFFSET) - camera.z));
    }

    /** A joint in the air, its strip turned to the camera, which stands at the origin of camera-relative space. */
    private static Joint facingCamera(Vector3f point)
    {
        var toCamera = new Vector3f(point).negate();
        return new Joint(point, toCamera.lengthSquared() < 1e-6F ? new Vector3f(0, 1, 0) : toCamera.normalize());
    }

    /**
     * A short streak through the air facing the camera, as a spark's, in camera-relative space.
     */
    static void streak(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to, float fade, float haloWidth, float coreWidth)
    {
        strip(pose, buffer, List.of(facingCamera(from), facingCamera(to)), fade, haloWidth, coreWidth);
    }

    /**
     * An arc as one strip through its joints: a dark-red halo and a pale core, each lying flat on the surface under it. Neighbouring pieces share the
     * edge at their joint, turned halfway between them, so the arc bends without gaps or overlaps that additive blending would show as breaks and knots.
     * It narrows to its ends. Widths are half-widths.
     */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, List<Joint> joints, float fade, float haloWidth, float coreWidth)
    {
        int count = joints.size();
        if (count < 2)
            return;
        var sides = new Vector3f[count];
        for (int i = 0; i < count; i++)
        {
            var before = joints.get(Math.max(0, i - 1)).pos();
            var after = joints.get(Math.min(count - 1, i + 1)).pos();
            var tangent = new Vector3f(after).sub(before);
            var side = tangent.lengthSquared() < 1e-8F ? new Vector3f() : new Vector3f(tangent).cross(joints.get(i).normal());
            sides[i] = side.lengthSquared() < 1e-8F ? (i > 0 ? sides[i - 1] : new Vector3f(0, 1, 0)) : side.normalize();
        }
        var halo = ARGB.color(Math.round(255 * Math.min(1, HALO_ALPHA * fade)), HALO_RGB);
        var core = ARGB.color(Math.round(255 * Math.min(1, CORE_ALPHA * fade)), CORE_RGB);
        for (var layer = 0; layer < 2; layer++)
        {
            var width = layer == 0 ? haloWidth : coreWidth;
            var color = layer == 0 ? halo : core;
            for (int i = 0; i + 1 < count; i++)
            {
                var a = joints.get(i).pos();
                var b = joints.get(i + 1).pos();
                var wa = new Vector3f(sides[i]).mul(width * taper(i, count));
                var wb = new Vector3f(sides[i + 1]).mul(width * taper(i + 1, count));
                buffer.addVertex(pose, a.x - wa.x, a.y - wa.y, a.z - wa.z).setColor(color);
                buffer.addVertex(pose, a.x + wa.x, a.y + wa.y, a.z + wa.z).setColor(color);
                buffer.addVertex(pose, b.x + wb.x, b.y + wb.y, b.z + wb.z).setColor(color);
                buffer.addVertex(pose, b.x - wb.x, b.y - wb.y, b.z - wb.z).setColor(color);
            }
        }
    }

    /** How wide an arc is at a joint, narrowing to {@value #END_WIDTH} of itself at either end. */
    private static float taper(int joint, int count)
    {
        return joint == 0 || joint == count - 1 ? END_WIDTH : 1;
    }
}
