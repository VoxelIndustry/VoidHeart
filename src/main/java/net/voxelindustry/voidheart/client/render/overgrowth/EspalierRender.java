package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.GlebeSheets;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Espalier;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierBoughs;
import net.voxelindustry.voidheart.common.invasion.overgrowth.EspalierShape;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RootFeet;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An Espalier: a trunk of dull bark on three root feet, an arm to each of its hosts with its own strain's leaves trained along it, and one eye over it all.
 * Its hosts are drawn by {@link ChangelingLayer}; the arms run to wherever those are. All of it is laid out in its own plane, x along it and z ahead.
 */
public class EspalierRender extends EntityRenderer<Espalier, EspalierRender.State>
{
    private static final float PX = LumpRender.PX;

    private static final RenderType BARK = RenderTypes.entityCutout(GreatStemRender.texture("block/glebe_trunk_side"));
    /** What its grey bark is tinted, alive and withered, and how much paler the wood of its arms is. */
    private static final int   WOOD = 0xFFA58C6C, DEAD_WOOD = 0xFF8A7A66;
    private static final float ARM_SHADE = 0.9F;
    /** How long a stretch of bark is, in pixels, four of them to its texture. */
    private static final int   STEP = 4;

    /** Half how thick it is at its foot and its top, an arm where it leaves the trunk and under its host, and a root likewise, in pixels. */
    private static final float TRUNK = 3.2F, TOP = 2, ARM = 2.1F, ARM_END = 1.3F, ROOT = 2.2F, ROOT_END = 1.4F, NECK = 1.3F;
    /** From how high its roots part, in blocks, how far it wanders from straight, and how far a root's toe lies out along the ground. */
    private static final float PARTS = 1.05F, WANDERS = 0.07F, TOE = 0.3F;
    /** How far under where it bears its host an arm leaves the trunk, in blocks, and how far one is bowed under or over a straight run. */
    private static final float UNDER = 0.55F, BOWS = 0.14F;
    /** How much of it is under the ground before it rises, in blocks. */
    private static final float BURIED = 6.4F;
    /** How far over it lies once toppled, in degrees. */
    private static final float LIES = 87;

    /** A leaf's size on its sheet, in pixels, and where along it it bends. */
    private static final int   LEAF_WIDE = 11, LEAF_LONG = 14;
    private static final float LEAF_BENDS = 0.55F;
    /** The leaves trained along an arm: how far along it, up it or down, how large, and how far they lean out, in degrees. */
    private static final float[][] TRAINED = { { 0.34F, 1, 0.8F, 62 }, { 0.5F, -1, 0.66F, -58 }, { 0.7F, 1, 0.72F, 74 } };
    /** Those a host on four legs lies in: how far along it from its middle, in blocks, how large, and which way out each is turned, in degrees. */
    private static final float[][] LAIN = { { -0.42F, 0.95F, -24 }, { -0.02F, 1.08F, 4 }, { 0.38F, 0.95F, 26 } };
    /** How many one sitting sits among, how far out and how large they are. */
    private static final int   SAT = 7;
    private static final float SAT_OUT = 0.12F, SAT_LARGE = 1.15F;
    /** How far a cradle's leaves lift and curl in at their tips, in degrees. */
    private static final float CRADLES = 34, CURLS = 40, DROOPS = -34;

    /** Half as wide as its eye is, from where back it sits in green, in pixels, and how far its lids open, in degrees. */
    private static final int   EYE = 5;
    private static final float CUPPED = -0.5F, UPPER = 58, LOWER = 48, CUP_SHADE = 0.8F;
    /** The leaves round it, how large and how far forward they stand, in degrees. */
    private static final int   RUFF = 11;
    private static final float RUFF_LARGE = 0.5F, RUFF_STANDS = 16;
    /** From how far through its rising its eye opens, how often it blinks, roughly, and how long a blink and its last shutting take, in ticks. */
    private static final float OPENS = 0.93F, BLINK = 9, SHUTS = 16;
    private static final int   BLINKS = 113;

    /** The vines round a host: where along it, and how thick, in pixels. */
    private static final float[] TIES = { -3.5F, 3.5F };
    private static final float   TIE = 0.7F;

