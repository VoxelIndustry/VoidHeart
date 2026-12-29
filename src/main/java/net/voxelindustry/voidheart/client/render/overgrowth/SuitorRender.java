package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Suitor;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A Suitor: the Monstrance's eye in small on a furled bud, between four round petals beaten as wings. They are pale until it comes up to a creature, then
 * take that one's hide from the root out. It is drawn facing +Z.
 */
public class SuitorRender extends EntityRenderer<Suitor, SuitorRender.State>
{
    private static final float PX = LumpRender.PX;

    /** A pair of its wings: how long and half how wide, in pixels, how far it is lifted, in degrees, and where it is rooted, aside, up and back. */
    private record Pair(int length, int half, float lifted, float aside, float up, float back, float behind)
    {
    }

    private static final Pair[] PAIRS = { new Pair(18, 7, 32, 2.5F, 1.5F, 1.5F, 0), new Pair(12, 5, -38, 2.5F, -1.5F, 2, 9) };
    /** How long a stretch of a wing is, in pixels, how much further its tip lags than its root, and how much of its turning. */
    private static final int   STEP = 2;
    private static final float LAGS = 0.35F;
    /** How ragged the edge of what it takes on is, in pixels, and how much past its tip that runs. */
    private static final float RAGGED = 3;
    /** How many different sets of wings there are. */
    private static final int   SETS = 6;

    /** Half as wide as its eye is and how large its bud is, in pixels. */
    private static final int   EYE = 4;
    private static final float BUD = 4;
    /** From where back its eye sits in green, in pixels, and how much darker that and the grooves of its bud are. */
    private static final float CUPPED = -0.5F, CUP_SHADE = 0.8F, GROOVE_SHADE = 0.6F;
    /** How far its bud hangs back from straight down, and how far it leans ahead in flight, in degrees. */
    private static final float HANGS = 24, LEANS = 30;
    private static final float[] SHADES = { 1, 0.88F, 0.94F };

    /** Its feelers: how long each of their two stretches is, in pixels, and how its roots trail. */
    private static final float FEELER = 4, ROOT = 4.5F, DRAGS = 26;
    private static final float[][] ROOTS = { { -1.6F, 0.4F, 1.1F }, { -0.5F, -0.6F, 1.4F }, { 0.7F, 0.5F, 0.9F }, { 1.7F, -0.4F, 1.25F } };

    private static final List<Lumps.Face<HeartLumps.Kind>> BALL = HeartLumps.ball(EYE, CUPPED);
    private static final List<Lumps.Face<BudShape.Kind>>   BODY = BudShape.faces(BUD, -1, 0);

    public static class State extends EntityRenderState
    {
        float yaw, wings, lags, tilt, coated, time;
        boolean struck;
        Vec3  trails = Vec3.ZERO;
        final int[] greens = new int[3];
        final RenderType[] pale = new RenderType[4];
        final @Nullable RenderType[] coat = new RenderType[4];
    }

