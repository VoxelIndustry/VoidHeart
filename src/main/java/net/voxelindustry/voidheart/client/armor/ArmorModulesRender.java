package net.voxelindustry.voidheart.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.LeapingArc;
import net.voxelindustry.voidheart.client.render.energy.grid.FieldShellRender;
import net.voxelindustry.voidheart.client.render.blight.FoldLook;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.armor.ArcConductor;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import net.voxelindustry.voidheart.common.content.armor.WalkingPylons;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the Void Armor's three late modules show of themselves in the world.
 * <ul>
 *     <li>The arc conductor's arc: a jagged strike from the frame's hand to the first mob and on from mob to mob, all at once, in the wings' violet-white.
 *     It holds {@value #ARC_HOLD} ticks, its jag changing every {@value #ARC_REJAG} ticks, then breaks into leaps running down it as it fades over
 *     {@value #ARC_FADE} ticks. Its core and halo are added light, so it glows by night, over a dark violet sheath blended under them, so it keeps its hue
 *     against the sky by day.</li>
 *     <li>The walking pylon's field: a standing pylon's strand of light at the field's edge on the ground, at half its strength, following the wearer, faded in
 *     when switched on and out when off or cut.</li>
 *     <li>The inertial anchor's hold: a pale Stillness-blue ripple spreading a block out on the ground from the frame's feet as a blow is soaked.</li>
 * </ul>
 * Synced changes are timed from when this client sees them, since its clock can trail the server's. Per frame, at worst: about 150 quads an arc, 500
 * a ring, rebuilt each {@value #RING_REBUILD_TICKS} ticks or when its wearer has moved, and 24 for a ripple.
 */
public final class ArmorModulesRender
{
    // The arc
    private static final float ARC_HOLD        = 4;
    private static final float ARC_FADE        = 6;
    private static final int   ARC_REJAG       = 2;
    private static final float JOINT_SPACING   = 0.9F;
    private static final int   MIN_JOINTS      = 4;
    private static final float JOINT_OFFSET    = 0.3F;
    private static final float CORE_WIDTH      = 0.03F;
    private static final float HALO_WIDTH      = 0.09F;
    private static final float SHEATH_WIDTH    = 0.13F;
    private static final int   CORE_RGB        = 0xE6DAFF;
    private static final int   HALO_RGB        = 0x9C78FF;
    private static final int   SHEATH_RGB      = 0x3C2178;
    private static final float CORE_ALPHA      = 0.9F;
    private static final float HALO_ALPHA      = 0.35F;
    private static final float SHEATH_ALPHA    = 0.45F;
    /** Chance a stretch of arc throws a short fork, and how long one is. */
    private static final float FORK_CHANCE     = 0.35F;
    private static final float FORK_LENGTH     = 0.7F;
    private static final float LEAP_LENGTH     = 1.2F;
    private static final float LEAP_WIDEN      = 1.7F;

    // The walking pylon's ring
    private static final float RING_SHARE        = 0.5F;
    private static final float RING_FADE_IN      = 5;
    private static final float RING_FADE_OUT     = 10;
    private static final int   RING_REBUILD_TICKS = 40;
    /** Blocks the wearer may walk before the ring is laid on the ground again. */
    private static final double RING_REBUILD_MOVE = 0.75;

    // The anchor's ripple
    private static final float RIPPLE_TICKS   = 10;
    private static final float RIPPLE_FROM    = 0.45F;
    private static final float RIPPLE_TO      = 1.35F;
    private static final float RIPPLE_WIDTH   = 0.06F;
    private static final float RIPPLE_LIFT    = 0.02F;
    private static final int   RIPPLE_RGB     = 0x7FB8FF;
    private static final int   RIPPLE_ALPHA   = 170;
    private static final int   RIPPLE_STEPS   = 3;
    private static final int   RIPPLE_SEGMENTS = 24;

    /** Ticks past which a synced arc or hold first seen is old news rather than new. */
    private static final long STALE_TICKS = 40;

    /** When this client first saw each arc, by its seed. */
    private static final Map<Long, Double> ARCS_SEEN    = new HashMap<>();
    /** When this client first saw each hold, by its wearer, and which hold that was. */
    private static final Map<UUID, double[]> HOLDS_SEEN = new HashMap<>();
    private static final Map<UUID, Ring>     RINGS      = new HashMap<>();
    /** The world all of the above were seen in: a new one starts its clock over, so they are forgotten with it. */
    private static @Nullable Object seenIn;

    private static final class Ring
    {
        List<@Nullable Vec3> points = List.of();
        Vec3   builtAround = Vec3.ZERO;
        double builtAt     = Double.NEGATIVE_INFINITY;
        boolean on;
        double  changedAt  = Double.NEGATIVE_INFINITY;
    }

    private record Shown(List<Vec3> points, long seed, float age)
    {
    }

    private record Ripple(Vec3 feet, float age)
    {
    }

    private record ShownRing(Ring ring, Vec3 center, float fade, long seed)
    {
    }

    private ArmorModulesRender()
    {
    }

    /** Forgets the level and what was seen in it, on leaving a world. */
    public static void clear()
    {
        seenIn = null;
        ARCS_SEEN.clear();
        HOLDS_SEEN.clear();
        RINGS.clear();
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null)
        {
            clear();
            return;
        }
        if (seenIn != level)
        {
            seenIn = level;
            ARCS_SEEN.clear();
            HOLDS_SEEN.clear();
            RINGS.clear();
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double now = FoldLook.now(level, partial);
        var camera = context.levelState().cameraRenderState.pos;

        var arcs = new ArrayList<Shown>();
        var ripples = new ArrayList<Ripple>();
        var rings = new ArrayList<ShownRing>();
        var seenArcs = new java.util.HashSet<Long>();
        for (var player : level.players())
        {
            arc(player, now, arcs, seenArcs);
            ripple(player, partial, now, ripples);
            ring(player, partial, now, rings);
        }
        ARCS_SEEN.keySet().retainAll(seenArcs);
        RINGS.keySet().removeIf(id -> level.getPlayerByUUID(id) == null);

        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        float time = GameClock.looping(level.getGameTime(), partial);
        if (!arcs.isEmpty())
        {
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                for (var arc : arcs)
                    drawArc(pose, buffer, arc, camera, true);
            });
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                for (var arc : arcs)
                    drawArc(pose, buffer, arc, camera, false);
            });
        }
        // The ground's strand alone: a sphere held round its wearer as long as it is on would be all they see
        var fields = new ArrayList<FieldShellRender.Shown>();
        for (var ring : rings)
            fields.add(new FieldShellRender.Shown(ring.center(), ArmorBalance.WALKING_PYLON_RADIUS, 1, Mth.TWO_PI * ArmorBalance.WALKING_PYLON_RADIUS,
                    ring.ring().points, ring.center().subtract(ring.ring().builtAround).multiply(1, 0, 1), ring.fade() * RING_SHARE, 1,
                    FieldShellRender.AZURIUM, false, ring.seed()));
        FieldShellRender.submit(context, fields, camera, time);
        if (!ripples.isEmpty())
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                for (var ripple : ripples)
                    drawRipple(pose, buffer, ripple, camera);
            });
    }

    // The arc

    private static void arc(Player player, double now, List<Shown> arcs, java.util.Set<Long> seen)
    {
        var arc = player.getAttached(ArcConductor.ARC);
        if (arc == null || arc.points().size() < 2)
            return;
        double first = ARCS_SEEN.computeIfAbsent(arc.seed(), seed -> stale(player, arc.at()) ? Double.NEGATIVE_INFINITY : now);
        float age = (float) (now - first);
        if (age > ARC_HOLD + ARC_FADE)
        {
            seen.add(arc.seed());
            return;
        }
        seen.add(arc.seed());
        arcs.add(new Shown(arc.points(), arc.seed(), age));
    }

    private static void drawArc(PoseStack.Pose pose, VertexConsumer buffer, Shown arc, Vec3 camera, boolean sheath)
    {
        float fading = Math.clamp((arc.age() - ARC_HOLD) / ARC_FADE, 0, 1);
        float fade = 1 - fading;
        // Past its hold, leaps run down every stretch at once as it breaks up
        float leap = arc.age() > ARC_HOLD ? fading : -1;
        int jag = (int) (arc.age() / ARC_REJAG);
        var points = arc.points();
        for (int i = 0; i + 1 < points.size(); i++)
        {
            var from = relative(points.get(i), camera);
            var to = relative(points.get(i + 1), camera);
            stretch(pose, buffer, from, to, arc.seed() * 31 + i * 977L + jag, leap, fade, sheath);
        }
    }

    /** One jagged stretch of arc from a point to the next, with a short fork now and then. */
    private static void stretch(PoseStack.Pose pose, VertexConsumer buffer, Vector3f start, Vector3f end, long seed, float leap, float fade, boolean sheath)
    {
        var axis = new Vector3f(end).sub(start);
        float length = axis.length();
        if (length < 0.2F)
            return;
        axis.div(length);
        var side = new Vector3f(axis).cross(Math.abs(axis.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        var up = new Vector3f(side).cross(axis).normalize();

        int joints = Math.max(MIN_JOINTS, Mth.ceil(length / JOINT_SPACING));
        var random = RandomSource.create(seed);
        var points = new Vector3f[joints + 1];
        for (int i = 0; i <= joints; i++)
        {
            var point = new Vector3f(start).lerp(end, i / (float) joints);
            if (i > 0 && i < joints)
            {
                point.add(new Vector3f(side).mul((random.nextFloat() * 2 - 1) * JOINT_OFFSET));
                point.add(new Vector3f(up).mul((random.nextFloat() * 2 - 1) * JOINT_OFFSET));
            }
            points[i] = point;
        }

        for (int i = 0; i < joints; i++)
        {
            float along = (i + 0.5F) / joints * length;
            float lit = leap < 0 ? 0 : Math.max(0, 1 - Math.abs(along - (leap * (length + LEAP_LENGTH) - LEAP_LENGTH / 2)) / (LEAP_LENGTH / 2));
            piece(pose, buffer, points[i], points[i + 1], side, up, 1 + (LEAP_WIDEN - 1) * lit, fade, lit, sheath);
        }

        if (random.nextFloat() < FORK_CHANCE)
        {
            int from = 1 + random.nextInt(Math.max(1, joints - 1));
            var root = points[Math.min(from, joints - 1)];
            var out = new Vector3f(side).mul(random.nextFloat() * 2 - 1).add(new Vector3f(up).mul(random.nextFloat() * 2 - 1)).add(new Vector3f(axis).mul(0.6F));
            if (out.lengthSquared() > 1E-4F)
            {
                var tip = new Vector3f(root).add(out.normalize().mul(FORK_LENGTH));
                piece(pose, buffer, root, tip, side, up, 0.7F, fade * 0.7F, 0, sheath);
            }
        }
    }

    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to, Vector3f side, Vector3f up, float widen, float fade,
                              float lit, boolean sheath)
    {
        if (sheath)
        {
            LeapingArc.ribbon(pose, buffer, from, to, side, up, SHEATH_WIDTH * widen, alpha(SHEATH_ALPHA * fade, SHEATH_RGB));
            return;
        }
        LeapingArc.ribbon(pose, buffer, from, to, side, up, HALO_WIDTH * widen, alpha(HALO_ALPHA * fade * (1 + lit), HALO_RGB));
        LeapingArc.ribbon(pose, buffer, from, to, side, up, CORE_WIDTH * widen, alpha(CORE_ALPHA * fade, ARGB.srgbLerp(0.6F * lit, CORE_RGB, 0xFFFFFF)));
    }

    // The anchor's ripple

    private static void ripple(Player player, float partial, double now, List<Ripple> ripples)
    {
        var held = player.getAttached(InertialAnchor.HELD_AT);
        if (held == null)
            return;
        var seen = HOLDS_SEEN.get(player.getUUID());
        if (seen == null || seen[0] != held)
        {
            seen = new double[] { held, stale(player, held) ? Double.NEGATIVE_INFINITY : now };
            HOLDS_SEEN.put(player.getUUID(), seen);
        }
        float age = (float) (now - seen[1]);
        if (age <= RIPPLE_TICKS)
            ripples.add(new Ripple(player.getPosition(partial), age));
    }

    private static void drawRipple(PoseStack.Pose pose, VertexConsumer buffer, Ripple ripple, Vec3 camera)
    {
        float u = Math.clamp(ripple.age() / RIPPLE_TICKS, 0, 1);
        float radius = RIPPLE_FROM + (RIPPLE_TO - RIPPLE_FROM) * u;
        // Fades in a few flat steps rather than smoothly
        float step = (float) Math.ceil((1 - u) * RIPPLE_STEPS) / RIPPLE_STEPS;
        int color = ARGB.color(Math.round(RIPPLE_ALPHA * step), RIPPLE_RGB);
        var center = relative(ripple.feet().add(0, RIPPLE_LIFT, 0), camera);
        for (int i = 0; i < RIPPLE_SEGMENTS; i++)
        {
            double a0 = Math.PI * 2 * i / RIPPLE_SEGMENTS, a1 = Math.PI * 2 * (i + 1) / RIPPLE_SEGMENTS;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float inner = radius - RIPPLE_WIDTH, outer = radius + RIPPLE_WIDTH;
            buffer.addVertex(pose, center.x + c0 * inner, center.y, center.z + s0 * inner).setColor(color);
            buffer.addVertex(pose, center.x + c1 * inner, center.y, center.z + s1 * inner).setColor(color);
            buffer.addVertex(pose, center.x + c1 * outer, center.y, center.z + s1 * outer).setColor(color);
            buffer.addVertex(pose, center.x + c0 * outer, center.y, center.z + s0 * outer).setColor(color);
        }
    }

    // The walking pylon's ring

    private static void ring(Player player, float partial, double now, List<ShownRing> rings)
    {
        boolean on = WalkingPylons.on(player);
        var ring = RINGS.get(player.getUUID());
        if (ring == null)
        {
            if (!on)
                return;
            ring = new Ring();
            RINGS.put(player.getUUID(), ring);
        }
        if (ring.on != on)
        {
            ring.on = on;
            ring.changedAt = now;
        }
        float fade = on ? Math.clamp((float) (now - ring.changedAt) / RING_FADE_IN, 0, 1) : 1 - Math.clamp((float) (now - ring.changedAt) / RING_FADE_OUT, 0, 1);
        if (fade <= 0)
            return;

        var center = WalkingPylons.center(player).add(player.getPosition(partial).subtract(player.position()));
        if (ring.points.isEmpty() || now - ring.builtAt >= RING_REBUILD_TICKS || center.distanceTo(ring.builtAround) > RING_REBUILD_MOVE)
        {
            ring.points = FieldShellRender.buildRing(player.level(), center, ArmorBalance.WALKING_PYLON_RADIUS);
            ring.builtAround = center;
            ring.builtAt = now;
        }
        rings.add(new ShownRing(ring, center, fade, player.getUUID().getLeastSignificantBits()));
    }

    /**
     * Whether a synced arc or hold happened well before this client first saw it, as when it starts tracking a wearer or comes into a new world with
     * the last one still on them, so it is never played as new. The slack covers this client's clock trailing the server's.
     */
    private static boolean stale(Player player, long at)
    {
        return player.level().getGameTime() - at > STALE_TICKS;
    }

    private static Vector3f relative(Vec3 position, Vec3 camera)
    {
        return new Vector3f((float) (position.x - camera.x), (float) (position.y - camera.y), (float) (position.z - camera.z));
    }

    private static int alpha(float alpha, int rgb)
    {
        return ARGB.color(Math.round(Mth.clamp(alpha, 0, 1) * 255), rgb);
    }
}
