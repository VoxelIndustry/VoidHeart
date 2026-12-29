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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioPosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a {@link Nuncio} as {@link NuncioShape} has it: a robe of hides over the dark, two stem arms with a hand of old ivory on each and an eye in its palm,
 * and round the cut end of its neck its eggs, each on a thread. Only its palms and a ripe egg's seam give any light.
 */
public class NuncioRender extends EntityRenderer<Nuncio, NuncioRender.State>
{
    static final RenderType SHEET = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/nuncio"));

    /** Where its sheet's patches start. */
    private static final int IVORY_U = 0, IVORY_V = 0, STEM_U = 32, STEM_V = 0, DARK_U = 64, DARK_V = 0, TIP_U = 32, TIP_V = 32, PITH_U = 0, PITH_V = 32, THREAD_U = 16, THREAD_V = 32;
    /** The middles of those its eyes and the seams are drawn off, which are smaller. */
    private static final int IRIS_U = 104, WHITE_U = 120, SLIT_U = 120, SEAM_U = 104, EYES_V = 8, UNDER_V = 24, IVORY_MIDDLE = 16;

    /** How bright the eyes in its palms are of themselves held low, how much more wide open, and a ripe seam is. */
    private static final int   EYE_LIGHT = 9, WIDE_LIGHT = 18, SEAM_LIGHT = 13;
    /** How far those lids go open, in degrees, and how proud of its palm the eye is, in pixels. */
    private static final float UPPER = 62, LOWER = 50, PROUD = 0.35F;

    /** Half as thick as its arms, what they swell to at the bend and its neck are, and as a thread is, in pixels. */
    private static final float ARM = 1.7F, KNOT = 2.3F, NECK = 2.9F, THREAD = 0.25F;
    /** From how high in its robe its neck comes up. */
    private static final float NECK_FROM = 40;
    /** How long a thread left with no egg on it is, for those that have one, and how far they all sag, in pixels. */
    private static final float BARE = 0.42F, SAGS = 2.2F;

    /** How long and wide each of its fingers is for the longest, and how far out of line with the others it stands. */
    private static final float[] FINGERS = { 0.82F, 1, 0.96F, 0.74F }, SPLAYED = { -0.1F, -0.03F, 0.04F, 0.13F };
    private static final float   NEAR = 5.6F, FAR = 4.6F, FINGER = 1.05F, APART = 2.3F;
    /** How far a finger goes down at its root and at its middle for how curled it is, in radians. */
    private static final float   ROOT_CURLS = 1.1F, MIDDLE_CURLS = 1.7F;
    private static final float   PALM_WIDE = 4.7F, PALM_FROM = 1.5F, PALM_TO = 10.5F, PALM_THICK = 1.45F;

    private static final int   SIDES = 8, RINGS = 8;
    /** How far down it still is as it starts out of the ground, and what it is drawn past its box by, in blocks and in pixels. */
    private static final float DEEP = 62, REACHES = 1.6F, FASTEST = 0.09F;
    /** How far its hands sink as the last of them goes, in pixels. */
    private static final float SINKS = 7;
    private static final float PX = LumpRender.PX;

    private static final List<List<Lumps.Face<NuncioShape.Kind>>> WHOLE = new ArrayList<>(), RIPE = new ArrayList<>();
    private static final List<Lumps.Face<NuncioShape.Kind>>       UPPER_LID = NuncioShape.lid(true), LOWER_LID = NuncioShape.lid(false);
    private static final List<Lumps.Face<NuncioShape.Kind>>       EYE = NuncioShape.eye();

    static
    {
        for (int size = 0; size < NuncioShape.sizes(); size++)
        {
            WHOLE.add(NuncioShape.egg(size, false));
            RIPE.add(NuncioShape.egg(size, true));
        }
    }

    private record Piece(RenderType type, NuncioShape.Piece piece)
    {
    }

    /** @param shell null where a thread hangs bare */
    private record Egg(RenderType shell, int size, int slot, Vector3f at, float grown, boolean ripe)
    {
    }

    public static class State extends EntityRenderState
    {
        NuncioPosture posture;
        float         yaw, turned;
        int           seed, overlay;
        List<Piece>   robe = List.of();
        List<Egg>     eggs = List.of();
    }

