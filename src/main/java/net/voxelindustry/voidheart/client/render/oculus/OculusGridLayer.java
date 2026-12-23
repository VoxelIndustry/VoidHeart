package net.voxelindustry.voidheart.client.render.oculus;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.Kind;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridLedger;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The grid layer of a hologram, drawn as a blueprint over the land's outlines ({@link OculusSnapshot#blueprintVoxel}): the network the table sees
 * through as line-work. Arcs are thin lines inked by how much of their cap they carry, steel blue to white and amber only at the cap, with dashes
 * marching the way the current runs, faster the more runs; pylons are hollow squares with their field's reach as a dashed ring and a stem down to
 * the window's floor ticked every few blocks, lanterns hollow circles, and sources, machines and stores schematic badges tied to their pylons. What a
 * thread carries, or a symbol gives, takes or passes, shows only while looked at, as a readout at the end of a leader line ({@link OculusGridLook}).
 * Asked from the server while shown, as often as the grid measures its flow.
 * <p>
 * Ink is {@code MARKER}, blended so its hue holds; halos, rings and the stems' hidden parts are additive {@code GLOW}, the hidden parts through the
 * land as a drawing's hidden lines are. Threads are cut into pieces in hologram space once a frame, at most {@link #MAX_PIECES_PER_FRAME}, which the
 * drawing, the dashes and the gaze all read.
 */
public final class OculusGridLayer
{
    private static final int CHECK_INTERVAL = 5;
    // A layer the server stopped answering for, the table having lost its network, fades out after this long
    private static final int STALE_AGE      = 60;

    /**
     * Pieces threads are cut into, in hologram blocks, so they clip cleanly at the table edges.
     */
    private static final float PIECE_LENGTH         = 0.04F;
    private static final int   MAX_PIECES           = 200;
    private static final int   MAX_PIECES_PER_FRAME = 12000;

    // Inks
    private static final int WHITE_INK   = 0xF4FAFF;
    private static final int STEEL_INK   = 0x5A86B8;
    private static final int IDLE_INK    = 0x46628A;
    private static final int AMBER_INK   = 0xF2B84C;
    private static final int PAPER       = 0x081A30;
    private static final int SOURCE_INK  = 0xF0D88A;
    private static final int MACHINE_INK = 0x7FD8C8;
    private static final int STORE_INK   = 0xC2B6E6;

    /**
     * Threads: a thin line under the dashes, solid where it carries, broken where idle.
     */
    private static final float ARC_HALF_WIDTH   = 0.004F;
    private static final float TIE_HALF_WIDTH   = 0.0028F;
    private static final int   LINE_ALPHA       = 210;
    private static final int   IDLE_ALPHA       = 170;
    private static final float GAZED_WIDEN      = 1.8F;
    private static final int   GAZED_LINE_ALPHA = 255;
    private static final float GAZED_HALO_WIDTH = 0.014F;
    private static final int   GAZED_HALO_ALPHA = 70;

    /**
     * Dashes, in hologram blocks: how far apart they march, how long each is, and how thick.
     */
    private static final float DASH_SPACING    = 0.09F;
    private static final float DASH_LENGTH     = 0.035F;
    private static final float DASH_HALF_WIDTH = 0.0058F;
    private static final float DASH_WHITEN     = 0.5F;
    private static final int   MAX_DASHES_PER_FRAME = 4000;

    /**
     * Pylons as hollow squares, lanterns as hollow circles, both with paper inside.
     */
    private static final float PYLON_HALF_SIZE    = 0.028F;
    private static final float LANTERN_RADIUS     = 0.022F;
    private static final float OUTLINE_HALF_WIDTH = 0.0036F;
    private static final int   PAPER_ALPHA        = 235;
    private static final float GAZED_GLYPH_WIDEN  = 1.3F;
    // The ends' badges: their size, their outline and the sign inside
    private static final float BADGE_SIZE             = 0.05F;
    private static final float BADGE_HALF_WIDTH       = 0.0036F;
    private static final float BADGE_GLYPH_HALF_WIDTH = 0.0032F;
    private static final int   WAVE_SEGMENTS          = 10;
    private static final int   CIRCLE_SEGMENTS    = 16;
    // Outlines sit this far toward the eye from their paper, so sorting never hides them
    private static final float OUTLINE_NUDGE      = 0.002F;
    /**
     * Ends float this far over the bottom of the block that holds them, clear of a two-block machine's top, and nodes over their bundle's, in
     * world blocks, so no glyph sinks into the land drawn under it.
     */
    private static final double END_LIFT  = 2.4;
    private static final double NODE_LIFT = 1.6;

    /**
     * Stems from each pylon to the window's floor: solid where the land doesn't hide them, a faint hidden line where it does, a tick every few
     * world blocks of height and a cross at the foot.
     */
    private static final float STEM_HALF_WIDTH   = 0.0016F;
    private static final int   STEM_ALPHA        = 170;
    private static final int   STEM_HIDDEN_ALPHA = 80;
    private static final float STEM_DASH         = 0.012F;
    private static final int   STEM_TICK_EVERY   = 4;
    private static final float STEM_TICK_LENGTH  = 0.007F;
    private static final float STEM_FOOT_LENGTH  = 0.012F;