    /** What a host's body measures lying down, for its vines: half how wide, and from how high to how high over its belly, in pixels. */
    private static final Map<EntityType<?>, float[]> GIRTHS = Map.of(EntityTypes.COW, new float[] { 6, 2, 12 }, EntityTypes.SHEEP, new float[] { 5.75F, 0.5F, 10 }, EntityTypes.PIG,
            new float[] { 5, 2, 10 });

    private static final List<Lumps.Face<HeartLumps.Kind>> BALL = HeartLumps.ball(EYE, CUPPED), LID = HeartLumps.lid(EYE, true), UNDER_LID = HeartLumps.lid(EYE, false);

    private static final Vec3 UP = new Vec3(0, 1, 0), AHEAD = new Vec3(0, 0, 1);

    /**
     * One arm as it is drawn.
     *
     * @param at    under its host, or its end without one
     * @param girth null for one that goes upright
     * @param laden whether it bears anybody
     */
    private record Bough(Vec3 at, float leaves, RenderType leaf, int green, float dead, boolean laden, float @Nullable [] girth)
    {
    }

    public static class State extends EntityRenderState
    {
        int      seed;
        float    yaw, eyeYaw, eyePitch, risen, toppled, left, lids, time;
        List<Bough> boughs = List.of();
        final Vec3[] feet = new Vec3[RootFeet.FEET];
    }

