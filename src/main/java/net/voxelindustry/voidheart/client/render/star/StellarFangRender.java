package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.star.StarBrush.Frame;
import net.voxelindustry.voidheart.common.content.star.litany.FangFlight;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFang;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.client.render.star.StarBrush.PIXEL;

/**
 * A Stellar Fang: a jagged splinter of its star a few pixels long, white at its point and dark down its sides, that swells out of a spark by the staff's head,
 * shivers and snaps away, and behind it a ragged ribbon of the star's light that thins, cools and breaks up from its tail.
 * <p>
 * The splinter and the ribbon are cutouts at full light, so they hold by day, the ribbon's dark edges on a sheet a hair behind what burns inside them; only
 * the soft light round the splinter is added to what is behind it. The ribbon is one strip facing the eye whose texture is tied to the way flown, so its ragged
 * edges stay where they were laid. Through their caster's own eyes the staff's head shows where no place in the world matches it, and an arc round it would
 * lie above the view: there they hang along the top of it, and ease onto their true way as they leave.
 * <p>
 * The ribbon is drawn as an item's cutout, both ways round: where it turns end-on to the eye its pieces twist, and an entity's would light half of one as seen from
 * behind.
 * <p>
 * Each is up to about 80 quads for its splinter and 120 for its ribbon, twelve at most to a cast.
 */
public class StellarFangRender extends EntityRenderer<StellarFang, StellarFangRender.State>
{
    private static final RenderType BODY  = RenderTypes.entityCutout(StarBrush.texture("star_plasma"));
    private static final RenderType TRAIL = RenderTypes.itemCutout(StarBrush.texture("fang_trail"));
    private static final RenderType SPARK = RenderTypes.entityCutout(StarBrush.texture("fang_strike"));
    private static final RenderType GLOW  = VoidHeartRenderTypes.radiant(StarBrush.texture("fang_glow"));

    // The splinter: three shapes, each a list of columns of pixels along it, by where they stand across it and where along it they start and end, from its
    // tail; the first runs its whole length. One of many is a pixel shorter, one of few a pixel longer
    private static final int[][][] SHAPES = {
            { { 0, 0, 0, 0 }, { 1, 0, 1, 4 }, { 0, 1, 2, 3 } },
            { { 0, 0, 0, 0 }, { 0, -1, 0, 2 }, { -1, 0, 2, 5 } },
            { { 0, 0, 0, 0 }, { 1, 0, 1, 3 }, { -1, 0, 3, 4 }, { 0, 1, 0, 2 } } };
    private static final int   LENGTH     = 6;
    private static final float HEAVY      = 1.15F;
    private static final float LIGHT      = 0.9F;
    /** Its shade at its tail and at its point, and how much darker its sides are. */
    private static final float TAIL_SHADE = 0.5F;
    private static final float SIDE_DARK  = 0.42F;

    // Rising: ticks it swells for, how long its spark shows, and how far and fast it shivers after
    private static final float SWELLS       = 4;
    private static final float SPARKS       = 2;
    private static final float SHIVER       = 0.11F;
    private static final float SHIVER_SPEED = 2.6F;
    /** Ticks it takes to turn from where it pointed onto the way it flies. */
    private static final float TURNS        = 2;

    private static final double GLOW_HALF  = 5 * PIXEL;
    private static final int    GLOW_ALPHA = 80;
    private static final float  GLOW_SHADE = 0.55F;

    // The ribbon: how old it is when it is gone, the ages its texture has, how many pieces a tick of it is bent into, and how its shade falls
    private static final float  TRAIL_TICKS  = 10;
    private static final int    TRAIL_AGES   = 4;
    private static final int    BENDS        = 3;
    private static final double TRAIL_HALF   = 4 * PIXEL;
    private static final double SHEET        = 64 * PIXEL;
    private static final float  HEAD_SHADE   = 0.95F;
    private static final float  END_SHADE    = 0.2F;
    private static final float  EDGE_SHADE   = 0.3F;
    private static final float  SHADE_STEPS  = 10;
    private static final double IN_FRONT     = 0.006;
    /** A ribbon nearer the eye than this would be a band across the view. */
    private static final double NEAR         = 3.2;

