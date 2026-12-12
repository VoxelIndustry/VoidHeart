package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.screen.KernacianCarvings;
import net.voxelindustry.voidheart.client.screen.RuneCarving;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymanPattern;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Tallyman's mark. Counting, it is a row of glowing green strokes over its player's head, facing whoever looks, losing its rightmost stroke at each
 * count with a short fade; a player striking it off at a stone draws a near-white line across it from left to right. Run out, it is one long stroke
 * raised over where they stood, rising a little through its beat, with a ring of short strokes laid on the floor round the place it will land, brightening
 * as the beat runs out; then it tips over and comes down flat across the place, and lies there fading. Its own player sees their count on the HUD in first
 * person instead ({@link TallyHud}). Everything draws lit whatever the light, in block pixels from its sheet.
 */
public class TallyMarkRender extends EntityRenderer<TallyMark, TallyMarkRender.State>
{
    public static final Identifier  TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/tally_mark.png");
    private static final RenderType TYPE       = RenderTypes.entityTranslucentEmissive(TEXTURE);
    /** The Tallyman's Count, a litany's: the same strokes in Stillness blue, and its count a ring of the script's characters. */
    public static final Identifier  LITANY_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/litany/tallymans_count.png");
    private static final RenderType LITANY_TYPE    = RenderTypes.entityTranslucentEmissive(LITANY_TEXTURE);
    private static final RenderType SCRIPT_TYPE    = RenderTypes.entityTranslucentEmissive(KernacianCarvings.SCRIPT);
    /** The script atlas: one row of characters this many pixels square, on a sheet this size. */
    private static final int        SCRIPT_CELL    = RuneCarving.SOURCE;
    private static final float      SCRIPT_W       = 96;
    private static final float      SCRIPT_H       = 32;
    /** The count's ring of characters over the head: its radius, how fast it turns in degrees a tick, and their tint. */
    private static final float      RING_RADIUS    = 0.5F;
    private static final float      RING_TURN      = 1.5F;
    private static final int        STILLNESS_RGB  = 0x7FB8FF;
    public static final float       SHEET      = 64;
    private static final float      PIXEL      = 1 / 16F;
    private static final int        GLOW_LIGHT = LightCoordsUtil.pack(15, 15);

    /** A stroke of the count on its sheet, and the gap between two. */
    public static final int    BAR_W       = 3;
    public static final int    BAR_H       = 10;
    public static final int    BAR_GAP     = 1;
    /** How far over the top of its player's head the count's middle hangs. */
    private static final float OVER_HEAD   = 0.55F;
    private static final int   COUNT_ALPHA = 235;
    /** How long the stroke it last lost takes to fade. */
    public static final int    LOST_TICKS  = 6;
    /** The line struck across the count, on its sheet. */
    public static final int    LINE_U      = 8;
    public static final int    LINE_W      = 24;
    public static final int    LINE_H      = 14;

    /** The falling stroke's face, sides and ends on its sheet. */
    private static final int   STROKE_U     = 32;
    private static final int   STROKE_W     = 8;
    private static final int   STROKE_H     = 48;
    private static final int   SIDE_U       = 40;
    private static final int   SIDE_W       = 4;
    private static final int   CAP_U        = 44;
    /** Its middle's height over the floor while raised, how much it rises through its beat, and how far it leans while raised. */
    private static final float RAISED       = 3.6F;
    private static final float RISE         = 0.5F;
    private static final float LEAN         = 20;
    /** How long it takes to appear, and how far it lies over the floor once down. */
    private static final int   APPEAR_TICKS = 4;
    private static final float LIES_LIFT    = 0.01F;
    /** The ring of short strokes round where it lands: how many, how high over the floor, and how bright from the beat's start to its end. */
    private static final int   RING         = 12;
    private static final float RING_LIFT    = 0.02F;
    private static final int   RING_LOW     = 60;
    private static final int   RING_HIGH    = 230;

    public static class State extends EntityRenderState
    {
        boolean litany;
        float   age;
        boolean falling;
        boolean hidden;
        int     strokes;
        float   lost;
        float   striking;
        float   blowAge;
        float   yaw;
        double  headX;
        double  headY;
        double  headZ;
    }