    public EspalierRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.9F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Espalier tree, float partialTicks)
    {
        return super.getBoundingBoxForCulling(tree, partialTicks).inflate(3.5, 0, 3.5).expandTowards(0, 3.5, 0);
    }

    @Override
    public void extractRenderState(Espalier tree, State state, float partialTicks)
    {
        super.extractRenderState(tree, state, partialTicks);
        var boughs = tree.boughs();
        boolean falls = boughs.stage() == EspalierBoughs.Stage.FALLING;
        float age = tree.age(partialTicks);
        state.seed = boughs.seed();
        state.yaw = Mth.rotLerp(partialTicks, tree.yRotO, tree.getYRot());
        state.eyeYaw = Mth.wrapDegrees(Mth.rotLerp(partialTicks, tree.yHeadRotO, tree.yHeadRot) - state.yaw);
        state.eyePitch = tree.getXRot(partialTicks);
        state.risen = tree.risen(partialTicks);
        // One stopped before it was up only sinks back
        state.toppled = falls ? EspalierShape.toppled(age) * Mth.clamp((boughs.risen() - 0.5F) * 4, 0, 1) : 0;
        state.left = falls ? EspalierShape.left(age) : 1;
        state.time = tree.tickCount + partialTicks;
        float into = (state.time + Math.floorMod(boughs.seed(), BLINKS)) % BLINKS;
        state.lids = Mth.clamp((state.risen - OPENS) / (1 - OPENS), 0, 1) * (into < BLINK ? Math.abs(into / BLINK * 2 - 1) : 1) * (falls ? Math.max(0, 1 - age / SHUTS) : 1);

        var foot = tree.getPosition(partialTicks);
        var all = new ArrayList<Bough>();
        for (int which = 0; which < boughs.arms().size(); which++)
        {
            var arm = boughs.arms().get(which);
            var host = tree.host(which);
            var seat = tree.seat(which);
            var at = host == null ? new Vec3(seat.x(), seat.y(), seat.z()) : unturned(host.getPosition(partialTicks).subtract(foot), state.yaw);
            float bared = arm.bearing() == EspalierShape.Bearing.BARE
                    ? Mth.clamp((float) (GameClock.exact(tree.level().getGameTime(), partialTicks) - arm.since()) / 30, 0, 1) : 0;
            var feed = arm.strain().expressed(Locus.FEED);
            float dead = Math.max(bared, 1 - state.left);
            all.add(new Bough(at, 1 - bared * 0.3F, leaf(feed), GlebeTints.feed(feed), dead, host != null, host == null ? null : GIRTHS.get(host.getType())));
        }
        state.boughs = all;
        for (int i = 0; i < RootFeet.FEET; i++)
            state.feet[i] = unturned(new Vec3(tree.feet().at(i, 0, partialTicks), tree.feet().at(i, 1, partialTicks), tree.feet().at(i, 2, partialTicks)).subtract(foot), state.yaw);
    }

    private static RenderType leaf(Allele feed)
    {
        return RenderTypes.entityCutout(GreatStemRender.texture("block/glebe_crown_" + feed.name().toLowerCase(Locale.ROOT)));
    }

    private static Vec3 unturned(Vec3 off, float yaw)
    {
        float cos = Mth.cos(yaw * Mth.DEG_TO_RAD), sin = Mth.sin(yaw * Mth.DEG_TO_RAD);
        return new Vec3(off.x * cos + off.z * sin, off.y, off.z * cos - off.x * sin);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.boughs.isEmpty() || state.left <= 0)
            return;
        int light = state.lightCoords;
        // How far it still is, or again is, under the ground
        double sunk = (EspalierShape.trunk(state.risen) * (state.toppled > 0 ? 1 : state.left) - 1) * BURIED;
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.rotate(Axis.XP.rotationDegrees(-LIES * state.toppled));
        if (state.toppled > 0)
            poseStack.scale(state.left, Mth.lerp(state.left, 0.7F, 1), state.left);

        int wood = ARGB.srgbLerp(1 - state.left, WOOD, DEAD_WOOD), pale = ARGB.scaleRGB(wood, ARM_SHADE);
        var trunk = new Vec3[] { trunk(state.seed, PARTS - 0.02F, sunk), trunk(state.seed, 2.1F, sunk), trunk(state.seed, 3.5F, sunk), trunk(state.seed, EspalierShape.TALL, sunk) };
        collector.submitCustomGeometry(poseStack, BARK, (pose, buffer) ->
        {
            tube(pose, buffer, sampled(trunk), TRUNK, TOP, Skin.BARK, wood, light);
            for (var foot : state.feet)
            {
                var out = new Vec3(foot.x, 0, foot.z);
                var toe = out.lengthSqr() < 1.0E-4 ? Vec3.ZERO : out.normalize().scale(TOE);
                var ends = foot.add(0, sunk + ROOT_END * PX * 0.6, 0);
                tube(pose, buffer, sampled(trunk(state.seed, PARTS + 0.15F, sunk), new Vec3(foot.x * 0.62, PARTS + sunk - 0.02, foot.z * 0.62), ends.add(0, 0.12, 0), ends.add(toe)),
                        ROOT, ROOT_END, Skin.BARK, wood, light);
            }
            for (int which = 0; which < state.boughs.size(); which++)
                tube(pose, buffer, arm(state, which, sunk), ARM, ARM_END, Skin.BARK, pale, light);
        });

        for (int which = 0; which < state.boughs.size(); which++)
        {
            var bough = state.boughs.get(which);
            var along = arm(state, which, sunk);
            int color = ARGB.linearLerp(bough.dead, -1, GlebeTints.wilted(GlebeSheets.PAINTED));
            boolean crown = which == EspalierShape.CROWN;
            collector.submitCustomGeometry(poseStack, bough.leaf, (pose, buffer) ->
            {
                trained(pose, buffer, along, bough, color, light);
                if (bough.laden)
                    cradle(pose, buffer, bough, color, light);
                if (crown)
                    ruff(pose, buffer, state, sunk, color, light);
            });
            if (bough.laden && bough.girth != null)
                collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) -> ties(pose, buffer, bough, light));
        }
        eye(state, poseStack, collector, sunk);
        poseStack.popPose();
    }

    /** A place up the trunk, which wanders a little, along its plane alone. */
    private static Vec3 trunk(int seed, float up, double sunk)
    {
        return new Vec3(Mth.sin(up * 1.9F + Math.floorMod(seed, 7)) * WANDERS, up + sunk, 0);
    }

    /** The run of an arm from the trunk to under its host, bowed so that it comes up to it from below, or hangs over once it is brought down. */
    private static List<Vec3> arm(State state, int which, double sunk)
    {
        var at = state.boughs.get(which).at;
        float up = (float) Mth.clamp(EspalierShape.rest(state.seed, which).y() - UNDER, PARTS + 0.1, EspalierShape.TALL - 0.2);
        var from = trunk(state.seed, up, sunk);
        double bow = at.y > from.y ? -BOWS : BOWS * 2;
        return sampled(from, new Vec3(Mth.lerp(0.45, from.x, at.x), from.y + bow, at.z * 0.3), new Vec3(Mth.lerp(0.85, from.x, at.x), Mth.lerp(0.6, from.y, at.y) + bow * 0.4, at.z * 0.8),
                at.add(0, -ARM_END * PX, 0));
    }

    /** A smooth run through four places' pull, cut to stretches of bark of one length, the last whatever is left. */
    private static List<Vec3> sampled(Vec3... p)
    {
        var fine = new ArrayList<Vec3>();
        for (int i = 0; i <= 32; i++)
        {
            double t = i / 32.0, s = 1 - t;
            fine.add(p[0].scale(s * s * s).add(p[1].scale(3 * s * s * t)).add(p[2].scale(3 * s * t * t)).add(p[3].scale(t * t * t)));
        }
        var run = new ArrayList<Vec3>();
        run.add(fine.getFirst());
        double gone = 0, step = STEP * PX;
        for (int i = 1; i < fine.size(); i++)
        {
            var last = fine.get(i - 1);
            double far = last.distanceTo(fine.get(i));
            while (far > 0 && gone + far >= step)
            {
                last = last.lerp(fine.get(i), (step - gone) / far);
                far = last.distanceTo(fine.get(i));
                gone = 0;
                run.add(last);
            }
            gone += far;
        }
        if (gone > step * 0.2 || run.size() == 1)
            run.add(fine.getLast());
        else
            run.set(run.size() - 1, fine.getLast());
        return run;
    }

    /** Where a tube's texture lies on its sheet: the middle of it across, its top, how long it is before it starts over, and the sheet's own size. */
    private record Skin(float u, float v, int stretches, float sheet)
    {
        static final Skin BARK = new Skin(8, 0, 4, 16), VINE = new Skin(56, 48, 8, LumpRender.SHEET);
    }

    /** A square run of wood along places, each shared by the stretch before it and the one after, so that it bends without a gap, and shut at its end. */
    private static void tube(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> run, float from, float to, Skin skin, int color, int light)
    {
        int last = run.size() - 1;
        Vec3 right = null;
        Vec3[] before = null;
        Vec3 wasRight = null, wasOut = null;
        for (int i = 0; i <= last; i++)
        {
            var way = run.get(Math.min(last, i + 1)).subtract(run.get(Math.max(0, i - 1)));
            way = way.lengthSqr() < 1.0E-8 ? UP : way.normalize();
            // Carried along it, so that its sides never twist
            var guide = right == null ? Math.abs(way.x) > 0.9 ? UP : new Vec3(1, 0, 0) : right;
            right = guide.subtract(way.scale(guide.dot(way))).normalize();
            var out = right.cross(way);
            float half = Mth.lerp((float) i / last, from, to), wide = half * PX;
            var ring = new Vec3[] { right.scale(-wide).add(out.scale(wide)), right.scale(wide).add(out.scale(wide)), right.scale(wide).add(out.scale(-wide)),
                    right.scale(-wide).add(out.scale(-wide)) };
            for (int corner = 0; corner < 4; corner++)
                ring[corner] = ring[corner].add(run.get(i));
            if (before != null)
            {
                float v0 = skin.v + (i - 1) % skin.stretches * STEP, v1 = v0 + (float) (run.get(i - 1).distanceTo(run.get(i)) / PX);
                for (int side = 0; side < 4; side++)
                {
                    int next = (side + 1) % 4;
                    var facing = side == 0 ? wasOut.add(out) : side == 1 ? wasRight.add(right) : side == 2 ? wasOut.add(out).scale(-1) : wasRight.add(right).scale(-1);
                    vertex(pose, buffer, before[side], skin.u - half, v0, skin.sheet, color, light, facing);
                    vertex(pose, buffer, before[next], skin.u + half, v0, skin.sheet, color, light, facing);
                    vertex(pose, buffer, ring[next], skin.u + half, v1, skin.sheet, color, light, facing);
                    vertex(pose, buffer, ring[side], skin.u - half, v1, skin.sheet, color, light, facing);
                }
            }
            if (i == last)
                for (int corner = 0; corner < 4; corner++)
                    vertex(pose, buffer, ring[corner], skin.u + (corner == 1 || corner == 2 ? half : -half), skin.v + (corner > 1 ? half * 2 : 0), skin.sheet, color, light, way);
            before = ring;
            wasRight = right;
            wasOut = out;
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, float sheet, int color, int light, Vec3 normal)
    {
        var facing = normal.normalize();
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(u / sheet, v / sheet).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) facing.x, (float) facing.y, (float) facing.z);
    }

    /** A leaf going one way out of a place, facing another, its outer half bent toward that by so many degrees. */
    private static void leaf(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 way, Vec3 facing, float large, float bends, int color, int light)
    {
        way = way.normalize();
        var out = facing.subtract(way.scale(facing.dot(way))).normalize();
        var across = way.cross(out).scale(LEAF_WIDE / 2F * PX * large);
        double sin = Mth.sin(bends * Mth.DEG_TO_RAD), cos = Mth.cos(bends * Mth.DEG_TO_RAD);
        var bent = way.scale(cos).add(out.scale(sin));
        var mid = at.add(way.scale(LEAF_LONG * LEAF_BENDS * PX * large));
        var end = mid.add(bent.scale(LEAF_LONG * (1 - LEAF_BENDS) * PX * large));
        float middle = LEAF_LONG * (1 - LEAF_BENDS);
        strip(pose, buffer, at, mid, across, LEAF_LONG, middle, color, light, out);
        strip(pose, buffer, mid, end, across, middle, 0, color, light, out.scale(cos).subtract(way.scale(sin)));
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vec3 near, Vec3 far, Vec3 across, float v0, float v1, int color, int light, Vec3 facing)
    {
        vertex(pose, buffer, near.subtract(across), 0, v0, 16, color, light, facing);
        vertex(pose, buffer, near.add(across), LEAF_WIDE, v0, 16, color, light, facing);
        vertex(pose, buffer, far.add(across), LEAF_WIDE, v1, 16, color, light, facing);
        vertex(pose, buffer, far.subtract(across), 0, v1, 16, color, light, facing);
    }

    /** The leaves trained along an arm, flat in the tree's plane as a gardener ties them. */
    private static void trained(PoseStack.Pose pose, VertexConsumer buffer, List<Vec3> along, Bough bough, int color, int light)
    {
        for (int i = 0; i < TRAINED.length; i++)
        {
            var leaf = TRAINED[i];
            int near = Mth.clamp(Math.round(leaf[0] * (along.size() - 1)), 0, along.size() - 2);
            var way = along.get(near + 1).subtract(along.get(near)).normalize();
            double turned = leaf[3] * Mth.DEG_TO_RAD * (way.x < 0 ? -1 : 1);
            var out = new Vec3(way.x * Math.cos(turned) - way.y * Math.sin(turned), way.x * Math.sin(turned) + way.y * Math.cos(turned) + 0.05, way.z * 0.4);
            var facing = i % 2 == 0 ? AHEAD : AHEAD.scale(-1);
            leaf(pose, buffer, along.get(near).add(0, 0, (i % 2 == 0 ? 1 : -1) * 0.03), out, facing.add(0, 0.35, 0), leaf[2] * bough.leaves, DROOPS * (0.6F + bough.dead), color, light);
        }
    }

    /** What its host lies curled in: leaves lifting either side of one on four legs, a cup of them round one sitting. */
    private static void cradle(PoseStack.Pose pose, VertexConsumer buffer, Bough bough, int color, int light)
    {
        if (bough.girth == null)
        {
            for (int i = 0; i < SAT; i++)
            {
                double way = i * Mth.TWO_PI / SAT + 0.4;
                cup(pose, buffer, bough.at, new Vec3(Math.sin(way), 0, Math.cos(way)), SAT_OUT, SAT_LARGE - i % 2 * 0.12F, color, light);
            }
            return;
        }
        for (int side = -1; side <= 1; side += 2)
            for (var leaf : LAIN)
            {
                double way = leaf[2] * Mth.DEG_TO_RAD;
                cup(pose, buffer, bough.at.add(leaf[0], 0, 0), new Vec3(Math.sin(way), 0, Math.cos(way) * side), 0.02F, leaf[1], color, light);
            }
    }

    private static void cup(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vec3 out, float off, float large, int color, int light)
    {
        double lifts = CRADLES * Mth.DEG_TO_RAD;
        leaf(pose, buffer, at.add(out.scale(off)).add(0, -0.06, 0), out.scale(Math.cos(lifts)).add(0, Math.sin(lifts), 0), UP.subtract(out.scale(0.5)), large, CURLS, color, light);
    }

    /** The vines tied round a host lying in an arm. */
    private static void ties(PoseStack.Pose pose, VertexConsumer buffer, Bough bough, int light)
    {
        float half = (bough.girth[0] + TIE * 0.6F) * PX, low = (bough.girth[1] - TIE * 0.6F) * PX, high = (bough.girth[2] + TIE * 0.6F) * PX;
        for (float tie : TIES)
        {
            var round = new Vec3[] { new Vec3(0, low, -half), new Vec3(0, high, -half), new Vec3(0, high, half), new Vec3(0, low, half) };
            for (int i = 0; i < 4; i++)
            {
                var from = bough.at.add(round[i]).add(tie * PX, 0, 0);
                var to = bough.at.add(round[(i + 1) % 4]).add(tie * PX, 0, 0);
                // Each runs on over the corner it ends at
                var way = to.subtract(from).normalize().scale(TIE * PX);
                var run = new ArrayList<Vec3>();
                int steps = Math.max(1, (int) Math.ceil(from.distanceTo(to) / (STEP * PX)));
                for (int step = 0; step <= steps; step++)
                    run.add(from.subtract(way.scale(0.98)).lerp(to.add(way.scale(0.98)), (double) step / steps));
                tube(pose, buffer, run, TIE, TIE, Skin.VINE, bough.green, light);
            }
        }
    }

    // Its eye

    private static void look(State state, PoseStack poseStack, double sunk)
    {
        var top = trunk(state.seed, EspalierShape.TALL, sunk);
        poseStack.translate(top.x, EspalierShape.EYE + sunk, 0.05);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.eyeYaw));
        poseStack.rotate(Axis.XP.rotationDegrees(state.eyePitch));
    }

    private static void eye(State state, PoseStack poseStack, SubmitNodeCollector collector, double sunk)
    {
        int light = state.lightCoords;
        int green = ARGB.srgbLerp(1 - state.left, state.boughs.getLast().green, GlebeTints.wilted(0));
        var top = trunk(state.seed, EspalierShape.TALL - 0.1F, sunk);
        var neck = sampled(top, top.add(0, 0.3, -0.12), top.add(0, 0.6, -0.16), new Vec3(top.x, EspalierShape.EYE + sunk, 0));
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) -> tube(pose, buffer, neck, NECK + 0.5F, NECK, Skin.VINE, green, light));

        poseStack.pushPose();
        look(state, poseStack, sunk);
        poseStack.rotate(Axis.XP.rotationDegrees(90));
        lid(poseStack, collector, LID, -UPPER * state.lids, light);
        lid(poseStack, collector, UNDER_LID, LOWER * state.lids, light);
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) -> MonstranceRender.eye(pose, buffer, BALL, light));
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) ->
        {
            for (var face : BALL)
                if (face.kind() == HeartLumps.Kind.CUP)
                    LumpRender.face(pose, buffer, face, GardenBudRender.PATCH / 2F, GardenBudRender.PATCH / 2F, 0, ARGB.scaleRGB(green, CUP_SHADE), light);
        });
        poseStack.popPose();
    }

    private static void lid(PoseStack poseStack, SubmitNodeCollector collector, List<Lumps.Face<HeartLumps.Kind>> lid, float turned, int light)
    {
        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(turned));
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) -> MonstranceRender.eye(pose, buffer, lid, light));
        poseStack.popPose();
    }

    /** The leaves its eye looks out from, turning with it. */
    private static void ruff(PoseStack.Pose pose, VertexConsumer buffer, State state, double sunk, int color, int light)
    {
        float yaw = -state.eyeYaw * Mth.DEG_TO_RAD, pitch = -state.eyePitch * Mth.DEG_TO_RAD;
        var middle = new Vec3(trunk(state.seed, EspalierShape.TALL, sunk).x, EspalierShape.EYE + sunk, 0.05);
        var ahead = AHEAD.xRot(pitch).yRot(yaw);
        double stands = RUFF_STANDS * Mth.DEG_TO_RAD;
        for (int i = 0; i < RUFF; i++)
        {
            double way = i * Mth.TWO_PI / RUFF;
            var out = new Vec3(Math.sin(way), Math.cos(way), 0).xRot(pitch).yRot(yaw);
            leaf(pose, buffer, middle.add(out.scale((EYE - 1) * PX)).subtract(ahead.scale(0.04 + i % 2 * 0.03)), out.scale(Math.cos(stands)).add(ahead.scale(Math.sin(stands))), ahead,
                    RUFF_LARGE + i % 3 * 0.07F, -10, color, light);
        }
    }
}