    // Through the caster's own eyes: how far ahead they hang, how wide and high the arc is, and ticks to ease onto their true way
    private static final double VIEW_AHEAD   = 1.7;
    private static final double VIEW_ASIDE   = 1.15;
    private static final double VIEW_UP      = 0.5;
    private static final double VIEW_ARCH    = 0.26;
    private static final double VIEW_FORWARD = 0.1;
    private static final float  VIEW_EASE    = 6;
    /** Ticks of its way it leaves no ribbon on there. */
    private static final int    EASES_OUT    = 3;

    public static class State extends EntityRenderState
    {
        /** From where the entity is drawn: itself, then where it was, the latest first, and how old each place of that is in ticks. */
        Vec3             at    = Vec3.ZERO;
        final List<Vec3> way   = new ArrayList<>();
        float            since;
        Vec3             points = new Vec3(0, 1, 0);
        float            risen;
        boolean          hanging;
        double           flown;
        float            heat;
        float            heft;
        int              seed;
    }

    public StellarFangRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRender(StellarFang fang, Frustum frustum, double x, double y, double z, float partialTicks)
    {
        return fang.risen();
    }

    @Override
    public void extractRenderState(StellarFang fang, State state, float partialTicks)
    {
        super.extractRenderState(fang, state, partialTicks);
        state.heat = fang.heat();
        state.heft = fang.heft();
        state.seed = fang.getId();
        state.risen = Math.max(0, fang.risenFor() - 1 + partialTicks);
        state.hanging = fang.leftFor() == 0;
        state.way.clear();
        var drawn = fang.getPosition(partialTicks);
        var center = fang.center(partialTicks);
        if (state.hanging)
        {
            var view = inView(fang, partialTicks);
            fang.shownOff = view == null ? Vec3.ZERO : view.at().subtract(center);
            fang.pointed = view == null ? fang.outward(partialTicks) : view.points();
            state.at = center.add(fang.shownOff).subtract(drawn);
            state.points = fang.pointed;
            return;
        }
        // Its trail's first place is where it will be by the end of this tick
        float age = fang.leftFor() - 1 + partialTicks;
        state.at = center.add(shown(fang, age)).subtract(drawn);
        state.since = partialTicks;
        state.flown = age * FangFlight.SPEED;
        var trail = fang.trail();
        // Through its caster's eyes the first of its way is only it easing out of the view
        int last = fang.shownOff == Vec3.ZERO ? trail.size() : Math.min(trail.size(), fang.leftFor() - EASES_OUT + 1);
        for (int index = 1; index < last; index++)
            state.way.add(trail.get(index).add(shown(fang, fang.leftFor() - index)).subtract(drawn));
        var flies = trail.size() > 1 ? trail.get(0).subtract(trail.get(1)) : fang.pointed;
        if (trail.size() > 2)
            flies = trail.get(1).subtract(trail.get(2)).lerp(flies, partialTicks);
        state.points = age < TURNS ? fang.pointed.lerp(flies.normalize(), age / TURNS) : flies;
        if (state.points.lengthSqr() < 1.0E-6)
            state.points = fang.pointed;
    }

    /** How far off its true way it is still drawn, so long after it left. */
    private static Vec3 shown(StellarFang fang, float age)
    {
        float left = Math.max(0, 1 - Math.max(0, age) / VIEW_EASE);
        return fang.shownOff.scale(left * left);
    }

    private record View(Vec3 at, Vec3 points)
    {
    }

