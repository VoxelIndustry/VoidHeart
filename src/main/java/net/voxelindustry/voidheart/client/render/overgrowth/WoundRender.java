package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GreatStem;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SutureRules;

/** What is drawn of a Monstrance's wound: who looks out of it, the filaments laid over it, and the light that climbs the stem to them as it is paid. */
final class WoundRender
{
    /** Its sheet and its stem's, near white, for what is lit to be tinted. */
    static final RenderType         LIT      = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/monstrance_lit"));
    private static final RenderType STEM_LIT = RenderTypes.entityCutout(GreatStemRender.texture("entity/overgrowth/garden_bud_lit"));

    /** A filament before it bends, as it lies knit, and once the knot is shut. */
    private static final int   STANDS = 0xFFA6A2AC, KNIT = 0xFFDCC8FF, KNOT = 0xFFA29AAC;
    private static final int   LOOKS = 0xFFA8FF5C, SLIT = 0xFF1F4A14;
    /** How high over the end of the stem those who look out are, and how thick, in pixels. */
    private static final float DEEP = 4.4F, THICK = 0.8F;
    /** How often each blinks, roughly, and for how long, in ticks. */
    private static final int   BLINKS = 83, BLINK = 6;
    /** How high one swings on its way over, in pixels. */
    private static final float SWINGS = 6;

    /** How much thicker than the stem the light on it is, how many of its rings one winds up in going round it, how long each is and how long it takes over one, in ticks. */
    private static final float PROUD = 1.07F;
    private static final int   RUNS = 8, RUN = 3;
    private static final float CLIMBS = 2;
    private static final int[] RUN_LIGHT = { 0xFFF4ECFF, 0xFFCDB8F2, 0xFF9A84C4 };

    private WoundRender()
    {
    }

    // Who looks out

    /**
     * @param open  how far the eye has sunk away
     * @param time  in ticks, for them to blink by
     * @param right how far to the right whoever they look at is, and {@code up} how far up, a pixel at most
     */
    static void eyes(PoseStack.Pose pose, VertexConsumer buffer, float hole, float open, float knit, float time, int right, int up)
    {
        for (int which = 0; which < SutureRules.EYES; which++)
        {
            float comes = Math.clamp((open - 0.8F) * 5 * 3 - which * 0.22F, 0, 1);
            float looks = Math.min(comes, WoundKnit.looks(which, knit)) * (1 - blink(time + which * 41));
            if (looks < 0.2F)
                continue;
            var eye = WoundKnit.eye(which, hole);
            float half = eye.wide() ? 2.5F : 1.5F;
            box(pose, buffer, eye.x() - half, eye.z() - 0.5F, eye.x() + half, eye.z() + 0.5F, THICK, LOOKS);
            if (looks > 0.6F)
                box(pose, buffer, eye.x() - half + 1, eye.z() - 1.5F, eye.x() + half - 1, eye.z() + 1.5F, THICK, LOOKS);
            float to = eye.wide() ? right : 0, over = looks > 0.6F ? 1.5F : 0.5F;
            box(pose, buffer, eye.x() + to - 0.5F, eye.z() - (eye.wide() ? over : 0.5F) - (eye.wide() ? 0 : up), eye.x() + to + 0.5F, eye.z() + (eye.wide() ? over : 0.5F) - (eye.wide() ? 0 : up),
                    THICK + 0.3F, SLIT);
        }
    }

    private static float blink(float time)
    {
        float at = (time + Mth.sin(time / BLINKS) * BLINKS * 0.3F) % BLINKS;
        return at < BLINK ? Mth.sin(Mth.PI * at / BLINK) : 0;
    }