    /**
     * Range rings: each pylon's field round its bundle, dashed at its height.
     */
    private static final int   RING_SEGMENTS     = 72;
    private static final float RING_HALF_WIDTH   = 0.002F;
    private static final int   RING_ALPHA        = 110;
    private static final int   GAZED_RING_ALPHA  = 200;

    /**
     * How near the view ray must pass to a thread or glyph for it to show its readout, as an angle from the eye in radians, so it holds close up
     * and far off alike.
     */
    private static final double THREAD_GAZE = 0.012;
    private static final double GEM_GAZE    = 0.016;

    /**
     * The readout: a leader rising from the gazed point and turning right, then a plate with the kind in its ink and the figures in white. Sizes are
     * in font pixels, and a font pixel spans {@link #LABEL_ANGLE} radians of the view however far the readout is, so it reads the same close up and
     * far off.
     */
    private static final float LABEL_ANGLE       = 0.006F;
    private static final float LEADER_RISE       = 14;
    private static final float LEADER_RUN        = 9;
    private static final float LEADER_SHELF      = 7;
    private static final float LEADER_HALF_WIDTH = 0.45F;
    private static final int   LEADER_ALPHA      = 255;
    private static final float PLATE_PAD_X       = 4;
    private static final float PLATE_PAD_Y       = 2.5F;
    private static final float PLATE_ACCENT      = 1.5F;
    private static final float KIND_GAP          = 5;
    private static final int   PLATE             = 0xF2040B16;
    private static final int   FULL_BRIGHT       = 0xF000F0;

    private record Received(OculusGridPayloads.Layer layer, long tick)
    {
    }

    /**
     * A thread cut into pieces for this frame.
     *
     * @param key         names it from frame to frame, so its dashes keep marching smoothly when its flow changes
     * @param points      hologram points from its first end to its second, missing where it leaves the table
     * @param pieceLength how long each piece is in the hologram, all being even
     * @param flow        from the first end to the second, negative the other way
     */
    private record Thread(Object key, List<@Nullable Vec3> points, double pieceLength, long flow, float load, int ink, boolean arc, int index)
    {
        String name()
        {
            return (arc ? "link:" : "tie:") + index;
        }
    }

    private record ArcKey(BlockPos from, BlockPos to)
    {
    }

    private record TieKey(BlockPos end, BlockPos node)
    {
    }

    private record Gaze(String what, Vec3 at, Component kind, Component text, int ink)
    {
    }

    /**
     * The camera's own right and up, so glyphs face it and readouts lie across the screen.
     */
    private record Facing(Vec3 eye, Vector3f right, Vector3f up)
    {
    }

    private static final Map<BlockPos, Received>           LAYERS    = new HashMap<>();
    private static final Map<BlockPos, Map<Object, Float>> PHASES    = new HashMap<>();
    private static final Map<BlockPos, Float>              LAST_TIME = new HashMap<>();
    private static @Nullable String gazed;

    private OculusGridLayer()
    {
    }

    public static void tick(long tick)
    {
        if (tick % CHECK_INTERVAL != 0)
            return;

        for (var projector : OculusRenderer.projectors())
        {
            if (projector.view().dormant())
                continue;
            if (!projector.view().grid() || projector.showsMemory())
            {
                LAYERS.remove(projector.anchor);
                continue;
            }
            // The server answers at most once a display window, so asking every few ticks keeps the flow current
            ClientPlayNetworking.send(new OculusGridPayloads.Request(projector.anchor));
        }
        LAYERS.entrySet().removeIf(entry -> tick - entry.getValue().tick() > STALE_AGE
                || OculusRenderer.projectors().stream().noneMatch(projector -> projector.anchor.equals(entry.getKey())));
        PHASES.keySet().retainAll(LAYERS.keySet());
        LAST_TIME.keySet().retainAll(LAYERS.keySet());
    }

