package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerStretch;
import net.voxelindustry.voidheart.common.invasion.overgrowth.RunnerWay;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** A piece of a runner: a stolon springing over the land in arches, small leaves of three along it, rootlets where it touches down and a bud on its tip. */
public class RunnerRender extends EntityRenderer<RunnerStretch, RunnerRender.State>
{
    private static final RenderType SHEET = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/runner"));
    private static final float      SIZE  = 64;
    /** How long a stretch between two rings is at most, in blocks and in pixels of its sheet, and how many lie down that. */
    private static final float      STEP = 0.5F, STEP_V = 8;
    private static final int        STEPS_V = 4;
    /** How thick it is, half across, how much of that its youngest end has and over how far that thickens, in blocks. */
    private static final float      HALF = 1.6F / 16, YOUNG = 0.6F, THICKENS = 6;
    /** How long the bud on its tip is and half as wide at its thickest, in blocks, and where it lies on the sheet. */
    private static final float      BUD_LONG = 0.75F, BUD_HALF = 2.7F / 16;
    private static final int        BUD_U = 32, BUD_V = 12;
    private static final float[]    BUD = { 0.55F, 0.95F, 1, 0.65F, 0.05F };
    /** Where its leaves are along a hop, how wide and long they are in pixels, how steeply they stand, in radians, and how far it grows on before one is out. */
    private static final float[]    LEAVES = { 0.22F, 0.36F, 0.5F, 0.64F, 0.8F };
    private static final int        LEAF_U = 16, LEAF_WIDE = 11, LEAF_LONG = 14;
    private static final float      LEAF_STANDS = 0.65F, LEAF_OUT = 1.6F;
    /** The rootlets at each foot of it. */
    private static final int        ROOT_U = 16, ROOT_V = 16, ROOT_SIDE = 12;
    private static final float      ROOT_UP = 5 / 16F;
    /** How far into the ground its end goes, in blocks. */
    private static final float      ENTERS = 0.3F;
    private static final int        DRIED = 0xFF8A6A48, LEAF_DRIED = 0xFF8C7040;

    /** A place along it: where, how thick, how dried from 0 to 1 and how lit, with what lies to its side and over it. */
    private record Ring(Vector3f at, Vector3f side, Vector3f over, float half, float dried, int light)
    {
    }

    /** A leaf's foot, which way it lies out and which way across, how large it is and how dried. */
    private record Leaf(Vector3f at, Vector3f out, Vector3f across, float size, float dried, int light)
    {
    }

    public static class State extends EntityRenderState
    {
        List<List<Ring>> tubes = List.of();
        List<Ring>       bud   = List.of(), roots = List.of();
        List<Leaf>       leaves = List.of();
        int              green;
    }

    public RunnerRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(RunnerStretch stretch, float partialTicks)
    {
        // Over every foot and the top of every arch, which may stand far over both its ends
        var from = stretch.position();
        var box = new AABB(from, from);
        for (float along = 0; along <= stretch.land().length(); along += RunnerWay.HOP / 2F)
        {
            var at = from.add(stretch.off(along));
            box = box.minmax(new AABB(at, at));
        }
        return box.inflate(3, 4, 3);
    }

    @Override
    public void extractRenderState(RunnerStretch stretch, State state, float partialTicks)
    {
        super.extractRenderState(stretch, state, partialTicks);
        state.green = GlebeTints.feed(stretch.feed());
        state.tubes = new ArrayList<>();
        state.leaves = new ArrayList<>();
        state.roots = new ArrayList<>();
        state.bud = List.of();
        float grown = stretch.grown(partialTicks);
        for (int hop = 0; hop * RunnerWay.HOP < grown; hop++)
        {
            float since = stretch.since(hop, partialTicks), dried = RunnerRules.dried(since), holds = RunnerRules.holds(since);
            if (holds > 0)
                hop(stretch, state, hop, grown, dried, holds);
        }
        if (stretch.tipped() && !state.tubes.isEmpty())
            state.bud = bud(state.tubes.getLast().getLast(), stretch.tickCount + partialTicks);
    }

