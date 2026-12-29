package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterRules;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.client.render.overgrowth.LumpRender.PX;

/** The flower of a daughter garden: whorls of petals low on the ground, by {@link WhorlShape}, painted with the hides of what it took, round an eye like its mother's. */
public class DaughterFlowerRender extends EntityRenderer<DaughterFlower, DaughterFlowerRender.State>
{
    /** How wide its eye is, half across, and the cup it sits in, how far that is sunk in the ground and how far ahead of it the eye is, in pixels. */
    private static final int   EYE = 5, CUP = 6;
    private static final float SUNK = 3, PROUD = 1.6F;
    /** How far its lids go open, in degrees. */
    private static final float UPPER = 62, LOWER = 52;
    /** How far open its petals are when it only just does its lids. */
    private static final float LOOKS = 0.45F;
    /** How many filaments stand round its eye, how far out, how long and how steeply, and how much further over it when it is shut. */
    private static final int   THREADS = 13;
    private static final float THREADS_OUT = 5.4F, THREADS_LONG = 8, STANDS = 0.95F, STANDS_SHUT = 1.05F, BENDS = 0.5F;
    /** How many petals one kind has while there are enough, how many kinds are shown, and how many ways one hide is painted. */
    private static final int   EACH = 5, SHOWN = 8, PAINTED = 2;
    /** How far a blow has its petals draw in, how much of a flinch that takes, and how far they sway, in radians. */
    private static final float DRAWS = 0.4F, DRAWN_BY = 0.25F, SWAYS = 0.025F;
    /** What its petals and leaves dry to, and how far it sinks as the last of it goes, in pixels. */
    private static final int   DRIED = 0xFF8A6440;
    private static final float SINKS = 5;
    /** How far out the soil it heaved up and its leaves lie, for a stem's. */
    private static final float SPREAD = 2.7F;
    private static final float CUP_SHADE = 0.8F;
    private static final int   GONE = 3;

    private static final List<Lumps.Face<HeartLumps.Kind>>               CUPPED = HeartLumps.cup(CUP);
    private static final Map<Integer, List<Lumps.Face<HeartLumps.Kind>>> BALLS  = new HashMap<>(), UPPERS = new HashMap<>(), LOWERS = new HashMap<>();

    public static class State extends EntityRenderState
    {
        float                        yaw, time, swollen, lids, stands, dried, sunk;
        int                          seed, eye;
        Quaternionf                  look   = new Quaternionf();
        final Allele[]               feeds  = new Allele[3];
        List<MonstranceRender.Petal> petals = List.of();
    }

    public DaughterFlowerRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(DaughterFlower flower, float partialTicks)
    {
        return super.getBoundingBoxForCulling(flower, partialTicks).inflate(1.6);
    }

    @Override
    public void extractRenderState(DaughterFlower flower, State state, float partialTicks)
    {
        super.extractRenderState(flower, state, partialTicks);
        state.yaw = flower.getYRot();
        state.time = flower.tickCount + partialTicks;
        state.seed = flower.seed();
        state.swollen = flower.swollen(partialTicks);
        for (int i = 0; i < 3; i++)
            state.feeds[i] = flower.feed(i);
        float withers = Math.max(0, flower.withers(partialTicks)), open = flower.open(partialTicks), snap = flower.snap(partialTicks);
        float flinch = flower.flinch(partialTicks) / DaughterFlower.FLINCHES;
        float drawn = flinch >= 1 ? 0 : flinch < DRAWN_BY ? flinch / DRAWN_BY : 1 - Mth.smoothstep((flinch - DRAWN_BY) / (1 - DRAWN_BY));
        state.dried = Mth.smoothstep(Math.min(1, withers / DaughterFlower.DRIES));
        state.sunk = Mth.clamp((withers - DaughterFlower.DRIES) / (DaughterFlower.GONE - DaughterFlower.DRIES), 0, 1);
        float shut = Math.max(DaughterRules.shut(snap), drawn * DRAWS) * (1 - state.dried), flat = Math.max(DaughterRules.flat(snap), state.dried);
        // Its lids go up only once its petals are out of the way
        state.lids = Mth.smoothstep(Mth.clamp((open - LOOKS) / (1 - LOOKS), 0, 1)) * (1 - Math.min(1, shut * 1.5F)) * (1 - state.dried);
        state.stands = STANDS + STANDS_SHUT * Math.max(1 - open, shut);
        state.eye = Math.round(EYE * (1 - Math.min(1, state.dried * 1.4F)));
        var look = flower.look(partialTicks);
        state.look = new Quaternionf().rotationTo(0, 1, 0, (float) look.x, (float) look.y, (float) look.z);
        petals(flower, state, Mth.smoothstep(open), flat, shut, partialTicks);
    }