    public static void receive(OculusGridPayloads.Layer layer, ClientPlayNetworking.Context context)
    {
        LAYERS.put(layer.table(), new Received(layer, OculusRenderer.ticks()));
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        gazed = null;
        if (LAYERS.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState;
        float time = GameClock.looping(levelState.gameTime, levelState.worldPartialTicks);
        // The camera's own forward, so a camera turned round in third person still reads what lies in the middle of the screen
        var look = new Vec3(new Vector3f(0, 0, -1).rotate(camera.orientation));
        var facing = new Facing(camera.pos, new Vector3f(1, 0, 0).rotate(camera.orientation), new Vector3f(0, 1, 0).rotate(camera.orientation));
        var budget = new int[] { MAX_PIECES_PER_FRAME };
        for (var projector : OculusRenderer.projectors())
        {
            if (projector.view().dormant() || !projector.view().grid() || projector.showsMemory())
                continue;
            var received = LAYERS.get(projector.anchor);
            if (received == null)
                continue;

            var layer = received.layer();
            var nodes = new Vec3[layer.nodes().size()];
            for (int i = 0; i < nodes.length; i++)
                nodes[i] = lifted(layer.nodes().get(i).bundle(), NODE_LIFT);
            var ends = new Vec3[layer.ends().size()];
            for (int i = 0; i < ends.length; i++)
                ends[i] = lifted(layer.ends().get(i).pos(), END_LIFT);

            var threads = threads(projector, layer, nodes, ends, budget);
            var phases = advance(projector.anchor, threads, time);
            var nodeAt = new Vec3[nodes.length];
            for (int i = 0; i < nodes.length; i++)
                nodeAt[i] = projector.toHologramClamped(nodes[i].x, nodes[i].y, nodes[i].z);
            var endAt = new Vec3[ends.length];
            for (int i = 0; i < ends.length; i++)
                endAt[i] = projector.toHologramClamped(ends[i].x, ends[i].y, ends[i].z);
            var rings = new ArrayList<List<@Nullable Vec3>>(nodes.length);
            for (int i = 0; i < nodes.length; i++)
                rings.add(ring(projector, layer.nodes().get(i)));
            double floor = projector.hologramTop() - 1;

            var gaze = gaze(camera.pos, look, layer, threads, nodeAt, endAt);
            if (gaze != null)
                gazed = gaze.what();
            var gazedName = gaze == null ? null : gaze.what();

            // What the land hides: the stems' lower parts, as a drawing's hidden lines
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW_THROUGH, (pose, buffer) ->
            {
                for (int i = 0; i < nodes.length; i++)
                    if (!layer.nodes().get(i).lantern())
                        stem(pose, buffer, projector, nodes[i], nodeAt[i], floor, facing, true);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                for (int i = 0; i < nodes.length; i++)
                    dashedLoop(pose, buffer, rings.get(i), camera.pos, RING_HALF_WIDTH, ARGB.color(("node:" + i).equals(gazedName) ? GAZED_RING_ALPHA : RING_ALPHA,
                            STEEL_INK));
                for (var thread : threads)
                    if (thread.name().equals(gazedName))
                        polyline(pose, buffer, thread.points(), camera.pos, GAZED_HALO_WIDTH, ARGB.color(GAZED_HALO_ALPHA, thread.ink()), false);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                for (int i = 0; i < nodes.length; i++)
                    if (!layer.nodes().get(i).lantern())
                        stem(pose, buffer, projector, nodes[i], nodeAt[i], floor, facing, false);
                for (var thread : threads)
                    drawThread(pose, buffer, thread, camera.pos, thread.name().equals(gazedName));
                drawDashes(pose, buffer, threads, phases, camera.pos);
                for (int i = 0; i < nodes.length; i++)
                {
                    var node = layer.nodes().get(i);
                    int ink = VoidGridLedger.saturated(node.throughput(), node.cap()) ? AMBER_INK : WHITE_INK;
                    float widen = ("node:" + i).equals(gazedName) ? GAZED_GLYPH_WIDEN : 1;
                    if (node.lantern())
                        circle(pose, buffer, nodeAt[i], LANTERN_RADIUS * widen, ink, facing);
                    else
                        square(pose, buffer, nodeAt[i], PYLON_HALF_SIZE * widen, ink, facing);
                }
                for (int i = 0; i < ends.length; i++)
                    badge(pose, buffer, endAt[i], layer.ends().get(i).kind(), BADGE_SIZE * (("end:" + i).equals(gazedName) ? GAZED_GLYPH_WIDEN : 1), facing);
            });

            if (gaze != null && !walledOff(camera.pos, gaze.at()))
                readout(context, camera, gaze);
        }
    }

    private static Vec3 lifted(BlockPos pos, double lift)
    {
        return new Vec3(pos.getX() + 0.5, pos.getY() + lift, pos.getZ() + 0.5);
    }

    /**
     * Every arc and tie, cut into pieces in hologram space, until the frame's budget, shared by every table, runs out. Only pieces on the table are
     * charged, so a dense network off it leaves the budget to the threads drawn.
     */
    private static List<Thread> threads(OculusProjector projector, OculusGridPayloads.Layer layer, Vec3[] nodes, Vec3[] ends, int[] budget)
    {
        var threads = new ArrayList<Thread>();
        for (int i = 0; i < layer.links().size() && budget[0] > 0; i++)
        {
            var link = layer.links().get(i);
            float load = OculusGridLook.load(link.flow(), linkCap(layer, link));
            var points = cut(projector, nodes[link.from()], nodes[link.to()]);
            budget[0] -= drawn(points);
            threads.add(new Thread(new ArcKey(layer.nodes().get(link.from()).bundle(), layer.nodes().get(link.to()).bundle()), points,
                    pieceLength(projector, nodes[link.from()], nodes[link.to()], points), link.flow(), load,
                    link.flow() == 0 ? IDLE_INK : OculusGridLook.loadColor(load), true, i));
        }
        for (int i = 0; i < layer.ties().size() && budget[0] > 0; i++)
        {
            var tie = layer.ties().get(i);
            var points = cut(projector, nodes[tie.node()], ends[tie.end()]);
            budget[0] -= drawn(points);
            threads.add(new Thread(new TieKey(layer.ends().get(tie.end()).pos(), layer.nodes().get(tie.node()).bundle()), points,
                    pieceLength(projector, nodes[tie.node()], ends[tie.end()], points), tie.flow(),
                    OculusGridLook.load(tie.flow(), layer.nodes().get(tie.node()).cap()), tie.flow() == 0 ? IDLE_INK : kindInk(layer.ends().get(tie.end()).kind()),
                    false, i));
        }
        return threads;
    }

