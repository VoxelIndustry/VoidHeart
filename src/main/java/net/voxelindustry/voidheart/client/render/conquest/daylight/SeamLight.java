package net.voxelindustry.voidheart.client.render.conquest.daylight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.GlowDraw;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws a {@link Seam} as far as it is lit: full-bright pixels a hair over what they are on, in a morning's own colours, let through here and shut out there as
 * by stones that don't quite meet, with a faint glow where it is open. Nothing of it writes depth and no two quads share a place. At most some seven hundred
 * quads, a handful a run from afar.
 */
public final class SeamLight
{
    /** From where stone all but shuts it to where it stands widest. */
    private static final int[] SHADES      = { 0x4A3D2C, 0x8C7654, 0xD9BE86, 0xF3EAD2, 0xF4FBFF };
    /** How many pixels from a wide place to a narrow one, and how much each pixel differs from those by it. */
    private static final int   OPENS_OVER  = 6;
    private static final float DIFFERS     = 0.3F;
    private static final int   GLOWS       = 0xFFE0AC;
    private static final float GLOW_ALPHA  = 0.24F, GLOW_REACH = 2.5F, SPILLS = 4;
    private static final int   GLOW_EVERY  = 3;
    /** How long a swell of light is, how fast it runs, in pixels and ticks, and how much it adds. */
    private static final float SWELL       = 38, RUNS = 0.16F, SWELLS = 0.12F;
    /** How long it takes to run on to where what was just set takes it. */
    private static final float EASES       = 24;
    /** From how far, in blocks, a run is one quad. */
    private static final float WHOLE_RUNS  = 28;
    private static final int   WARM_END    = 2;

    private static final Map<Object, Growth> GROWTHS = new WeakHashMap<>();

    private static final class Growth
    {
        private float from;
        private int   to;
        private double since;

        private float at(double now)
        {
            return Mth.lerp(Mth.smoothstep((float) Math.clamp((now - since) / EASES, 0, 1)), from, to);
        }
    }

    private SeamLight()
    {
    }

    /** How much Firstlight a thing looks to hold, which runs on to what it does hold. */
    public static float shown(Object thing, int held, double now)
    {
        var growth = GROWTHS.get(thing);
        if (growth == null)
        {
            growth = new Growth();
            growth.from = growth.to = held;
            GROWTHS.put(thing, growth);
        }
        if (growth.to != held)
        {
            growth.from = growth.at(now);
            growth.to = held;
            growth.since = now;
        }
        return growth.at(now);
    }

    /** @param place of the seam's blocks in what is being drawn, and {@code away} how far that is from the eye */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Seam seam, Matrix4fc place, Betterment betterment, float held, float time, double away)
    {
        float lit = seam.lit(betterment, held);
        if (lit <= 0)
            return;
        var at = new Matrix4f(place).scale(1 / 16F);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (var run : seam.runs())
                lay(pose, buffer, at, run, lit, seam.length(), time, away > WHOLE_RUNS);
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var run : seam.runs())
            {
                float end = Math.min(run.pixels(), lit - run.first());
                for (float from = 0; from < end; from += GLOW_EVERY)
                    glow(pose, buffer, at, run, from, Math.min(end, from + GLOW_EVERY));
            }
        });
    }

    private static void glow(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f at, Seam.Run run, float from, float to)
    {
        int bright = glow(run.first() + from), brightOn = glow(run.first() + to), gone = ARGB.color(0, GLOWS);
        if (run.spill())
        {
            strip(pose, buffer, at, run, from, to, 0, SPILLS, bright, brightOn, gone);
            return;
        }
        strip(pose, buffer, at, run, from, to, 1, 1 + GLOW_REACH, bright, brightOn, gone);
        strip(pose, buffer, at, run, from, to, 0, -GLOW_REACH, bright, brightOn, gone);
    }

    private static int glow(float pixel)
    {
        return ARGB.color(GLOW_ALPHA * open(pixel), GLOWS);
    }

    private static void lay(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f at, Seam.Run run, float lit, int length, float time, boolean whole)
    {
        float end = Math.min(run.pixels(), lit - run.first());
        if (end <= 0 || run.spill())
            return;
        if (whole)
        {
            int colour = ARGB.opaque(SHADES[2]);
            strip(pose, buffer, at, run, 0, end, 0, 1, colour, colour, colour);
            return;
        }
        for (int pixel = 0; pixel < end; pixel++)
        {
            int index = run.first() + pixel;
            int colour = ARGB.opaque(SHADES[lit < length && index >= lit - WARM_END ? 2 : shade(index, time)]);
            strip(pose, buffer, at, run, pixel, pixel + 1, 0, 1, colour, colour, colour);
        }
    }

    /** How wide it stands at a pixel, from 0 to 1, the same always. */
    private static float open(float pixel)
    {
        float place = pixel / OPENS_OVER;
        int before = Mth.floor(place);
        return Mth.lerp(Mth.smoothstep(place - before), noise(before, -1), noise(before + 1, -1));
    }

    /** As wide as it stands there, a shade up where a swell passes. */
    static int shade(int pixel, float time)
    {
        float swell = Mth.sin((pixel - time * RUNS) * Mth.TWO_PI / SWELL);
        float light = open(pixel + 0.5F) + (noise(pixel, -2) - 0.5F) * DIFFERS + swell * SWELLS;
        return Math.clamp(Mth.floor((light * 1.1F + 0.05F) * SHADES.length), 0, SHADES.length - 1);
    }

    private static float noise(int pixel, int turn)
    {
        int mixed = Mth.murmurHash3Mixer(pixel * 0x9E3779B9 + turn * 0x85EBCA6B);
        return (mixed >>> 8) / (float) (1 << 24);
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f at, Seam.Run run, float from, float to, float near, float far, int fromColour, int toColour, int farColour)
    {
        GlowDraw.vertex(buffer, pose, corner(at, run, from, near), fromColour);
        GlowDraw.vertex(buffer, pose, corner(at, run, to, near), toColour);
        GlowDraw.vertex(buffer, pose, corner(at, run, to, far), farColour);
        GlowDraw.vertex(buffer, pose, corner(at, run, from, far), farColour);
    }

    private static Vector3f corner(Matrix4f at, Seam.Run run, float along, float across)
    {
        return at.transformPosition(new Vector3f(run.from()).fma(along, run.along()).fma(across, run.across()));
    }
}