    private static void hop(RunnerStretch stretch, State state, int hop, float grown, float dried, float holds)
    {
        float from = hop * RunnerWay.HOP, to = Math.min(grown, from + RunnerWay.HOP);
        // How long it is over its arch, so that its pixels stay square on it
        int coarse = 16;
        var lengths = new float[coarse + 1];
        var last = at(stretch, from, holds);
        for (int i = 1; i <= coarse; i++)
        {
            var next = at(stretch, Mth.lerp((float) i / coarse, from, to), holds);
            lengths[i] = lengths[i - 1] + next.distance(last);
            last = next;
        }
        int steps = Math.max(1, Mth.ceil(lengths[coarse] / STEP));
        var rings = new ArrayList<Ring>(steps + 1);
        for (int i = 0; i <= steps; i++)
        {
            float far = lengths[coarse] * i / steps;
            int k = 1;
            while (k < coarse && lengths[k] < far)
                k++;
            float share = (k - 1 + (lengths[k] > lengths[k - 1] ? (far - lengths[k - 1]) / (lengths[k] - lengths[k - 1]) : 0)) / coarse;
            rings.add(ring(stretch, Mth.lerp(Math.min(1, share), from, to), from, to, grown, dried, holds));
        }
        state.roots.add(rings.getFirst());
        if (to >= stretch.land().length())
        {
            // Its end goes into the ground, whether another piece goes on from there or not
            var end = rings.getLast();
            state.roots.add(end);
            rings.add(new Ring(new Vector3f(end.at).sub(0, ENTERS, 0), end.side, end.over, end.half, end.dried, end.light));
        }
        state.tubes.add(rings);
        for (int i = 0; i < LEAVES.length; i++)
        {
            float along = from + LEAVES[i] * RunnerWay.HOP, size = Mth.clamp((grown - along) / LEAF_OUT, 0, 1) * holds;
            if (size <= 0.05F)
                continue;
            var ring = ring(stretch, along, from, to, grown, dried, holds);
            float turned = Mth.sin(along * 7.3F + stretch.piece() * 3.1F), side = (i + hop) % 2 == 0 ? 1 : -1, stands = LEAF_STANDS + turned * 0.3F - dried * 0.9F;
            var forward = new Vector3f(ring.over).cross(ring.side);
            var out = new Vector3f(ring.side).mul(side * Mth.cos(stands)).fma(Mth.sin(stands), new Vector3f(0, 1, 0)).fma(turned * 0.4F, forward).normalize();
            state.leaves.add(new Leaf(new Vector3f(ring.at).fma(ring.half * 0.5F, out), out, new Vector3f(out).cross(0, 1, 0).normalize(), size, dried, ring.light));
        }
    }

    /** Where it is so far along; one letting go of itself sinks from its arch to the ground. */
    private static Vector3f at(RunnerStretch stretch, float along, float holds)
    {
        var off = stretch.off(along);
        var land = stretch.land();
        int hop = Math.clamp((int) (along / RunnerWay.HOP), 0, land.rises().length - 1);
        float ground = Mth.lerp(Math.clamp(along / RunnerWay.HOP - hop, 0, 1), land.nodes()[hop], land.nodes()[hop + 1]);
        return new Vector3f((float) off.x, Mth.lerp(holds, ground, (float) off.y) + HALF * 0.6F, (float) off.z);
    }

    private static Ring ring(RunnerStretch stretch, float along, float from, float to, float grown, float dried, float holds)
    {
        var at = at(stretch, along, holds);
        // Where it touches down it is as it is on both sides of that
        float before = Math.max(0, along - 0.12F), after = Math.min(Math.max(grown, 0.12F), along + 0.12F);
        var way = at(stretch, after, holds).sub(at(stretch, before, holds)).normalize();
        var side = new Vector3f(way).cross(0, 1, 0).normalize();
        float whole = stretch.piece() * RunnerWay.STRETCH * RunnerWay.HOP;
        float half = HALF * (stretch.tipped() ? Mth.lerp(Math.clamp((grown - along) / THICKENS, 0, 1), YOUNG, 1) : 1) * Mth.lerp(holds, 0.3F, 1);
        var place = stretch.position().add(at.x, at.y + 0.3, at.z);
        return new Ring(at, side, new Vector3f(side).cross(way), whole + along < 0.01F ? half * 1.2F : half, dried, LightCoordsUtil.getLightCoords(stretch.level(), BlockPos.containing(place)));
    }