    private static int drawn(List<@Nullable Vec3> points)
    {
        int drawn = 0;
        for (var point : points)
            if (point != null)
                drawn++;
        return drawn;
    }

    private static long linkCap(OculusGridPayloads.Layer layer, OculusGridPayloads.Link link)
    {
        return Math.min(layer.nodes().get(link.from()).cap(), layer.nodes().get(link.to()).cap());
    }

    private static List<@Nullable Vec3> cut(OculusProjector projector, Vec3 from, Vec3 to)
    {
        double length = from.distanceTo(to) / projector.drawnScale();
        int pieces = (int) Math.clamp(Math.ceil(length / PIECE_LENGTH), 1, MAX_PIECES);
        var points = new ArrayList<@Nullable Vec3>(pieces + 1);
        for (int piece = 0; piece <= pieces; piece++)
        {
            var point = from.lerp(to, piece / (double) pieces);
            points.add(projector.toHologramClamped(point.x, point.y, point.z));
        }
        return points;
    }

    private static double pieceLength(OculusProjector projector, Vec3 from, Vec3 to, List<@Nullable Vec3> points)
    {
        return from.distanceTo(to) / projector.drawnScale() / Math.max(1, points.size() - 1);
    }

    /**
     * A pylon's field as a ring round its bundle at its height, missing where it leaves the table; none for a lantern.
     */
    private static List<@Nullable Vec3> ring(OculusProjector projector, OculusGridPayloads.Node node)
    {
        if (node.lantern() || node.field() <= 0)
            return List.of();
        var center = lifted(node.bundle(), 0.5);
        var points = new ArrayList<@Nullable Vec3>(RING_SEGMENTS + 1);
        for (int i = 0; i <= RING_SEGMENTS; i++)
        {
            double angle = i * Math.PI * 2 / RING_SEGMENTS;
            points.add(projector.toHologramClamped(center.x + Math.cos(angle) * node.field(), center.y, center.z + Math.sin(angle) * node.field()));
        }
        return points;
    }

    /**
     * Moves each thread's dashes on by its speed since the last frame, so a flow that changes changes their pace without making them jump. The phase is
     * measured from the thread's first end and moves with the flow's sign, so a current turning round leaves its dashes where they were.
     */
    private static Map<Object, Float> advance(BlockPos table, List<Thread> threads, float time)
    {
        var phases = PHASES.computeIfAbsent(table, key -> new HashMap<>());
        var last = LAST_TIME.put(table, time);
        float elapsed = last == null ? 0 : Math.clamp(time - last, 0, 20);
        var kept = new HashMap<Object, Float>();
        for (var thread : threads)
        {
            float phase = phases.getOrDefault(thread.key(), 0F) + Long.signum(thread.flow()) * OculusGridLook.moteSpeed(thread.load()) * elapsed;
            kept.put(thread.key(), (phase % DASH_SPACING + DASH_SPACING) % DASH_SPACING);
        }
        phases.clear();
        phases.putAll(kept);
        return kept;
    }

    private static int kindInk(Kind kind)
    {
        return switch (kind)
        {
            case SOURCE -> SOURCE_INK;
            case MACHINE -> MACHINE_INK;
            case STORE -> STORE_INK;
        };
    }

    private static void drawThread(PoseStack.Pose pose, VertexConsumer buffer, Thread thread, Vec3 camera, boolean gazed)
    {
        boolean idle = thread.flow() == 0;
        float halfWidth = (thread.arc() ? ARC_HALF_WIDTH : TIE_HALF_WIDTH) * (gazed ? GAZED_WIDEN : 1);
        int alpha = gazed ? GAZED_LINE_ALPHA : idle ? IDLE_ALPHA : LINE_ALPHA;
        // An idle thread is broken, every other piece left out
        polyline(pose, buffer, thread.points(), camera, halfWidth, ARGB.color(alpha, thread.ink()), idle && !gazed);
    }

    private static void polyline(PoseStack.Pose pose, VertexConsumer buffer, List<@Nullable Vec3> points, Vec3 camera, float halfWidth, int color, boolean broken)
    {
        for (int i = 1; i < points.size(); i++)
        {
            var a = points.get(i - 1);
            var b = points.get(i);
            if (a == null || b == null || broken && i % 2 == 0)
                continue;
            segment(pose, buffer, a, b, camera, halfWidth, color);
        }
    }

    private static void dashedLoop(PoseStack.Pose pose, VertexConsumer buffer, List<@Nullable Vec3> points, Vec3 camera, float halfWidth, int color)
    {
        polyline(pose, buffer, points, camera, halfWidth, color, true);
    }

    private static void segment(PoseStack.Pose pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 camera, float halfWidth, int color)
    {
        var start = a.subtract(camera).toVector3f();
        var end = b.subtract(camera).toVector3f();
        GlowDraw.ribbon(pose, buffer, start, end, GlowDraw.facingSide(start, end, 1.0E-12F), halfWidth, color);
    }