    /** Where it hangs along the top of its caster's own view, or null through any other eyes. */
    private static @Nullable View inView(StellarFang fang, float partialTicks)
    {
        var minecraft = Minecraft.getInstance();
        var viewer = minecraft.getCameraEntity();
        if (viewer == null || viewer.getId() != fang.casterId() || !minecraft.options.getCameraType().isFirstPerson())
            return null;
        float yaw = viewer.getViewYRot(partialTicks);
        var look = Vec3.directionFromRotation(viewer.getViewXRot(partialTicks), yaw);
        var aside = Vec3.directionFromRotation(0, yaw + 90);
        var up = aside.cross(look);
        double across = fang.across();
        var at = viewer.getEyePosition(partialTicks).add(look.scale(VIEW_AHEAD)).add(aside.scale(across * VIEW_ASIDE))
                .add(up.scale(VIEW_UP + VIEW_ARCH * (1 - across * across)));
        return new View(at, aside.scale(across * 0.7).add(up).add(look.scale(VIEW_FORWARD)).normalize());
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var eye = camera.pos.subtract(state.x, state.y, state.z);
        var at = state.at;
        var points = state.points;
        float heat = state.heat, risen = state.risen;
        int seed = state.seed;
        if (state.hanging && risen >= SWELLS)
        {
            float time = risen * SHIVER_SPEED * (0.8F + 0.4F * StarBrush.chance(seed, 0, 3)) + seed;
            points = points.add(new Vec3(Mth.sin(time), Mth.sin(time * 1.31F + 2) * 0.6, Mth.cos(time * 0.87F)).scale(SHIVER));
        }
        var frame = Frame.along(points, StarBrush.chance(seed, 0, 1) * Mth.TWO_PI);
        int length = LENGTH + (state.heft > HEAVY ? 1 : state.heft < LIGHT ? -1 : 0);
        int shown = Math.min(length, Mth.ceil((risen + 0.01F) / SWELLS * length));
        var shape = SHAPES[Math.floorMod(seed, SHAPES.length)];
        collector.submitCustomGeometry(poseStack, BODY, (pose, buffer) -> splinter(pose, buffer, at, frame, shape, length, shown, heat, seed));

        var facing = Frame.facing(eye.subtract(at));
        if (risen < SPARKS)
        {
            collector.submitCustomGeometry(poseStack, SPARK, (pose, buffer) -> cross(pose, buffer, at, facing, 0, heat, 1));
        }
        int glow = ARGB.color(GLOW_ALPHA, StarColors.shade(GLOW_SHADE, heat));
        collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> StarBrush.sheet(buffer, pose, at, facing, GLOW_HALF, 0, 0, 1, 1, glow));