    /** Its tip, a bud lifting off the last of it and feeling about a little. */
    private static List<Ring> bud(Ring last, float time)
    {
        var rings = new ArrayList<Ring>(BUD.length);
        var way = new Vector3f(last.over).cross(last.side).fma(Mth.sin(time * 0.08F) * 0.18F, last.side).fma(0.35F + Mth.sin(time * 0.053F) * 0.12F, new Vector3f(0, 1, 0)).normalize();
        var side = new Vector3f(way).cross(0, 1, 0).normalize();
        var over = new Vector3f(side).cross(way);
        for (int i = 0; i < BUD.length; i++)
            rings.add(new Ring(new Vector3f(last.at).fma(BUD_LONG * i / (BUD.length - 1), way), side, over, BUD_HALF * BUD[i], 0, last.light));
        return rings;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        var tubes = state.tubes;
        var bud = state.bud;
        var roots = state.roots;
        var leaves = state.leaves;
        int green = state.green;
        collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) ->
        {
            for (var tube : tubes)
                for (int i = 0; i + 1 < tube.size(); i++)
                    sides(pose, buffer, tube.get(i), tube.get(i + 1), 0, i % STEPS_V * STEP_V, (i % STEPS_V + 1) * STEP_V, -1);
            for (int i = 0; i + 1 < bud.size(); i++)
                sides(pose, buffer, bud.get(i), bud.get(i + 1), BUD_U, (float) BUD_V * i / (bud.size() - 1), (float) BUD_V * (i + 1) / (bud.size() - 1), green);
            for (var root : roots)
                roots(pose, buffer, root);
            for (var leaf : leaves)
                leaf(pose, buffer, leaf, green);
        });
    }

    /** Its four sides from one ring to the next, whose corners are shared so that nothing shows through where it bends. */
    private static void sides(PoseStack.Pose pose, VertexConsumer buffer, Ring from, Ring to, float u, float v0, float v1, int tint)
    {
        for (int side = 0; side < 4; side++)
        {
            // Over it, to its right, under it, to its left
            float over = side == 0 ? 1 : side == 2 ? -1 : 0, right = side == 1 ? 1 : side == 3 ? -1 : 0;
            var normal = new Vector3f(from.over).mul(over).fma(right, from.side);
            corner(pose, buffer, from, over, right, -1, u + side * 4, v0, normal, tint);
            corner(pose, buffer, from, over, right, 1, u + side * 4 + 4, v0, normal, tint);
            corner(pose, buffer, to, over, right, 1, u + side * 4 + 4, v1, normal, tint);
            corner(pose, buffer, to, over, right, -1, u + side * 4, v1, normal, tint);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Ring ring, float over, float right, int edge, float u, float v, Vector3f normal, int tint)
    {
        // A side's own right is what lies clockwise of it, seen with its far end up
        float up = over - right * edge, beside = right + over * edge;
        var at = new Vector3f(ring.at).fma(up * ring.half, ring.over).fma(beside * ring.half, ring.side);
        vertex(pose, buffer, at, u, v, ARGB.multiply(tint, ARGB.linearLerp(ring.dried, -1, DRIED)), ring.light, normal);
    }

    private static void roots(PoseStack.Pose pose, VertexConsumer buffer, Ring ring)
    {
        var up = new Vector3f(0, 1, 0);
        int tint = ARGB.linearLerp(ring.dried, -1, DRIED);
        for (int i = 0; i < 2; i++)
        {
            float turned = Mth.HALF_PI * i + 0.6F, half = ROOT_SIDE / 32F;
            var across = new Vector3f(Mth.cos(turned) * half, 0, Mth.sin(turned) * half);
            var top = new Vector3f(ring.at).add(0, ROOT_UP - HALF * 0.6F, 0);
            var foot = new Vector3f(top).sub(0, ROOT_SIDE / 16F, 0);
            vertex(pose, buffer, new Vector3f(top).sub(across), ROOT_U, ROOT_V, tint, ring.light, up);
            vertex(pose, buffer, new Vector3f(foot).sub(across), ROOT_U, ROOT_V + ROOT_SIDE, tint, ring.light, up);
            vertex(pose, buffer, new Vector3f(foot).add(across), ROOT_U + ROOT_SIDE, ROOT_V + ROOT_SIDE, tint, ring.light, up);
            vertex(pose, buffer, new Vector3f(top).add(across), ROOT_U + ROOT_SIDE, ROOT_V, tint, ring.light, up);
        }
    }

    private static void leaf(PoseStack.Pose pose, VertexConsumer buffer, Leaf leaf, int green)
    {
        var across = new Vector3f(leaf.across).mul(LEAF_WIDE / 32F * leaf.size);
        var end = new Vector3f(leaf.at).fma(LEAF_LONG / 16F * leaf.size, leaf.out);
        var normal = new Vector3f(leaf.across).cross(leaf.out);
        if (normal.y < 0)
            normal.negate();
        int tint = ARGB.linearLerp(leaf.dried, green, LEAF_DRIED);
        vertex(pose, buffer, new Vector3f(leaf.at).sub(across), LEAF_U, LEAF_LONG, tint, leaf.light, normal);
        vertex(pose, buffer, new Vector3f(leaf.at).add(across), LEAF_U + LEAF_WIDE, LEAF_LONG, tint, leaf.light, normal);
        vertex(pose, buffer, new Vector3f(end).add(across), LEAF_U + LEAF_WIDE, 0, tint, leaf.light, normal);
        vertex(pose, buffer, new Vector3f(end).sub(across), LEAF_U, 0, tint, leaf.light, normal);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color, int light, Vector3f normal)
    {
        buffer.addVertex(pose, at.x, at.y, at.z).setColor(color).setUv(u / SIZE, v / SIZE).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