    public TallyMarkRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(TallyMark mark, State state, float partialTicks)
    {
        super.extractRenderState(mark, state, partialTicks);
        state.falling = mark.falling();
        state.litany = mark.isLitany();
        state.age = mark.tickCount + partialTicks;
        state.strokes = mark.strokes();
        state.lost = mark.lostFade(partialTicks, LOST_TICKS);
        state.striking = Math.min(1, mark.striking() / (float) TallymanPattern.STRIKE_TICKS);
        state.blowAge = mark.blowAge(partialTicks);
        state.yaw = Math.floorMod(mark.getId() * 47, 180);
        state.hidden = true;
        var target = mark.target();
        if (!state.falling && target != null)
        {
            // The count rides its player's head as they are drawn, not a tick behind as the mark is
            var at = target.getPosition(partialTicks);
            var self = mark.getPosition(partialTicks);
            state.headX = at.x - self.x;
            state.headY = at.y - self.y + target.getBbHeight() + OVER_HEAD;
            state.headZ = at.z - self.z;
            var minecraft = Minecraft.getInstance();
            state.hidden = target == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(TallyMark mark, float partialTicks)
    {
        return super.getBoundingBoxForCulling(mark, partialTicks).expandTowards(0, RAISED + RISE + 2, 0).inflate(TallymanPattern.BLOW_REACH + 1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (state.falling)
            submitBlow(state, poseStack, collector);
        else if (!state.hidden && state.litany)
            submitLitanyCount(state, poseStack, collector, camera);
        else if (!state.hidden)
            submitCount(state, poseStack, collector, camera);
    }

    private static void submitCount(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(state.headX, state.headY, state.headZ);
        // As the name tag faces the camera, +x to the right of the screen and +y up
        poseStack.rotate(camera.orientation);
        int strokes = state.strokes;
        float lost = state.lost;
        float striking = state.striking;
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            int width = TallymanPattern.STROKES * (BAR_W + BAR_GAP) - BAR_GAP;
            for (int i = 0; i < TallymanPattern.STROKES; i++)
            {
                float alpha = i < strokes ? COUNT_ALPHA : i == strokes ? COUNT_ALPHA * lost : 0;
                if (alpha <= 0)
                    continue;
                float left = (i * (BAR_W + BAR_GAP) - width / 2F) * PIXEL;
                flat(pose, buffer, left, -BAR_H / 2F * PIXEL, BAR_W * PIXEL, BAR_H * PIXEL, 0, 0, BAR_W, BAR_H, ARGB.color((int) alpha, 0xFFFFFF));
            }
            if (striking > 0)
            {
                float shown = LINE_W * striking;
                flat(pose, buffer, -LINE_W / 2F * PIXEL, -LINE_H / 2F * PIXEL, shown * PIXEL, LINE_H * PIXEL, LINE_U, 0, shown, LINE_H,
                        ARGB.color(COUNT_ALPHA, 0xFFFFFF));
            }
        });
        poseStack.popPose();
    }

    /** The litany's count: a slowly turning ring of the script's characters over the head, each facing whoever looks, going out one by one. */
    private static void submitLitanyCount(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        float turn = state.age * RING_TURN * Mth.DEG_TO_RAD;
        float half = SCRIPT_CELL / 2F * PIXEL;
        for (int i = 0; i < TallymanPattern.STROKES; i++)
        {
            float alpha = i < state.strokes ? COUNT_ALPHA : i == state.strokes ? COUNT_ALPHA * state.lost : 0;
            if (alpha <= 0)
                continue;
            float angle = turn + i * Mth.TWO_PI / TallymanPattern.STROKES;
            int character = Math.floorMod(i * 7 + 3, RuneScript.CHARACTERS);
            float u = character * SCRIPT_CELL;
            int color = ARGB.color((int) alpha, STILLNESS_RGB);
            poseStack.pushPose();
            poseStack.translate(state.headX + Mth.cos(angle) * RING_RADIUS, state.headY, state.headZ + Mth.sin(angle) * RING_RADIUS);
            poseStack.rotate(camera.orientation);
            collector.submitCustomGeometry(poseStack, SCRIPT_TYPE, (pose, buffer) ->
            {
                float u0 = u / SCRIPT_W, u1 = (u + SCRIPT_CELL) / SCRIPT_W, v1 = SCRIPT_CELL / SCRIPT_H;
                vertex(pose, buffer, -half, -half, 0, u0, v1, color, 0, 0, 1);
                vertex(pose, buffer, half, -half, 0, u1, v1, color, 0, 0, 1);
                vertex(pose, buffer, half, half, 0, u1, 0, color, 0, 0, 1);
                vertex(pose, buffer, -half, half, 0, u0, 0, color, 0, 0, 1);
            });
            poseStack.popPose();
        }
    }

    /** A quad facing +z from its bottom left, its sheet's region from its top left, y up. */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float w, float h, float u, float v, float uw, float vh, int color)
    {
        float u0 = u / SHEET, u1 = (u + uw) / SHEET, v0 = v / SHEET, v1 = (v + vh) / SHEET;
        vertex(pose, buffer, x, y, 0, u0, v1, color, 0, 0, 1);
        vertex(pose, buffer, x + w, y, 0, u1, v1, color, 0, 0, 1);
        vertex(pose, buffer, x + w, y + h, 0, u1, v0, color, 0, 0, 1);
        vertex(pose, buffer, x, y + h, 0, u0, v0, color, 0, 0, 1);
    }