    /**
     * Dashes spaced evenly along each thread carrying anything, offset by its phase, marching from the end the current leaves.
     */
    private static void drawDashes(PoseStack.Pose pose, VertexConsumer buffer, List<Thread> threads, Map<Object, Float> phases, Vec3 camera)
    {
        int budget = MAX_DASHES_PER_FRAME;
        for (var thread : threads)
        {
            if (thread.flow() == 0 || budget <= 0)
                continue;
            var points = thread.points();
            int pieces = points.size() - 1;
            double pieceLength = thread.pieceLength();
            if (pieceLength <= 0)
                continue;
            double total = pieceLength * pieces;
            int ink = ARGB.color(255, ARGB.srgbLerp(DASH_WHITEN, thread.ink(), WHITE_INK));
            int sign = Long.signum(thread.flow());
            for (double along = phases.getOrDefault(thread.key(), 0F); along < total && budget > 0; along += DASH_SPACING)
            {
                var head = pointAlong(points, pieceLength, along);
                var tail = pointAlong(points, pieceLength, along - sign * DASH_LENGTH);
                if (head == null || tail == null)
                    continue;
                segment(pose, buffer, tail, head, camera, DASH_HALF_WIDTH, ink);
                budget--;
            }
        }
    }

    private static @Nullable Vec3 pointAlong(List<@Nullable Vec3> points, double pieceLength, double distance)
    {
        double index = Math.clamp(distance / pieceLength, 0, points.size() - 1);
        int piece = Math.min((int) Math.floor(index), points.size() - 2);
        var a = points.get(piece);
        var b = points.get(piece + 1);
        return a == null || b == null ? null : a.lerp(b, index - piece);
    }

    /**
     * A pylon's stem down to the window's floor: either the whole of it as a faint hidden line, or solid with its ticks and foot, for the land to
     * hide where it stands in front.
     */
    private static void stem(PoseStack.Pose pose, VertexConsumer buffer, OculusProjector projector, Vec3 node, @Nullable Vec3 top, double floor, Facing facing,
            boolean hidden)
    {
        if (top == null || top.y <= floor)
            return;
        var foot = new Vec3(top.x, floor, top.z);
        if (hidden)
        {
            for (double y = top.y; y > floor; y -= STEM_DASH * 2)
                segment(pose, buffer, new Vec3(top.x, y, top.z), new Vec3(top.x, Math.max(floor, y - STEM_DASH), top.z), facing.eye(), STEM_HALF_WIDTH,
                        ARGB.color(STEM_HIDDEN_ALPHA, STEEL_INK));
            return;
        }

        int ink = ARGB.color(STEM_ALPHA, STEEL_INK);
        segment(pose, buffer, top, foot, facing.eye(), STEM_HALF_WIDTH, ink);
        var right = new Vec3(facing.right());
        int bottom = projector.windowBottom();
        for (int y = Math.ceilDiv(bottom, STEM_TICK_EVERY) * STEM_TICK_EVERY; y < node.y; y += STEM_TICK_EVERY)
        {
            double tickY = floor + (y - bottom) / projector.drawnScale();
            if (tickY > top.y)
                break;
            var at = new Vec3(top.x, tickY, top.z);
            segment(pose, buffer, at.subtract(right.scale(STEM_TICK_LENGTH)), at.add(right.scale(STEM_TICK_LENGTH)), facing.eye(), STEM_HALF_WIDTH, ink);
        }
        segment(pose, buffer, foot.add(-STEM_FOOT_LENGTH, 0, 0), foot.add(STEM_FOOT_LENGTH, 0, 0), facing.eye(), STEM_HALF_WIDTH, ink);
        segment(pose, buffer, foot.add(0, 0, -STEM_FOOT_LENGTH), foot.add(0, 0, STEM_FOOT_LENGTH), facing.eye(), STEM_HALF_WIDTH, ink);
    }

    /**
     * A hollow square facing the camera, paper inside.
     */
    private static void square(PoseStack.Pose pose, VertexConsumer buffer, @Nullable Vec3 position, float half, int ink, Facing facing)
    {
        if (position == null)
            return;
        var center = position.subtract(facing.eye()).toVector3f();
        quad(pose, buffer, center, facing, half, half, ARGB.color(PAPER_ALPHA, PAPER));
        var nudged = nudged(center);
        var corners = new Vector3f[4];
        for (int i = 0; i < 4; i++)
            corners[i] = offset(nudged, facing, i == 1 || i == 2 ? half : -half, i >= 2 ? half : -half);
        for (int i = 0; i < 4; i++)
            ribbon(pose, buffer, corners[i], corners[(i + 1) % 4], OUTLINE_HALF_WIDTH, ARGB.color(255, ink));
    }

    /**
     * A hollow circle facing the camera, paper inside.
     */
    private static void circle(PoseStack.Pose pose, VertexConsumer buffer, @Nullable Vec3 position, float radius, int ink, Facing facing)
    {
        if (position == null)
            return;
        var center = position.subtract(facing.eye()).toVector3f();
        disc(pose, buffer, center, facing, radius, ARGB.color(PAPER_ALPHA, PAPER));
        var nudged = nudged(center);
        var previous = offset(nudged, facing, radius, 0);
        for (int i = 1; i <= CIRCLE_SEGMENTS; i++)
        {
            double angle = i * Math.PI * 2 / CIRCLE_SEGMENTS;
            var next = offset(nudged, facing, (float) Math.cos(angle) * radius, (float) Math.sin(angle) * radius);
            ribbon(pose, buffer, previous, next, OUTLINE_HALF_WIDTH, ARGB.color(255, ink));
            previous = next;
        }
    }