    private static void petals(DaughterFlower flower, State state, float open, float flat, float shut, float partialTicks)
    {
        var kinds = flower.petals();
        int shown = Math.min(SHOWN, kinds.size());
        int tint = ARGB.linearLerp(state.dried, -1, DRIED), nth = 0, all = 0;
        for (int petals : WhorlShape.PETALS)
            all += petals;
        state.petals = new ArrayList<>(all);
        for (int whorl = 0; whorl < DaughterRules.WHORLS; whorl++)
        {
            float shed = flower.shed(whorl, partialTicks), grown = flower.grown(whorl);
            for (int petal = 0; petal < WhorlShape.PETALS[whorl]; petal++, nth++)
            {
                if (grown <= 0.05F)
                    continue;
                // A kind has petals here and there over the whole of it
                int drawn = Math.floorMod(nth * 7 + state.seed, all), kind = shown * EACH > all ? drawn * shown / all : drawn / EACH;
                var of = kind < shown ? kinds.get(kind) : null;
                float sway = Mth.sin(state.time * 0.045F + nth * 1.7F) * SWAYS * (1 - state.dried) * (shed < 0 ? 1 : 0);
                var rows = WhorlShape.rows(whorl, petal, open, flat, shut, Mth.smoothstep(grown), shed, sway);
                int half = WhorlShape.HALF[whorl], length = WhorlShape.LONG[whorl], color = shed < 0 ? tint : ARGB.linearLerp(Mth.clamp(shed / DaughterRules.SHEDS, 0, 1), tint, DRIED);
                state.petals.add(new MonstranceRender.Petal(PetalTextures.scale(flower.level(), of, half, length, nth % PAINTED), rows, half * Mth.lerp(grown, 0.4F, 1), length, color, null));
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        int light = state.lightCoords;
        GreatStemRender.foot(poseStack, collector, state.feeds, state.seed, (1 - state.sunk) * Math.min(1, state.swollen * 1.4F), SPREAD, state.dried, 0, light);
        poseStack.pushPose();
        poseStack.translate(0, -state.sunk * SINKS * PX, 0);
        poseStack.scale(state.swollen, state.swollen, state.swollen);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        for (var petal : state.petals)
            collector.submitCustomGeometry(poseStack, petal.type(), (pose, buffer) -> MonstranceRender.petal(pose, buffer, petal, light));
        poseStack.popPose();
        poseStack.translate(0, -SUNK * PX, 0);
        eye(state, poseStack, collector, light);
        poseStack.popPose();
    }

    private static void eye(State state, PoseStack poseStack, SubmitNodeCollector collector, int light)
    {
        int green = ARGB.linearLerp(state.dried, ARGB.scaleRGB(GlebeTints.feed(state.feeds[0]), CUP_SHADE), DRIED);
        collector.submitCustomGeometry(poseStack, GreatStemRender.SHEET, (pose, buffer) ->
        {
            for (var face : CUPPED)
                if (face.kind() == HeartLumps.Kind.CUP)
                    LumpRender.face(pose, buffer, face, GardenBudRender.PATCH / 2F, GardenBudRender.PATCH / 2F, 0, green, light);
        });
        int lit = LightCoordsUtil.lightCoordsWithEmission(light, Math.round(MonstranceRender.BEAD_LIGHT * (1 - state.dried)));
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) ->
        {
            MonstranceRender.eye(pose, buffer, CUPPED, light);
            float bends = 1 - Mth.clamp((state.stands - STANDS) / STANDS_SHUT, 0, 1) * 1.6F;
            for (int i = 0; i < THREADS; i++)
            {
                float odd = Mth.sin(i * 12.9898F), lift = Mth.lerp(state.dried, state.stands, 0.1F) + odd * 0.1F + Mth.sin(state.time * 0.07F + i * 0.9F) * 0.03F;
                MonstranceRender.thread(pose, buffer, (i + odd * 0.2F) * Mth.TWO_PI / THREADS, THREADS_OUT, THREADS_LONG * (1 + odd * 0.12F), lift, BENDS * bends, i % 2, light, lit);
            }
        });
        if (state.eye < GONE)
            return;
        poseStack.pushPose();
        poseStack.translate(0, (HeartLumps.THROAT + PROUD) * PX, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));
        lid(poseStack, collector, UPPERS.computeIfAbsent(state.eye, missing -> HeartLumps.lid(missing, true)), -UPPER * state.lids, light);
        lid(poseStack, collector, LOWERS.computeIfAbsent(state.eye, missing -> HeartLumps.lid(missing, false)), LOWER * state.lids, light);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0, (HeartLumps.THROAT + PROUD) * PX, 0);
        poseStack.rotate(state.look);
        var ball = BALLS.computeIfAbsent(state.eye, HeartLumps::ball);
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) -> MonstranceRender.eye(pose, buffer, ball, light));
        poseStack.popPose();
    }

    private static void lid(PoseStack poseStack, SubmitNodeCollector collector, List<Lumps.Face<HeartLumps.Kind>> lid, float turned, int light)
    {
        poseStack.pushPose();
        poseStack.rotate(Axis.XP.rotationDegrees(turned));
        collector.submitCustomGeometry(poseStack, MonstranceRender.HEART, (pose, buffer) -> MonstranceRender.eye(pose, buffer, lid, light));
        poseStack.popPose();
    }
}