    /** A flat box lying in the hole, seen from ahead and from its sides. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float z0, float x1, float z1, float thick, int color)
    {
        float low = DEEP, high = DEEP + thick;
        face(pose, buffer, color, 0, 1, 0, x0, high, z0, x0, high, z1, x1, high, z1, x1, high, z0);
        face(pose, buffer, color, 0, 0, 1, x0, high, z1, x0, low, z1, x1, low, z1, x1, high, z1);
        face(pose, buffer, color, 0, 0, -1, x1, high, z0, x1, low, z0, x0, low, z0, x0, high, z0);
        face(pose, buffer, color, 1, 0, 0, x1, high, z1, x1, low, z1, x1, low, z0, x1, high, z0);
        face(pose, buffer, color, -1, 0, 0, x0, high, z0, x0, low, z0, x0, low, z1, x0, high, z1);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, int color, float nx, float ny, float nz, float... at)
    {
        for (int i = 0; i < 12; i += 3)
            buffer.addVertex(pose, at[i] * LumpRender.PX, at[i + 1] * LumpRender.PX, at[i + 2] * LumpRender.PX).setColor(color)
                    .setUv((MonstranceRender.WHITE_U + at[i]) / LumpRender.SHEET, (MonstranceRender.EYE_V + at[i + 2]) / LumpRender.SHEET).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    // What knits over them

    /**
     * One filament on its way over the hole or laid across it.
     *
     * @param from where it stood, its foot, its bend and its end, three numbers each
     * @param laid where it is to lie
     */
    static void thread(PoseStack.Pose pose, VertexConsumer buffer, float[] from, float[] laid, float bent, float shut, int kind, int light)
    {
        float bends = Mth.smoothstep(bent), ends = Mth.smoothstep(Math.clamp(bent * 1.4F - 0.4F, 0, 1));
        var at = new float[9];
        for (int i = 0; i < 9; i++)
            at[i] = Mth.lerp(i < 6 ? bends : ends, from[i], laid[i]) + (i == 4 ? Mth.sin(Mth.PI * bends) * SWINGS / 2 : i == 7 ? Mth.sin(Mth.PI * ends) * SWINGS : 0);
        int tint = ARGB.linearLerp(shut, ARGB.linearLerp(bends, STANDS, KNIT), KNOT);
        int lit = LightCoordsUtil.lightCoordsWithEmission(light, Math.round(15 * bends * (1 - shut)));
        float u = MonstranceRender.THREAD_U + kind * MonstranceRender.THREAD_WIDE;
        for (int i = 0; i < 6; i += 3)
        {
            float dx = at[i + 3] - at[i], dy = at[i + 4] - at[i + 1], dz = at[i + 5] - at[i + 2], far = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            if (far < 0.01F)
                continue;
            dx /= far;
            dy /= far;
            dz /= far;
            // What of straight ahead is square to it, and what is to the right of both
            float nx = -dy * dx, ny = 1 - dy * dy, nz = -dy * dz, n = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (n < 0.01F)
            {
                nx = 1;
                ny = nz = 0;
                n = 1;
            }
            nx /= n;
            ny /= n;
            nz /= n;
            MonstranceRender.rod(pose, buffer, at[i], at[i + 1], at[i + 2], at[i + 3], at[i + 4], at[i + 5], dy * nz - dz * ny, dz * nx - dx * nz, dx * ny - dy * nx, nx, ny, nz, 0.5F, u,
                    i == 0 ? 0 : MonstranceRender.THREAD_LONG / 2F, i == 0 ? MonstranceRender.THREAD_LONG / 2F : MonstranceRender.THREAD_LONG, tint, lit, i == 3);
        }
    }

    // What it is paid with

    /** Light winding up the stem from the cut in it. */
    static void climbs(PoseStack poseStack, SubmitNodeCollector collector, GreatStem stem, float thick, float time)
    {
        float cut = BarrenGraftRender.CUT / stem.length() * GreatStemRender.RINGS;
        int front = (int) (time / CLIMBS);
        collector.submitCustomGeometry(poseStack, STEM_LIT, (pose, buffer) -> GreatStemRender.stem(pose, buffer, stem, thick * PROUD, (ring, side) ->
        {
            int behind = Math.floorMod(front - ring - side * RUNS / 4, RUNS);
            return ring < cut || behind >= RUN ? 0 : RUN_LIGHT[behind];
        }, LightCoordsUtil.FULL_BRIGHT));
    }
}