    /**
     * What an end is, by a schematic badge, its shape, sign and ink all telling producers from consumers: a source is a circle holding a
     * generator's wave, a machine a square holding an arrow sinking onto a bar, a store a diamond holding a battery's plates.
     */
    private static void badge(PoseStack.Pose pose, VertexConsumer buffer, @Nullable Vec3 position, Kind kind, float size, Facing facing)
    {
        if (position == null)
            return;
        var center = position.subtract(facing.eye()).toVector3f();
        int ink = ARGB.color(255, kindInk(kind));
        var front = nudged(center);
        switch (kind)
        {
            case SOURCE ->
            {
                disc(pose, buffer, center, facing, size, ARGB.color(PAPER_ALPHA, PAPER));
                outline(pose, buffer, ring(front, facing, size, CIRCLE_SEGMENTS), BADGE_HALF_WIDTH, ink);
                var wave = new ArrayList<Vector3f>();
                for (int i = 0; i <= WAVE_SEGMENTS; i++)
                {
                    float t = i / (float) WAVE_SEGMENTS;
                    wave.add(offset(front, facing, (t * 2 - 1) * size * 0.6F, (float) Math.sin(t * Math.PI * 2) * size * 0.32F));
                }
                stroke(pose, buffer, wave, BADGE_GLYPH_HALF_WIDTH, ink);
            }
            case MACHINE ->
            {
                float half = size * 0.85F;
                quad(pose, buffer, center, facing, half, half, ARGB.color(PAPER_ALPHA, PAPER));
                outline(pose, buffer, List.of(offset(front, facing, -half, -half), offset(front, facing, half, -half), offset(front, facing, half, half),
                        offset(front, facing, -half, half)), BADGE_HALF_WIDTH, ink);
                // An arrow coming down onto a bar: what flows in and is spent
                stroke(pose, buffer, List.of(offset(front, facing, 0, half * 0.6F), offset(front, facing, 0, -half * 0.25F)), BADGE_GLYPH_HALF_WIDTH, ink);
                stroke(pose, buffer, List.of(offset(front, facing, -half * 0.3F, half * 0.05F), offset(front, facing, 0, -half * 0.25F),
                        offset(front, facing, half * 0.3F, half * 0.05F)), BADGE_GLYPH_HALF_WIDTH, ink);
                stroke(pose, buffer, List.of(offset(front, facing, -half * 0.5F, -half * 0.5F), offset(front, facing, half * 0.5F, -half * 0.5F)),
                        BADGE_GLYPH_HALF_WIDTH, ink);
            }
            case STORE ->
            {
                float reach = size * 1.15F;
                polygon(pose, buffer, ARGB.color(PAPER_ALPHA, PAPER), offset(center, facing, 0, -reach), offset(center, facing, reach, 0),
                        offset(center, facing, 0, reach), offset(center, facing, -reach, 0));
                outline(pose, buffer, List.of(offset(front, facing, 0, -reach), offset(front, facing, reach, 0), offset(front, facing, 0, reach),
                        offset(front, facing, -reach, 0)), BADGE_HALF_WIDTH, ink);
                // A battery: a long plate and a short one, side by side
                stroke(pose, buffer, List.of(offset(front, facing, -reach * 0.15F, -reach * 0.4F), offset(front, facing, -reach * 0.15F, reach * 0.4F)),
                        BADGE_GLYPH_HALF_WIDTH, ink);
                stroke(pose, buffer, List.of(offset(front, facing, reach * 0.15F, -reach * 0.22F), offset(front, facing, reach * 0.15F, reach * 0.22F)),
                        BADGE_GLYPH_HALF_WIDTH * 1.6F, ink);
            }
        }
    }

    private static List<Vector3f> ring(Vector3f center, Facing facing, float radius, int segments)
    {
        var points = new ArrayList<Vector3f>(segments);
        for (int i = 0; i < segments; i++)
        {
            double angle = i * Math.PI * 2 / segments;
            points.add(offset(center, facing, (float) Math.cos(angle) * radius, (float) Math.sin(angle) * radius));
        }
        return points;
    }

    private static void outline(PoseStack.Pose pose, VertexConsumer buffer, List<Vector3f> corners, float halfWidth, int color)
    {
        for (int i = 0; i < corners.size(); i++)
            ribbon(pose, buffer, corners.get(i), corners.get((i + 1) % corners.size()), halfWidth, color);
    }

    private static void stroke(PoseStack.Pose pose, VertexConsumer buffer, List<Vector3f> points, float halfWidth, int color)
    {
        for (int i = 1; i < points.size(); i++)
            ribbon(pose, buffer, points.get(i - 1), points.get(i), halfWidth, color);
    }