    public SuitorRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.3F;
        shadowStrength = 0.5F;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(Suitor suitor, State state, float partialTicks)
    {
        super.extractRenderState(suitor, state, partialTicks);
        state.yaw = Mth.rotLerp(partialTicks, suitor.yBodyRotO, suitor.yBodyRot);
        state.wings = suitor.wings(partialTicks);
        state.tilt = suitor.tilt(partialTicks);
        state.coated = suitor.coated(partialTicks);
        state.time = suitor.tickCount + partialTicks;
        state.trails = suitor.trails(partialTicks);
        state.struck = suitor.hurtTime > 0;
        for (int i = 0; i < 3; i++)
            state.greens[i] = ARGB.scaleRGB(GlebeTints.feed(suitor.feed(i)), SHADES[i]);
        int set = Math.floorMod(suitor.getId(), SETS);
        for (int wing = 0; wing < 4; wing++)
        {
            var pair = PAIRS[wing / 2];
            // Each shows another part of the hide
            int seed = set * 4 + wing * 11 + 3;
            state.pale[wing] = PetalTextures.wing(suitor.level(), null, pair.half, pair.length, seed);
            state.coat[wing] = state.coated == 0 ? null : PetalTextures.wing(suitor.level(), suitor.coat(), pair.half, pair.length, seed);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        int light = state.lightCoords, overlay = OverlayTexture.pack(0, state.struck);
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.rotate(Axis.XP.rotationDegrees(LEANS * state.tilt));
        for (int wing = 0; wing < 4; wing++)
        {
            int which = wing;
            collector.submitCustomGeometry(poseStack, state.pale[wing], (pose, buffer) -> wing(pose, buffer, state, which, false, light, overlay));
            if (state.coat[wing] != null)
                collector.submitCustomGeometry(poseStack, state.coat[wing], (pose, buffer) -> wing(pose, buffer, state, which, true, light, overlay));
        }

        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(180 + HANGS + state.tilt * HANGS));
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) ->
        {
            for (var face : BODY)
            {
                boolean seam = face.kind() == BudShape.Kind.SEAM;
                LumpRender.face(pose, buffer, face, GardenBudRender.PATCH / 2F, 0, seam ? ARGB.scaleRGB(state.greens[0], GROOVE_SHADE) : state.greens[Math.min(2, face.kind().ordinal())], light);
            }
        });
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0, PX, 1.5F * PX);
        // The eye keeps level however it leans
        poseStack.rotate(Axis.XP.rotationDegrees(90 - LEANS * state.tilt * 0.8F));
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) -> MonstranceRender.eye(pose, buffer, BALL, light));
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) ->
        {
            for (var face : BALL)
                if (face.kind() == HeartLumps.Kind.CUP)
                    LumpRender.face(pose, buffer, face, GardenBudRender.PATCH / 2F, GardenBudRender.PATCH / 2F, 0, ARGB.scaleRGB(state.greens[1], CUP_SHADE), light);
        });
        poseStack.popPose();

        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) ->
        {
            feelers(pose, buffer, state, light);
            roots(pose, buffer, state, light);
        });
        poseStack.popPose();
    }

    /** One wing in short stretches, each turned a little less than the last, those its new looks have come to in one texture and the rest in the other. */
    private static void wing(PoseStack.Pose pose, VertexConsumer buffer, State state, int wing, boolean coat, int light, int overlay)
    {
        var pair = PAIRS[wing / 2];
        int side = wing % 2 == 0 ? 1 : -1, rows = pair.length / STEP;
        float lift = pair.lifted * Mth.DEG_TO_RAD, out = Mth.cos(lift), rises = Mth.sin(lift);
        float edge = state.coated * (pair.length + RAGGED * 2);
        float x = side * pair.aside, y = pair.up, z = -pair.back;
        for (int row = 0; row < rows; row++)
        {
            float from = turned(state, pair, (float) row / rows), to = turned(state, pair, (row + 1F) / rows);
            float toX = x + side * out * Mth.cos(from) * STEP, toY = y + rises * STEP, toZ = z - out * Mth.sin(from) * STEP;
            for (int across = -1; across <= 1; across += 2)
            {
                float ragged = (Mth.sin(row * 2.4F + wing * 1.7F + across) + 1) * RAGGED;
                if (row * STEP + ragged < edge != coat)
                    continue;
                float v0 = (float) row / rows, v1 = (row + 1F) / rows, far = across < 0 ? 0 : 1;
                // Once either way round, and lit from above whichever side is seen, as light comes through a petal
                for (int i = 0; i < 8; i++)
                {
                    int corner = i < 4 ? i : 7 - i;
                    boolean ends = corner == 1 || corner == 2, edges = corner >= 2;
                    float angle = ends ? to : from, wide = edges ? across * pair.half : 0;
                    float px = (ends ? toX : x) - side * rises * Mth.cos(angle) * wide, py = (ends ? toY : y) + out * wide, pz = (ends ? toZ : z) + rises * Mth.sin(angle) * wide;
                    buffer.addVertex(pose, px * PX, py * PX, pz * PX).setColor(-1).setUv(edges ? far : 0.5F, ends ? v1 : v0).setOverlay(overlay).setLight(light)
                            .setNormal(pose, 0, 1, 0);
                }
            }
            x = toX;
            y = toY;
            z = toZ;
        }
    }

    /** How far back a wing is folded so far along it, in radians: its tip drags behind its root. */
    private static float turned(State state, Pair pair, float along)
    {
        return (state.wings * (1 - LAGS * along) + pair.behind) * Mth.DEG_TO_RAD;
    }

    private static void feelers(PoseStack.Pose pose, VertexConsumer buffer, State state, int light)
    {
        int lit = LightCoordsUtil.lightCoordsWithEmission(light, 4);
        for (int side = -1; side <= 1; side += 2)
        {
            float sways = Mth.sin(state.time * 0.17F + side) * 0.12F, x = side * 1.5F, y = 4.5F, z = 1.5F;
            for (int stretch = 0; stretch < 2; stretch++)
            {
                float out = 0.35F + stretch * 0.65F + sways, sin = Mth.sin(out) * side, cos = Mth.cos(out);
                float toX = x + sin * FEELER, toY = y + cos * FEELER, toZ = z + 0.8F;
                MonstranceRender.rod(pose, buffer, x, y, z, toX, toY, toZ, cos, -sin, 0, 0, 0, 1, 0.4F, MonstranceRender.THREAD_U, stretch * 8, stretch * 8 + 8, light, false);
                x = toX;
                y = toY;
                z = toZ;
            }
            MonstranceRender.rod(pose, buffer, x, y - 0.6F, z, x, y + 0.6F, z, 1, 0, 0, 0, 0, 1, 0.6F, MonstranceRender.BEAD_U, 0, 2, lit, true);
        }
    }

    /** Pale threads under it that hang straight and drag behind wherever it goes. */
    private static void roots(PoseStack.Pose pose, VertexConsumer buffer, State state, int light)
    {
        for (int i = 0; i < ROOTS.length; i++)
        {
            var root = ROOTS[i];
            float x = root[0], y = -3.5F, z = root[1] - 1.5F, long_ = ROOT * root[2];
            for (int stretch = 0; stretch < 2; stretch++)
            {
                float drag = DRAGS * (stretch + 1) * 0.12F, sways = Mth.sin(state.time * 0.11F + i * 1.7F - stretch) * 0.14F;
                float bx = (float) Mth.clamp(state.trails.x * -drag, -1.4, 1.4) + sways, by = -1, bz = (float) Mth.clamp(state.trails.z * -drag, -1.6, 1.6) + sways * 0.6F;
                float far = Mth.sqrt(bx * bx + by * by + bz * bz);
                bx /= far;
                by /= far;
                bz /= far;
                float toX = x + bx * long_, toY = y + by * long_, toZ = z + bz * long_;
                float flat = Mth.sqrt(bx * bx + by * by), qx = -by / flat, qy = bx / flat;
                MonstranceRender.rod(pose, buffer, x, y, z, toX, toY, toZ, qx, qy, 0, qy * bz, -qx * bz, qx * by - qy * bx, 0.4F, MonstranceRender.THREAD_U + MonstranceRender.THREAD_WIDE,
                        8 + stretch * 8, 16 + stretch * 8, light, false);
                x = toX;
                y = toY;
                z = toZ;
            }
        }
    }
}