    public NuncioRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.8F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(Nuncio nuncio, State state, float partialTicks)
    {
        super.extractRenderState(nuncio, state, partialTicks);
        float time = nuncio.tickCount + partialTicks;
        state.posture = nuncio.posture(partialTicks);
        state.yaw = nuncio.getYRot(partialTicks);
        state.seed = nuncio.seed();
        state.turned = nuncio.turned(partialTicks);
        state.overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(nuncio.hurtTime > 0));
        var kinds = nuncio.kinds();
        float walks = Math.min(1, (float) nuncio.position().subtract(nuncio.xOld, nuncio.yOld, nuncio.zOld).horizontalDistance() / FASTEST);
        var pieces = NuncioShape.robe(state.posture, state.seed, nuncio.walkAnimation.speed(partialTicks) > 0.01F ? Math.min(walks, nuncio.walkAnimation.speed(partialTicks) * 2) : 0, time);
        state.robe = new ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++)
        {
            var piece = pieces.get(i);
            state.robe.add(new Piece(PetalTextures.robe(nuncio.level(), kinds.get(i % kinds.size()), piece.half(), piece.length(), i), piece));
        }
        state.eggs = new ArrayList<>();
        int many = nuncio.eggs();
        for (int slot = 0; slot < NuncioRules.EGGS; slot++)
        {
            var kind = nuncio.egg(slot);
            float age = nuncio.eggAge(slot, partialTicks);
            var at = state.posture.egg(state.seed, slot, state.turned);
            state.eggs.add(new Egg(kind == null ? null : PetalTextures.shell(nuncio.level(), kind), NuncioShape.size(slot), slot, at, Mth.smoothstep(Math.min(1, age / NuncioRules.SWELLS)),
                    NuncioRules.ripe(age, many)));
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(Nuncio nuncio, float partialTicks)
    {
        return super.getBoundingBoxForCulling(nuncio, partialTicks).inflate(REACHES);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.translate(0, (state.posture.risen() - 1) * DEEP * PX, 0);
        for (var piece : state.robe)
            collector.submitCustomGeometry(poseStack, piece.type, (pose, buffer) -> piece(pose, buffer, piece.piece, state));
        collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) -> body(pose, buffer, state));
        for (int side = 0; side < 2; side++)
            eye(state, poseStack, collector, side == 0);
        if (state.posture.emptied() <= 0)
            for (var egg : state.eggs)
                if (egg.shell != null)
                {
                    poseStack.pushPose();
                    poseStack.translate(egg.at.x * PX, egg.at.y * PX, egg.at.z * PX);
                    poseStack.rotate(Axis.XP.rotation(state.posture.leans(NuncioPosture.HALO) + NuncioPosture.TIPPED));
                    poseStack.rotate(Axis.YP.rotation(state.turned + egg.slot * Mth.TWO_PI / NuncioRules.EGGS));
                    poseStack.scale(egg.grown, egg.grown, egg.grown);
                    egg(poseStack, collector, egg.shell, egg.size, egg.ripe, -1, state.lightCoords, state.overlay);
                    poseStack.popPose();
                }
        poseStack.popPose();
    }

    // Its robe

    private static void piece(PoseStack.Pose pose, VertexConsumer buffer, NuncioShape.Piece piece, State state)
    {
        var rows = piece.rows();
        for (int i = 0; i + 1 < rows.length; i++)
        {
            float v0 = Math.min(1, (float) i * NuncioShape.STEP / piece.length()), v1 = Math.min(1, (i + 1F) * NuncioShape.STEP / piece.length());
            strip(pose, buffer, rows[i].left(), rows[i].middle(), rows[i + 1].left(), rows[i + 1].middle(), 0, v0, v1, state);
            strip(pose, buffer, rows[i].middle(), rows[i].right(), rows[i + 1].middle(), rows[i + 1].right(), 0.5F, v0, v1, state);
        }
    }

    /** One half of a stretch of it, its foot the higher, seen from outside. */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Vector3f left, Vector3f right, Vector3f lowLeft, Vector3f lowRight, float u, float v0, float v1, State state)
    {
        var across = new Vector3f(right).sub(left).add(lowRight).sub(lowLeft);
        var down = new Vector3f(lowLeft).sub(left).add(lowRight).sub(right);
        var out = down.cross(across);
        if (out.lengthSquared() < 1.0E-6F)
            out.set(0, 1, 0);
        out.normalize();
        vertex(pose, buffer, lowLeft, u, v1, out, state.lightCoords, state.overlay);
        vertex(pose, buffer, lowRight, u + 0.5F, v1, out, state.lightCoords, state.overlay);
        vertex(pose, buffer, right, u + 0.5F, v0, out, state.lightCoords, state.overlay);
        vertex(pose, buffer, left, u, v0, out, state.lightCoords, state.overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Vector3f out, int light, int overlay)
    {
        buffer.addVertex(pose, at.x * PX, at.y * PX, at.z * PX).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, out.x, out.y, out.z);
    }

    // What wears it

    private static void body(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        var posture = state.posture;
        float emptied = posture.emptied();
        if (emptied < 1)
        {
            core(pose, buffer, state);
            float stands = 1 - emptied;
            var from = posture.hung(0, NECK_FROM * stands, 0);
            var to = posture.hung(0, NuncioPosture.NECK * stands, 0);
            if (from.distance(to) > 0.5F)
            {
                var neck = Frame.along(from, to, new Vector3f(0, 0, 1));
                box(pose, buffer, neck, -NECK, 0, -NECK, NECK, from.distance(to), NECK, STEM_U, STEM_V, 3, state);
                cap(pose, buffer, neck, from.distance(to), state);
            }
            if (emptied <= 0)
                for (var egg : state.eggs)
                    thread(pose, buffer, state, to, egg);
        }
        for (int side = 0; side < 2; side++)
        {
            boolean left = side == 0;
            if (emptied < 1)
                arm(pose, buffer, state, left);
            if (posture.left() > 0)
                hand(pose, buffer, state, left);
        }
    }

    /** The dark between its hides. */
    private static void core(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        float stands = 1 - state.posture.emptied();
        var ring = new Vector3f[RINGS + 1][SIDES];
        for (int i = 0; i <= RINGS; i++)
        {
            float up = Mth.lerp((float) i / RINGS, 0.3F, NuncioPosture.SHOULDERS + 2), out = NuncioShape.core(up);
            for (int side = 0; side < SIDES; side++)
            {
                float round = side * Mth.TWO_PI / SIDES;
                ring[i][side] = state.posture.hung(Mth.sin(round) * out, up * stands, Mth.cos(round) * out);
            }
        }
        for (int i = 0; i < RINGS; i++)
            for (int side = 0; side < SIDES; side++)
            {
                int next = (side + 1) % SIDES;
                Vector3f a = ring[i][side], b = ring[i][next], c = ring[i + 1][next], d = ring[i + 1][side];
                var out = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
                if (out.lengthSquared() < 1.0E-6F)
                    continue;
                out.normalize();
                float u = DARK_U + side * 3 % 24, v = DARK_V + i * 5 % 24;
                sheet(pose, buffer, a, u, v + 5, out, state);
                sheet(pose, buffer, b, u + 7, v + 5, out, state);
                sheet(pose, buffer, c, u + 7, v, out, state);
                sheet(pose, buffer, d, u, v, out, state);
            }
    }

    /** From the end of its neck out to an egg, sagging a little, or hanging short with none on it. */
    private static void thread(PoseStack.Pose pose, VertexConsumer buffer, State state, Vector3f neck, Egg egg)
    {
        float keeps = egg.shell == null ? BARE : Mth.lerp(egg.grown, BARE, 1);
        var to = new Vector3f(neck).lerp(egg.at, keeps);
        if (egg.shell == null)
            to.y -= SAGS;
        var middle = new Vector3f(neck).lerp(to, 0.5F).add(0, -SAGS * keeps, 0);
        for (int half = 0; half < 2; half++)
        {
            Vector3f from = half == 0 ? neck : middle, on = half == 0 ? middle : to;
            box(pose, buffer, Frame.along(from, on, new Vector3f(0, 1, 0)), -THREAD, 0, -THREAD, THREAD, from.distance(on), THREAD, THREAD_U, THREAD_V, 0, state);
        }
    }

    /** Threads from one place out to others, in pixels, as its eggs hang on, for whatever bears a few of its own. */
    static void threads(PoseStack poseStack, SubmitNodeCollector collector, Vector3f from, List<Vector3f> to, float thick, int light)
    {
        var state = new State();
        state.lightCoords = light;
        state.overlay = OverlayTexture.NO_OVERLAY;
        collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) ->
        {
            for (var end : to)
                box(pose, buffer, Frame.along(from, end, new Vector3f(0, 1, 0)), -thick, 0, -thick, thick, from.distance(end), thick, THREAD_U, THREAD_V, 0, state);
        });
    }

    private static void arm(PoseStack.Pose pose, VertexConsumer buffer, State state, boolean left)
    {
        var posture = state.posture;
        var wrist = posture.hand(left).wrist();
        // As it empties, what was its arm draws down into its hand
        var shoulder = posture.shoulder(left);
        var elbow = NuncioShape.elbow(shoulder, wrist, left);
        float gone = posture.emptied();
        var back = new Vector3f(0, 0, -1);
        if (gone < 0.5F)
        {
            var from = new Vector3f(shoulder).lerp(elbow, gone * 2);
            box(pose, buffer, Frame.along(from, elbow, back), -ARM, 0, -ARM, ARM, from.distance(elbow), ARM, STEM_U, STEM_V, left ? 5 : 11, state);
            var bend = Frame.along(elbow, wrist, back);
            box(pose, buffer, bend, -KNOT, -KNOT, -KNOT, KNOT, KNOT, KNOT, STEM_U, STEM_V, left ? 14 : 2, state);
        }
        var from = new Vector3f(elbow).lerp(wrist, Math.max(0, gone * 2 - 1));
        if (from.distance(wrist) > 0.5F)
            box(pose, buffer, Frame.along(from, wrist, back), -ARM * 0.86F, 0, -ARM * 0.86F, ARM * 0.86F, from.distance(wrist) + 1, ARM * 0.86F, STEM_U, STEM_V, left ? 8 : 1, state);
    }

    // Its hands

    /** Across a hand toward its left as it is seen from its back, along its fingers and out of its palm. */
    private static Frame frame(NuncioPosture posture, boolean left)
    {
        var hand = posture.hand(left);
        var at = new Vector3f(hand.wrist()).add(0, (posture.left() - 1) * SINKS, 0);
        var along = new Vector3f(hand.fingers()).normalize();
        var out = new Vector3f(hand.palm()).fma(-hand.palm().dot(along), along).normalize();
        return new Frame(at, new Vector3f(along).cross(out), along, out);
    }

    private static void hand(PoseStack.Pose pose, VertexConsumer buffer, State state, boolean left)
    {
        var hand = state.posture.hand(left);
        var frame = frame(state.posture, left);
        float thumb = left ? -1 : 1;
        box(pose, buffer, frame, -2.3F, -1, -1.3F, 2.3F, PALM_FROM + 0.5F, 1.3F, IVORY_U, IVORY_V, 3, state);
        box(pose, buffer, frame, -PALM_WIDE, PALM_FROM, -PALM_THICK, PALM_WIDE, PALM_TO, PALM_THICK, IVORY_U, IVORY_V, left ? 9 : 17, state);
        // The ball of its thumb
        box(pose, buffer, frame, thumb > 0 ? 1.8F : -PALM_WIDE - 0.7F, PALM_FROM + 0.6F, -1.1F, thumb > 0 ? PALM_WIDE + 0.7F : -1.8F, PALM_FROM + 5, PALM_THICK + 0.6F, IVORY_U, IVORY_V, 6, state);
        for (int i = 0; i < FINGERS.length; i++)
        {
            float side = (i - 1.5F) * APART, splayed = SPLAYED[i];
            // Its first finger is the one by its thumb
            int which = left ? i : FINGERS.length - 1 - i;
            if (!left)
                splayed = -SPLAYED[which];
            float curl = hand.curl() * (1 + (which - 1.5F) * 0.14F);
            finger(pose, buffer, frame.moved(side, PALM_TO - 0.4F, 0).leaned(splayed), curl, FINGERS[which], FINGER, state, i * 5);
        }
        finger(pose, buffer, frame.moved(thumb * PALM_WIDE, PALM_FROM + 3.4F, 0.4F).leaned(thumb * 0.85F), hand.curl() * 0.7F + 0.1F, 0.76F, FINGER + 0.12F, state, 23);
    }

    private static void finger(PoseStack.Pose pose, VertexConsumer buffer, Frame root, float curl, float size, float half, State state, int salt)
    {
        float near = NEAR * size, far = FAR * size;
        var first = root.bent(curl * ROOT_CURLS);
        box(pose, buffer, first, -half, 0, -half, half, near, half, IVORY_U, IVORY_V, salt, state);
        var second = first.moved(0, near - 0.3F, 0).bent(curl * MIDDLE_CURLS);
        float slim = half * 0.86F;
        box(pose, buffer, second, -slim, 0, -slim, slim, far - 1.6F, slim, IVORY_U, IVORY_V, salt + 7, state);
        box(pose, buffer, second, -slim * 0.8F, far - 1.7F, -slim * 0.8F, slim * 0.8F, far + 0.6F, slim * 0.8F, TIP_U, TIP_V, salt, state);
    }

    private static void eye(State state, PoseStack poseStack, SubmitNodeCollector collector, boolean left)
    {
        if (state.posture.left() <= 0)
            return;
        float open = state.posture.hand(left).open();
        var frame = frame(state.posture, left).moved(0, (PALM_FROM + PALM_TO) / 2 + 0.4F, PROUD - PALM_THICK);
        poseStack.pushPose();
        poseStack.translate(frame.at.x * PX, frame.at.y * PX, frame.at.z * PX);
        // The eye looks along Y, what is up on it toward -Z: out of the palm and along its fingers
        poseStack.rotate(new Quaternionf().setFromNormalized(new Matrix3f(frame.x, frame.z, new Vector3f(frame.y).negate())));
        int light = state.lightCoords;
        for (int lid = 0; lid < 2; lid++)
        {
            var faces = lid == 0 ? UPPER_LID : LOWER_LID;
            poseStack.pushPose();
            poseStack.rotate(Axis.XP.rotationDegrees(lid == 0 ? -UPPER * open : LOWER * open));
            collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) ->
            {
                for (var face : faces)
                    if (face.kind() == NuncioShape.Kind.LASH)
                        LumpRender.face(pose, buffer, face, TIP_U + IVORY_MIDDLE, TIP_V + IVORY_MIDDLE, 0, -1, light);
                    else
                        LumpRender.face(pose, buffer, face, IVORY_MIDDLE, IVORY_MIDDLE, 0, -1, light);
            });
            poseStack.popPose();
        }
        int lit = LightCoordsUtil.lightCoordsWithEmission(light, Math.clamp(Math.round(EYE_LIGHT * Math.min(1, open) + Math.max(0, open - 1) * WIDE_LIGHT), 0, 15));
        if (open > 0.02F)
            collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) ->
            {
                for (var face : EYE)
                    switch (face.kind())
                    {
                        case IRIS -> LumpRender.face(pose, buffer, face, IRIS_U, EYES_V, 0, -1, lit);
                        case PUPIL -> LumpRender.face(pose, buffer, face, SLIT_U, EYES_V, 0, -1, light);
                        default -> LumpRender.face(pose, buffer, face, WHITE_U, UNDER_V, 0, -1, light);
                    }
            });
        poseStack.popPose();
    }

    // Its eggs

    /** An egg about its middle, its shell off the texture of its kind's hide. */
    static void egg(PoseStack poseStack, SubmitNodeCollector collector, RenderType shell, int size, boolean ripe, int tint, int light, int overlay)
    {
        var faces = (ripe ? RIPE : WHOLE).get(size);
        collector.submitCustomGeometry(poseStack, shell, (pose, buffer) ->
        {
            for (var face : faces)
                if (!parted(face))
                    LumpRender.face(pose, buffer, face, PetalPaint.SHELL / 2F, PetalPaint.SHELL / 2F, 0, PetalPaint.SHELL, tint, light, overlay);
        });
        if (ripe)
            collector.submitCustomGeometry(poseStack, SHEET, (pose, buffer) ->
            {
                int lit = LightCoordsUtil.lightCoordsWithEmission(light, SEAM_LIGHT);
                for (var face : faces)
                    if (parted(face))
                        LumpRender.face(pose, buffer, face, SEAM_U, UNDER_V, 0, -1, lit);
            });
    }

    /** Its seam shows on the sides of it alone, or it would read as crumbs on its steps. */
    private static boolean parted(Lumps.Face<NuncioShape.Kind> face)
    {
        return face.kind() == NuncioShape.Kind.SEAM && face.axis() != 1;
    }

    // Boxes laid any way round

    /** A place and the three ways a box in it is laid along, in pixels. */
    private record Frame(Vector3f at, Vector3f x, Vector3f y, Vector3f z)
    {
        /** From one place to another, turned so that Z is as near one way as may be. */
        private static Frame along(Vector3f from, Vector3f to, Vector3f toward)
        {
            var y = new Vector3f(to).sub(from);
            if (y.lengthSquared() < 1.0E-6F)
                y.set(0, 1, 0);
            y.normalize();
            var z = new Vector3f(toward).fma(-toward.dot(y), y);
            if (z.lengthSquared() < 1.0E-3F)
                z.set(1, 0, 0).fma(-y.x, y);
            z.normalize();
            return new Frame(from, new Vector3f(y).cross(z), y, z);
        }

        private Vector3f of(float px, float py, float pz)
        {
            return new Vector3f(at).fma(px, x).fma(py, y).fma(pz, z);
        }

        private Frame moved(float px, float py, float pz)
        {
            return new Frame(of(px, py, pz), x, y, z);
        }

        /** Its length turned toward X, in radians. */
        private Frame leaned(float by)
        {
            float cos = Mth.cos(by), sin = Mth.sin(by);
            return new Frame(at, new Vector3f(x).mul(cos).fma(-sin, y), new Vector3f(y).mul(cos).fma(sin, x), z);
        }

        /** Its length turned toward Z, in radians. */
        private Frame bent(float by)
        {
            float cos = Mth.cos(by), sin = Mth.sin(by);
            return new Frame(at, x, new Vector3f(y).mul(cos).fma(sin, z), new Vector3f(z).mul(cos).fma(-sin, y));
        }
    }

    /** @param salt what sets the piece of the patch it is drawn off apart from another's */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Frame frame, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int salt, State state)
    {
        float wide = x1 - x0, tall = y1 - y0, deep = z1 - z0;
        var a = new Vector3f[] { frame.of(x0, y0, z0), frame.of(x1, y0, z0), frame.of(x1, y0, z1), frame.of(x0, y0, z1), frame.of(x0, y1, z0), frame.of(x1, y1, z0), frame.of(x1, y1, z1), frame.of(x0, y1, z1) };
        var x = frame.x;
        var y = frame.y;
        var z = frame.z;
        side(pose, buffer, a[3], a[2], a[6], a[7], wide, tall, z, u, v, salt, state);
        side(pose, buffer, a[1], a[0], a[4], a[5], wide, tall, new Vector3f(z).negate(), u, v, salt + 5, state);
        side(pose, buffer, a[2], a[1], a[5], a[6], deep, tall, x, u, v, salt + 11, state);
        side(pose, buffer, a[0], a[3], a[7], a[4], deep, tall, new Vector3f(x).negate(), u, v, salt + 17, state);
        side(pose, buffer, a[7], a[6], a[5], a[4], wide, deep, y, u, v, salt + 3, state);
        side(pose, buffer, a[0], a[1], a[2], a[3], wide, deep, new Vector3f(y).negate(), u, v, salt + 13, state);
    }

    /** One side seen from outside, its corners from the lower left round. */
    private static void side(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float wide, float tall, Vector3f out, int u, int v, int salt, State state)
    {
        int size = u == THREAD_U && v == THREAD_V ? 16 : 32;
        wide = Math.min(size, wide);
        tall = Math.min(size, tall);
        float u0 = u + Math.floorMod(salt * 7, Math.max(1, (int) (size - wide))), v0 = v + Math.floorMod(salt * 5, Math.max(1, (int) (size - tall)));
        sheet(pose, buffer, a, u0, v0 + tall, out, state);
        sheet(pose, buffer, b, u0 + wide, v0 + tall, out, state);
        sheet(pose, buffer, c, u0 + wide, v0, out, state);
        sheet(pose, buffer, d, u0, v0, out, state);
    }

    /** Where its neck is cut through, a hair over the end of it. */
    private static void cap(PoseStack.Pose pose, VertexConsumer buffer, Frame neck, float up, State state)
    {
        float over = up + 0.05F, middle = 8;
        sheet(pose, buffer, neck.of(-NECK, over, NECK), PITH_U + middle - NECK, PITH_V + middle + NECK, neck.y, state);
        sheet(pose, buffer, neck.of(NECK, over, NECK), PITH_U + middle + NECK, PITH_V + middle + NECK, neck.y, state);
        sheet(pose, buffer, neck.of(NECK, over, -NECK), PITH_U + middle + NECK, PITH_V + middle - NECK, neck.y, state);
        sheet(pose, buffer, neck.of(-NECK, over, -NECK), PITH_U + middle - NECK, PITH_V + middle - NECK, neck.y, state);
    }

    private static void sheet(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, Vector3f out, State state)
    {
        vertex(pose, buffer, at, u / LumpRender.SHEET, v / LumpRender.SHEET, out, state.lightCoords, state.overlay);
    }
}