    /**
     * A disc facing the camera, as a fan of triangles folded into quads.
     */
    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, Facing facing, float radius, int color)
    {
        var rim = ring(center, facing, radius, CIRCLE_SEGMENTS);
        for (int i = 0; i < rim.size(); i++)
            polygon(pose, buffer, color, center, center, rim.get((i + 1) % rim.size()), rim.get(i));
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f center, Facing facing, float halfRight, float halfUp, int color)
    {
        polygon(pose, buffer, color,
                offset(center, facing, -halfRight, -halfUp), offset(center, facing, halfRight, -halfUp),
                offset(center, facing, halfRight, halfUp), offset(center, facing, -halfRight, halfUp));
    }

    private static void polygon(PoseStack.Pose pose, VertexConsumer buffer, int color, Vector3f a, Vector3f b, Vector3f c, Vector3f d)
    {
        buffer.addVertex(pose, a.x, a.y, a.z).setColor(color);
        buffer.addVertex(pose, b.x, b.y, b.z).setColor(color);
        buffer.addVertex(pose, c.x, c.y, c.z).setColor(color);
        buffer.addVertex(pose, d.x, d.y, d.z).setColor(color);
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vector3f start, Vector3f end, float halfWidth, int color)
    {
        GlowDraw.ribbon(pose, buffer, start, end, GlowDraw.facingSide(start, end, 1.0E-12F), halfWidth, color);
    }

    private static Vector3f offset(Vector3f center, Facing facing, float right, float up)
    {
        return new Vector3f(center).add(new Vector3f(facing.right()).mul(right)).add(new Vector3f(facing.up()).mul(up));
    }

    private static Vector3f nudged(Vector3f center)
    {
        float length = center.length();
        return length < 1.0E-6F ? new Vector3f(center) : new Vector3f(center).mul(1 - OUTLINE_NUDGE / length);
    }

    /**
     * What the view ray rests on: a glyph within reach, else the nearest thread within reach.
     */
    private static @Nullable Gaze gaze(Vec3 eye, Vec3 look, OculusGridPayloads.Layer layer, List<Thread> threads, Vec3[] nodeAt, Vec3[] endAt)
    {
        Gaze best = null;
        double bestDistance = GEM_GAZE;
        for (int i = 0; i < endAt.length; i++)
        {
            double distance = endAt[i] == null ? Double.MAX_VALUE : angle(eye, OculusGridLook.nearest(eye, look, endAt[i], endAt[i]));
            if (distance < bestDistance)
            {
                bestDistance = distance;
                var end = layer.ends().get(i);
                best = new Gaze("end:" + i, endAt[i], Component.translatable("voidheart.oculus.grid.kind." + end.kind().name().toLowerCase(java.util.Locale.ROOT)),
                        endText(end), kindInk(end.kind()));
            }
        }
        for (int i = 0; i < nodeAt.length; i++)
        {
            double distance = nodeAt[i] == null ? Double.MAX_VALUE : angle(eye, OculusGridLook.nearest(eye, look, nodeAt[i], nodeAt[i]));
            if (distance < bestDistance)
            {
                bestDistance = distance;
                var node = layer.nodes().get(i);
                best = new Gaze("node:" + i, nodeAt[i], Component.translatable(node.lantern() ? "voidheart.oculus.grid.kind.lantern" : "voidheart.oculus.grid.kind.pylon"),
                        Component.translatable(node.lantern() ? "voidheart.oculus.grid.lantern" : "voidheart.oculus.grid.pylon",
                        node.bundle().getY(), node.throughput(), node.cap()), VoidGridLedger.saturated(node.throughput(), node.cap()) ? AMBER_INK : WHITE_INK);
            }
        }
        if (best != null)
            return best;

        bestDistance = THREAD_GAZE;
        for (var thread : threads)
        {
            var near = OculusGridLook.nearest(eye, look, thread.points());
            if (near != null && angle(eye, near) < bestDistance)
            {
                bestDistance = angle(eye, near);
                var text = thread.arc()
                        ? Component.translatable("voidheart.oculus.grid.link", Math.abs(thread.flow()), linkCap(layer, layer.links().get(thread.index())))
                        : Component.translatable("voidheart.oculus.grid.tie", Math.abs(thread.flow()));
                best = new Gaze(thread.name(), near.point(), Component.translatable(thread.arc() ? "voidheart.oculus.grid.kind.link" : "voidheart.oculus.grid.kind.tie"), text, thread.flow() == 0 ? STEEL_INK : thread.ink());
            }
        }
        return best;
    }

    private static double angle(Vec3 eye, OculusGridLook.Near near)
    {
        return OculusGridLook.angle(eye, near);
    }

    private static Component endText(OculusGridPayloads.End end)
    {
        return switch (end.kind())
        {
            case SOURCE -> Component.translatable("voidheart.oculus.grid.gives", end.given());
            case MACHINE -> Component.translatable("voidheart.oculus.grid.draws", end.taken());
            case STORE ->
            {
                long net = end.taken() - end.given();
                yield net > 0 ? Component.translatable("voidheart.oculus.grid.charging", net)
                        : net < 0 ? Component.translatable("voidheart.oculus.grid.draining", -net)
                        : Component.translatable("voidheart.oculus.grid.holding");
            }
        };
    }

    /**
     * The readout: a leader rising from what the eye rests on and turning right, then a dark plate with an accent in the gazed thing's ink, its kind in
     * that ink and the figures in white. All of it goes to vanilla's see-through phase, drawn after the land, the hologram's own included, so nothing
     * the table draws hides it. Laid out in font pixels from the gazed point, facing the camera, y down; every part shares that one pose, so the phase,
     * which sorts by distance and keeps ties in order, lays plate, accent and text in the order submitted.
     */
    private static void readout(LevelRenderContext context, CameraRenderState camera, Gaze gaze)
    {
        var font = Minecraft.getInstance().font;
        var kind = gaze.kind().getVisualOrderText();
        var text = gaze.text().getVisualOrderText();
        var start = gaze.at().subtract(camera.pos).toVector3f();
        float scale = LABEL_ANGLE * Math.max(start.length(), 0.05F);
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();

        poseStack.pushPose();
        poseStack.translate(start.x, start.y, start.z);
        poseStack.rotate(camera.orientation);
        poseStack.scale(scale, -scale, scale);

        int ink = ARGB.opaque(gaze.ink());
        float elbowX = LEADER_RUN;
        float shelfY = -LEADER_RISE;
        float plateX = elbowX + LEADER_SHELF;
        leaderStroke(poseStack, collector, 0, 0, elbowX, shelfY, LEADER_HALF_WIDTH, ARGB.color(LEADER_ALPHA, ink));
        leaderStroke(poseStack, collector, elbowX - LEADER_HALF_WIDTH, shelfY, plateX, shelfY, LEADER_HALF_WIDTH, ARGB.color(LEADER_ALPHA, ink));

        float kindWidth = font.width(kind);
        float width = kindWidth + KIND_GAP + font.width(text);
        float top = shelfY - (font.lineHeight - 1) / 2F - PLATE_PAD_Y;
        float bottom = shelfY + (font.lineHeight - 1) / 2F + PLATE_PAD_Y;
        collector.submitTextBackground(poseStack, plateX, top, plateX + PLATE_ACCENT, bottom, ink, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);
        collector.submitTextBackground(poseStack, plateX + PLATE_ACCENT, top, plateX + PLATE_ACCENT + 2 * PLATE_PAD_X + width, bottom, PLATE,
                Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT);

        float textX = plateX + PLATE_ACCENT + PLATE_PAD_X;
        float textY = shelfY - (font.lineHeight - 1) / 2F;
        collector.submitText(poseStack, textX, textY, kind, false, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT, ink, 0, 0);
        collector.submitText(poseStack, textX + kindWidth + KIND_GAP, textY, text, false, Font.DisplayMode.SEE_THROUGH, FULL_BRIGHT,
                ARGB.opaque(WHITE_INK), 0, 0);
        poseStack.popPose();
    }

    /**
     * Whether a real block stands between the eye and what it rests on. The readout draws through everything, so it waits for a clear line, as the
     * depth-tested label it replaced did.
     */
    private static boolean walledOff(Vec3 eye, Vec3 at)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return false;
        var hit = level.clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceToSqr(eye) < eye.distanceToSqr(at) - 1.0E-4;
    }

    /**
     * One straight stroke of the leader, as a text background turned along it, so it goes to the same see-through phase as the text.
     */
    private static void leaderStroke(PoseStack poseStack, SubmitNodeCollector collector, float x0, float y0, float x1,
            float y1, float halfWidth, int color)
    {
        float dx = x1 - x0;
        float dy = y1 - y0;
        poseStack.pushPose();
        poseStack.translate(x0, y0, 0);
        poseStack.rotate(new Quaternionf().rotationZ((float) Math.atan2(dy, dx)));
        collector.submitTextBackground(poseStack, 0, -halfWidth, (float) Math.sqrt(dx * dx + dy * dy), halfWidth, color, Font.DisplayMode.SEE_THROUGH,
                FULL_BRIGHT);
        poseStack.popPose();
    }

    /**
     * The layer last received for the table anchored there, for tests.
     */
    public static OculusGridPayloads.@Nullable Layer layer(BlockPos anchor)
    {
        var received = LAYERS.get(anchor);
        return received == null ? null : received.layer();
    }

    /**
     * Where a node of the network, given by its bundle, floats in the hologram of the table anchored there, for tests.
     */
    public static @Nullable Vec3 shownAt(BlockPos anchor, BlockPos bundle)
    {
        for (var projector : OculusRenderer.projectors())
        {
            if (!projector.anchor.equals(anchor))
                continue;
            var lifted = lifted(bundle, NODE_LIFT);
            return projector.toHologramClamped(lifted.x, lifted.y, lifted.z);
        }
        return null;
    }

    /**
     * Where an end of the network, a source, machine or store, floats in the hologram of the table anchored there, for tests.
     */
    public static @Nullable Vec3 endShownAt(BlockPos anchor, BlockPos end)
    {
        for (var projector : OculusRenderer.projectors())
            if (projector.anchor.equals(anchor))
            {
                var lifted = lifted(end, END_LIFT);
                return projector.toHologramClamped(lifted.x, lifted.y, lifted.z);
            }
        return null;
    }

    /**
     * What the view ray rested on in the last frame, as {@code link:}, {@code tie:}, {@code node:} or {@code end:} and its index in the layer, for
     * tests.
     */
    public static @Nullable String gazed()
    {
        return gazed;
    }

    public static void clear()
    {
        LAYERS.clear();
        PHASES.clear();
        LAST_TIME.clear();
        gazed = null;
    }
}
