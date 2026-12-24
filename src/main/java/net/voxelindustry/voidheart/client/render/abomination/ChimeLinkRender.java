package net.voxelindustry.voidheart.client.render.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * While the player looks at a wind chime or a creature bound to one, a thin pale thread of light runs from the chime's tubes to each creature
 * bound to it, sagging and swaying a little, and the chime's ring is traced faintly on the ground at the post's foot. The thread's core and the
 * ring are {@link VoidHeartRenderTypes#MARKER}, blended over what is behind so their lilac holds on grass by day, where additive light washes to
 * white; the soft halo round the core is {@link VoidHeartRenderTypes#GLOW}. Neither writes depth, so the two layers never hide each other, and
 * the ring floats a little over the post's floor. Only while hovering: a couple of rings of {@link #RING_SEGMENTS} quads and
 * {@link #THREAD_SEGMENTS} quads twice over per bound creature.
 */
public class ChimeLinkRender
{
    private static final int   THREAD_SEGMENTS = 28;
    private static final float THREAD_CORE     = 0.018F;
    private static final float THREAD_HALO     = 0.07F;
    private static final int   CORE_COLOR      = 0xC9B2F5;
    private static final int   HALO_COLOR      = 0x8F78B8;
    private static final int   CORE_ALPHA      = 210;
    private static final int   HALO_ALPHA      = 50;
    /** How far the thread's middle hangs below the straight line, per block of its length. */
    private static final double SAG            = 0.06;
    private static final double SWAY           = 0.12;
    private static final float  SWAY_SPEED     = 0.05F;
    /** How far under the ring's centre the thread leaves, among the tubes. */
    private static final double TUBE_DROP      = 0.45;

    private static final int   RING_SEGMENTS = 72;
    private static final float RING_WIDTH    = 0.08F;
    private static final int   RING_COLOR    = 0xBFA9E8;
    private static final int   RING_ALPHA    = 110;
    private static final float RING_LIFT     = 0.04F;

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
            return;
        var chime = hoveredChime(minecraft.hitResult);
        if (chime == null || !(level.getBlockEntity(chime) instanceof WindChimeTile tile))
            return;

        var levelState = context.levelState();
        float partial = levelState.worldPartialTicks;
        float time = GameClock.looping(levelState.gameTime, partial);
        var camera = levelState.cameraRenderState.pos;
        var tubes = tile.ringCenter().subtract(0, TUBE_DROP, 0);

        double reach = AbominationBalance.BELL_REACH + AbominationBalance.VIGIL_RING;
        var bound = level.getEntitiesOfClass(Abomination.class, new AABB(chime).inflate(reach), body -> chime.equals(body.chime()));
        if (bound.isEmpty())
            return;

        List<Double> rings = new ArrayList<>();
        for (var body : bound)
            if (!rings.contains(body.ring()))
                rings.add(body.ring());

        var foot = Vec3.atBottomCenterOf(chime).add(0, RING_LIFT, 0);
        var threads = new ArrayList<Vec3[]>();
        for (var body : bound)
            threads.add(thread(tubes, body.getPosition(partial).add(0, body.getBbHeight() * 0.6, 0), time + body.getId() * 37));

        var collector = context.submitNodeCollector();
        collector.submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var points : threads)
                strip(pose, buffer, points, camera, THREAD_HALO, ARGB.color(HALO_ALPHA, HALO_COLOR));
        });
        collector.submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (double radius : rings)
                drawRing(pose, buffer, foot, radius, camera);
            for (var points : threads)
                strip(pose, buffer, points, camera, THREAD_CORE, ARGB.color(CORE_ALPHA, CORE_COLOR));
        });
    }

    private static BlockPos hoveredChime(HitResult hit)
    {
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Abomination body)
            return body.chime();
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK)
        {
            var level = Minecraft.getInstance().level;
            var state = level.getBlockState(blockHit.getBlockPos());
            if (state.getBlock() instanceof WindChimeBlock)
                return WindChimeBlock.base(blockHit.getBlockPos(), state);
        }
        return null;
    }

    /** The thread's points from the tubes to the creature, hanging in a shallow curve that sways across its span. */
    private static Vec3[] thread(Vec3 from, Vec3 to, float time)
    {
        var span = to.subtract(from);
        double length = span.length();
        var across = new Vec3(-span.z, 0, span.x);
        across = across.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : across.normalize();

        var points = new Vec3[THREAD_SEGMENTS + 1];
        for (int i = 0; i <= THREAD_SEGMENTS; i++)
        {
            double t = (double) i / THREAD_SEGMENTS;
            double bow = 4 * t * (1 - t);
            double sway = Math.sin(time * SWAY_SPEED + t * 3) * SWAY * bow;
            points[i] = from.add(span.scale(t)).add(0, -SAG * length * bow, 0).add(across.scale(sway));
        }
        return points;
    }

    /** A ribbon through the points turned to face the camera, each point's edges shared by the two segments meeting there. */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, Vec3 camera, float halfWidth, int color)
    {
        var left = new Vector3f[points.length];
        var right = new Vector3f[points.length];
        for (int i = 0; i < points.length; i++)
        {
            var along = points[Math.min(i + 1, points.length - 1)].subtract(points[Math.max(i - 1, 0)]);
            var at = points[i].subtract(camera);
            var side = along.cross(at);
            side = side.lengthSqr() < 1.0E-8 ? new Vec3(0, 1, 0) : side.normalize();
            left[i] = new Vector3f((float) (at.x + side.x * halfWidth), (float) (at.y + side.y * halfWidth), (float) (at.z + side.z * halfWidth));
            right[i] = new Vector3f((float) (at.x - side.x * halfWidth), (float) (at.y - side.y * halfWidth), (float) (at.z - side.z * halfWidth));
        }
        for (int i = 0; i < points.length - 1; i++)
        {
            buffer.addVertex(pose, left[i]).setColor(color);
            buffer.addVertex(pose, right[i]).setColor(color);
            buffer.addVertex(pose, right[i + 1]).setColor(color);
            buffer.addVertex(pose, left[i + 1]).setColor(color);
        }
    }

    private static void drawRing(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, double radius, Vec3 camera)
    {
        int color = ARGB.color(RING_ALPHA, RING_COLOR);
        var c = center.subtract(camera);
        for (int i = 0; i < RING_SEGMENTS; i++)
        {
            float a0 = Mth.TWO_PI * i / RING_SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / RING_SEGMENTS;
            float inner = (float) radius - RING_WIDTH / 2, outer = (float) radius + RING_WIDTH / 2;
            float x = (float) c.x, y = (float) c.y, z = (float) c.z;
            buffer.addVertex(pose, x + Mth.cos(a0) * inner, y, z + Mth.sin(a0) * inner).setColor(color);
            buffer.addVertex(pose, x + Mth.cos(a0) * outer, y, z + Mth.sin(a0) * outer).setColor(color);
            buffer.addVertex(pose, x + Mth.cos(a1) * outer, y, z + Mth.sin(a1) * outer).setColor(color);
            buffer.addVertex(pose, x + Mth.cos(a1) * inner, y, z + Mth.sin(a1) * inner).setColor(color);
        }
    }
}