    private static void submitBlow(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var type = state.litany ? LITANY_TYPE : TYPE;
        float age = state.blowAge;
        int beat = TallymanPattern.BLOW_BEAT;
        int down = beat + TallymanPattern.BLOW_FALL;
        float fallen = (float) TallymanPattern.fallen(age);
        float appear = Mth.clamp(age / APPEAR_TICKS, 0, 1);
        float fade = age <= down ? 1 : Mth.clamp(1 - (age - down) / TallymanPattern.BLOW_LIES, 0, 1);
        int strokeAlpha = (int) (255 * appear * fade);
        if (strokeAlpha <= 0)
            return;

        if (age < down)
        {
            int ringAlpha = (int) Mth.lerp(Mth.clamp(age / beat, 0, 1), RING_LOW, RING_HIGH);
            poseStack.pushPose();
            poseStack.translate(0, RING_LIFT, 0);
            collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> ring(pose, buffer, ARGB.color((int) (ringAlpha * appear), 0xFFFFFF)));
            poseStack.popPose();
        }

        float raised = RAISED + RISE * Mth.clamp(age / beat, 0, 1);
        float half = STROKE_H / 2F * PIXEL;
        float thick = SIDE_W / 2F * PIXEL;
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(state.yaw));
        poseStack.translate(0, Mth.lerp(fallen, raised, thick + LIES_LIFT), 0);
        poseStack.rotate(Axis.XP.rotationDegrees(Mth.lerp(fallen, LEAN, 90)));
        int color = ARGB.color(strokeAlpha, 0xFFFFFF);
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> stroke(pose, buffer, STROKE_W / 2F * PIXEL, half, thick, color));
        poseStack.popPose();
    }

    /** Short strokes lying on the floor round where the blow lands, each pointing outward. */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, int color)
    {
        float radius = (float) TallymanPattern.BLOW_REACH;
        float halfW = BAR_W / 2F * PIXEL, halfL = BAR_H / 2F * PIXEL;
        for (int i = 0; i < RING; i++)
        {
            float angle = i * Mth.TWO_PI / RING;
            float cos = Mth.cos(angle), sin = Mth.sin(angle);
            // Along the stroke outward, and across it
            float ax = cos * halfL, az = sin * halfL, cx = -sin * halfW, cz = cos * halfW;
            float mx = cos * radius, mz = sin * radius;
            vertex(pose, buffer, mx - ax - cx, 0, mz - az - cz, 0, (float) BAR_H / SHEET, color, 0, 1, 0);
            vertex(pose, buffer, mx - ax + cx, 0, mz - az + cz, BAR_W / SHEET, (float) BAR_H / SHEET, color, 0, 1, 0);
            vertex(pose, buffer, mx + ax + cx, 0, mz + az + cz, BAR_W / SHEET, 0, color, 0, 1, 0);
            vertex(pose, buffer, mx + ax - cx, 0, mz + az - cz, 0, 0, color, 0, 1, 0);
        }
    }

    /** The long stroke, a box round its middle: its face to ±z, its sides to ±x, its ends to ±y. */
    private static void stroke(PoseStack.Pose pose, VertexConsumer buffer, float w, float h, float d, int color)
    {
        float fu0 = STROKE_U / SHEET, fu1 = (STROKE_U + STROKE_W) / SHEET, fv1 = STROKE_H / SHEET;
        float su0 = SIDE_U / SHEET, su1 = (SIDE_U + SIDE_W) / SHEET;
        float cu0 = CAP_U / SHEET, cu1 = (CAP_U + STROKE_W) / SHEET, cv1 = SIDE_W / SHEET;
        // Front, -z, and back, +z
        quad(pose, buffer, color, 0, 0, -1, -w, -h, -d, w, -h, -d, w, h, -d, -w, h, -d, fu0, fu1, 0, fv1);
        quad(pose, buffer, color, 0, 0, 1, w, -h, d, -w, -h, d, -w, h, d, w, h, d, fu0, fu1, 0, fv1);
        // Sides
        quad(pose, buffer, color, -1, 0, 0, -w, -h, d, -w, -h, -d, -w, h, -d, -w, h, d, su0, su1, 0, fv1);
        quad(pose, buffer, color, 1, 0, 0, w, -h, -d, w, -h, d, w, h, d, w, h, -d, su0, su1, 0, fv1);
        // Ends
        quad(pose, buffer, color, 0, 1, 0, -w, h, -d, w, h, -d, w, h, d, -w, h, d, cu0, cu1, 0, cv1);
        quad(pose, buffer, color, 0, -1, 0, -w, -h, d, w, -h, d, w, -h, -d, -w, -h, -d, cu0, cu1, 0, cv1);
    }

    /** A quad from its bottom left, counter-clockwise seen from outside, its texture's region from u0 to u1 across and v0 (its top) to v1 down. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float u1, float v0, float v1)
    {
        vertex(pose, buffer, x0, y0, z0, u0, v1, color, nx, ny, nz);
        vertex(pose, buffer, x1, y1, z1, u1, v1, color, nx, ny, nz);
        vertex(pose, buffer, x2, y2, z2, u1, v0, color, nx, ny, nz);
        vertex(pose, buffer, x3, y3, z3, u0, v0, color, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(GLOW_LIGHT)
                .setNormal(pose, nx, ny, nz);
    }
}