        if (!state.way.isEmpty())
        {
            var places = new ArrayList<Vec3>();
            places.add(at);
            places.addAll(state.way);
            float since = state.since;
            double flown = state.flown;
            collector.submitCustomGeometry(poseStack, TRAIL, (pose, buffer) -> ribbon(pose, buffer, places, since, flown, eye, heat));
        }
        super.submit(state, poseStack, collector, camera);
    }

    private static void splinter(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Frame frame, int[][] shape, int length, int shown, float heat, int seed)
    {
        for (int column = 0; column < shape.length; column++)
        {
            var place = shape[column];
            int to = column == 0 ? length : Math.min(place[3], length - 1);
            // It swells from its middle, its point the last to come
            for (int along = place[2]; along < Math.min(to, shown); along++)
            {
                float shade = Mth.lerp(along / (length - 1F), TAIL_SHADE, 1) - (column == 0 ? 0 : SIDE_DARK);
                StarBrush.cube(buffer, pose, at, frame, (place[0] - 0.5) * PIXEL, (place[1] - 0.5) * PIXEL, (along - length / 2.0) * PIXEL, PIXEL,
                        StarColors.shade(shade, heat), seed + column * 3 + along);
            }
        }
    }

    /** One of a strike's crosses: its dark edge, and what burns inside it a hair nearer the eye. */
    static void cross(PoseStack.Pose pose, VertexConsumer buffer, Vec3 middle, Frame facing, int frame, float heat, float shade)
    {
        float u = frame / 5F;
        // Its middle is the middle of a pixel
        var at = middle.add(facing.at(PIXEL / 2, -PIXEL / 2, 0));
        StarBrush.sheet(buffer, pose, at, facing, 8 * PIXEL, u, 0, u + 0.2F, 0.5F, StarColors.shade(shade * EDGE_SHADE, heat));
        StarBrush.sheet(buffer, pose, at.add(facing.ahead().scale(IN_FRONT)), facing, 8 * PIXEL, u, 0.5F, u + 0.2F, 1, StarColors.shade(shade, heat));
    }

    /**
     * @param places from the splinter back, one for each tick of the way flown
     * @param since  how old the first place behind it is
     */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> places, float since, double flown, Vec3 eye, float heat)
    {
        // Bent through every place, so it curves where the fang turns
        var line = new ArrayList<Vec3>();
        var ages = new ArrayList<Float>();
        for (int index = 0; index < places.size() - 1; index++)
        {
            var from = places.get(index);
            var to = places.get(index + 1);
            if (from.distanceToSqr(to) < 1.0E-4)
                continue;
            var before = places.get(Math.max(0, index - 1));
            var after = places.get(Math.min(places.size() - 1, index + 2));
            float fromAge = index == 0 ? 0 : since + index - 1, toAge = since + index;
            for (int bend = 0; bend < BENDS; bend++)
            {
                float part = bend / (float) BENDS;
                line.add(bend == 0 ? from : new Vec3(Mth.catmullrom(part, (float) before.x, (float) from.x, (float) to.x, (float) after.x),
                        Mth.catmullrom(part, (float) before.y, (float) from.y, (float) to.y, (float) after.y),
                        Mth.catmullrom(part, (float) before.z, (float) from.z, (float) to.z, (float) after.z)));
                ages.add(Mth.lerp(part, fromAge, toAge));
            }
            if (index == places.size() - 2)
            {
                line.add(to);
                ages.add(toAge);
            }
        }
        // Each joint's edge is shared by the pieces it joins, square to both and to the eye
        var sides = new Vec3[line.size()];
        for (int joint = 0; joint < line.size(); joint++)
        {
            var ahead = line.get(Math.max(0, joint - 1)).subtract(line.get(Math.min(line.size() - 1, joint + 1)));
            var side = ahead.normalize().cross(eye.subtract(line.get(joint)).normalize());
            sides[joint] = side.lengthSqr() < 1.0E-4 ? joint == 0 ? new Vec3(0, 1, 0) : sides[joint - 1] : side.normalize();
            // Turned back on itself as the eye sees it, it would twist over where it turns
            if (joint > 0 && sides[joint].dot(sides[joint - 1]) < 0)
                sides[joint] = sides[joint].scale(-1);
        }
        double back = 0;
        for (int piece = 0; piece < line.size() - 1; piece++)
        {
            var head = line.get(piece);
            var tail = line.get(piece + 1);
            double length = head.distanceTo(tail);
            float age = (ages.get(piece) + ages.get(piece + 1)) / 2;
            if (age < TRAIL_TICKS && eye.distanceTo(head) > NEAR && eye.distanceTo(tail) > NEAR)
            {
                float shade = Math.round(Mth.lerp(age / TRAIL_TICKS, HEAD_SHADE, END_SHADE) * SHADE_STEPS) / SHADE_STEPS;
                float row = Math.min(TRAIL_AGES - 1, (int) (age / TRAIL_TICKS * TRAIL_AGES)) / (float) TRAIL_AGES;
                float uHead = (float) ((flown - back) / SHEET), uTail = (float) ((flown - back - length) / SHEET);
                piece(pose, buffer, head, tail, sides[piece], sides[piece + 1], uHead, uTail, row, StarColors.shade(shade * EDGE_SHADE, heat));
                var nearer = eye.subtract(head).normalize().scale(IN_FRONT);
                piece(pose, buffer, head.add(nearer), tail.add(nearer), sides[piece], sides[piece + 1], uHead, uTail, row + 0.125F, StarColors.shade(shade, heat));
            }
            back += length;
        }
    }

    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, Vec3 head, Vec3 tail, Vec3 atHead, Vec3 atTail, float uHead, float uTail, float row, int color)
    {
        var tailLeft = tail.subtract(atTail.scale(TRAIL_HALF));
        var tailRight = tail.add(atTail.scale(TRAIL_HALF));
        var headLeft = head.subtract(atHead.scale(TRAIL_HALF));
        var headRight = head.add(atHead.scale(TRAIL_HALF));
        float under = row + 0.125F;
        StarBrush.vertex(buffer, pose, tailLeft, uTail, row, color);
        StarBrush.vertex(buffer, pose, tailRight, uTail, under, color);
        StarBrush.vertex(buffer, pose, headRight, uHead, under, color);
        StarBrush.vertex(buffer, pose, headLeft, uHead, row, color);
        StarBrush.vertex(buffer, pose, headLeft, uHead, row, color);
        StarBrush.vertex(buffer, pose, headRight, uHead, under, color);
        StarBrush.vertex(buffer, pose, tailRight, uTail, under, color);
        StarBrush.vertex(buffer, pose, tailLeft, uTail, row, color);
    }
}
