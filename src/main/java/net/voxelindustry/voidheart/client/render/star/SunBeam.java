package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.star.StarBrush.Frame;

/**
 * A Furious Sun Mouth's beam: a solid square core of a star's plasma, torn fire running along round it in two coats, one of them quicker, strands wound about
 * them that peel off as they fly, and the splash and thrown tongues where it lands. All of it is solid whole pixels but one soft light along it, so it stands
 * out against a bright sky as well as in the dark.
 */
final class SunBeam
{
    private static final RenderType CORE   = RenderTypes.entityCutout(StarBrush.texture("sun_core"));
    private static final RenderType JACKET = RenderTypes.entityCutout(StarBrush.texture("sun_jacket"));
    private static final RenderType SPLASH = RenderTypes.entityCutout(StarBrush.texture("sun_splash"));
    private static final RenderType STRAND = RenderTypes.itemCutout(StarBrush.texture("star_plasma"));
    private static final RenderType BEAD   = RenderTypes.entityCutout(StarBrush.texture("star_plasma"));
    private static final RenderType GLOW   = VoidHeartRenderTypes.radiant(StarBrush.texture("kindling_glow"));
    private static final RenderType FLASH  = VoidHeartRenderTypes.radiant(StarBrush.texture("fang_glow"));

    private static final double PIXEL = StarBrush.PIXEL;
    /** How long the core's and coats' textures are, in blocks. */
    private static final double TILE  = 2;

    // How wide each layer is against the beam, how bright, and how far it runs in a tick
    private static final float CORE_WIDE    = 0.7F;
    private static final float CORE_SHADE   = 0.97F;
    private static final double CORE_RUNS   = 0.9;
    private static final float COAT_SHADE   = 0.72F;
    private static final double COAT_RUNS   = 0.7;
    private static final int   LOOSE_WIDER  = 4;
    private static final float LOOSE_SHADE  = 0.55F;
    private static final double LOOSE_RUNS  = 1.3;
    /** Where the loose coat starts, and through its caster's eyes, where nearer it would stick out past the hole. */
    private static final double LOOSE_FROM  = 0.75;
    private static final double LOOSE_VIEW  = 3;

    /** How much wider it leaves the hole, all but its loose coat, in pixels, up to each distance from it; and how it narrows away at the end of its reach. */
    private static final double[] NECK      = { 0.19, 0.44, 0.75 };
    private static final int[]    NECK_WIDE = { 6, 4, 2 };
    /** Through its caster's eyes it leaves a hole drawn small, and is its true width from this far on. */
    private static final double[] GROWS     = { 1.5, 3, 5, 8 };
    /** How much narrower still it leaves that hole, so that its corners stay behind it. */
    private static final double   VIEW_NECK = 0.6;
    private static final double   END       = 2;

    // Strands: how many ways round, how far apart along it, how fast they fly, how long they are and how far out they peel
    private static final int    LANES       = 4;
    private static final double APART       = 5;
    private static final double FLIES       = 1.7;
    private static final double SHORTEST    = 2.4;
    private static final double LONGER      = 2;
    private static final double WINDS       = 0.9;
    private static final double PEELS       = 0.75;
    private static final int    PIECES      = 7;
    private static final float  STRAND_HEAD = 0.82F;
    private static final float  STRAND_TAIL = 0.36F;
    private static final double NEAR        = 1.2;

    private static final int    GLOW_ALPHA  = 120;
    private static final double GLOW_OVER   = 0.5;
    private static final double GLOW_PIECE  = 4;

    // The splash
    private static final int    SPLASH_TICKS = 2;
    private static final double SPLASH_OFF   = 0.03;
    private static final float  SPLASH_EDGE  = 0.40F;
    /** How far it reaches past the beam's edge, in blocks, so that the beam before it never hides it. */
    private static final double SPLASH_OVER  = 1.0;
    private static final int    FLASH_ALPHA  = 200;
    private static final int    TONGUES      = 12;
    private static final int    BEADS        = 8;
    private static final float  BEAD_APART   = 0.45F;
    private static final float  TONGUE_LIFE  = 11;
    private static final double FALLS        = 0.018;

    private SunBeam()
    {
    }

    /**
     * What is shown of one.
     *
     * @param from   where the hole it comes from stands
     * @param points which way it runs, turned about itself so that it lies upright
     * @param cut    how far from the hole it starts, once cut
     * @param to     how far it has come
     * @param length how far it can go
     * @param face   what it lands on, or null for the end of its reach
     * @param radius half its width, in blocks
     * @param scale  how large the hole it comes from is drawn
     * @param time   ticks since it burst out
     */
    record Drawn(Vec3 from, Frame points, double cut, double to, double length, Direction face, float radius, float scale, float heat, double time)
    {
        private int wide()
        {
            return Math.max(4, Math.round(radius * 2 / StarBrush.PIXEL / 2) * 2);
        }

        /** How wide a layer is there, in whole pixels, evenly to both sides. */
        private int wide(double at, float share, int more)
        {
            double wide = wide() * share + more;
            for (int step = 0; step < NECK.length; step++)
                if (more == 0 && scale >= 1 && at < NECK[step])
                {
                    wide += NECK_WIDE[step];
                    break;
                }
            if (scale < 1)
            {
                int step = 0;
                while (step < GROWS.length && at >= GROWS[step])
                    step++;
                wide *= Mth.lerp(step / (double) GROWS.length, scale * VIEW_NECK, 1);
            }
            if (face == null && at > length - END)
                wide *= 0.3 + 0.5 * (length - at) / END;
            return Math.max(2, (int) Math.round(wide / 2) * 2);
        }

        private Vec3 along(double at)
        {
            return from.add(points.ahead().scale(at));
        }

        private boolean landed()
        {
            return face != null && to >= length && cut < length;
        }
    }

    static void submit(Drawn beam, Vec3 eye, PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (beam.to > beam.cut)
        {
            collector.submitCustomGeometry(poseStack, CORE, (pose, buffer) -> layer(pose, buffer, beam, CORE_WIDE, 0, CORE_RUNS, 0, StarColors.shade(CORE_SHADE, beam.heat)));
            collector.submitCustomGeometry(poseStack, JACKET, (pose, buffer) ->
            {
                layer(pose, buffer, beam, 1, 0, COAT_RUNS, 0, StarColors.shade(COAT_SHADE, beam.heat));
                layer(pose, buffer, beam, 1, LOOSE_WIDER, LOOSE_RUNS, 0.4, StarColors.shade(LOOSE_SHADE, beam.heat));
            });
            collector.submitCustomGeometry(poseStack, STRAND, (pose, buffer) -> strands(pose, buffer, beam, eye));
            collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) -> glow(pose, buffer, beam, eye));
        }
        if (beam.landed())
            lands(beam, eye, poseStack, collector);
    }

    /** One square tube all the way along, in steps where its width changes. */
    private static void layer(PoseStack.Pose pose, VertexConsumer buffer, Drawn beam, float share, int more, double runs, double shift, int color)
    {
        double slid = (beam.time * runs) % TILE;
        double at = more == 0 ? beam.cut : Math.max(beam.cut, beam.scale < 1 ? LOOSE_VIEW : LOOSE_FROM);
        while (at < beam.to - 1.0E-4)
        {
            double next = beam.to;
            for (double step : NECK)
                next = step > at + 1.0E-4 ? Math.min(next, step) : next;
            if (beam.scale < 1)
                for (double step : GROWS)
                    next = step > at + 1.0E-4 ? Math.min(next, step) : next;
            if (beam.face == null)
                for (double step = beam.length - END; step < beam.length; step += 0.25)
                    next = step > at + 1.0E-4 ? Math.min(next, step) : next;
            int wide = beam.wide(at + 1.0E-4, share, more);
            tube(pose, buffer, beam, at, next, wide, (at - slid) / TILE + shift, (next - slid) / TILE + shift, color);
            at = next;
        }
    }

    private static void tube(PoseStack.Pose pose, VertexConsumer buffer, Drawn beam, double from, double to, int wide, double vFrom, double vTo, int color)
    {
        double half = wide * PIXEL / 2;
        // Within the texture whatever the time
        double whole = Math.floor(vFrom);
        float v0 = (float) (vFrom - whole), v1 = (float) (vTo - whole);
        for (int side = 0; side < 4; side++)
        {
            // Round it as right turns to up, so each side is counter-clockwise from outside
            double x0 = side == 0 || side == 3 ? half : -half, y0 = side < 2 ? half : -half;
            double x1 = side < 2 ? -half : half, y1 = side == 0 || side == 3 ? half : -half;
            float u0 = side * 0.25F, u1 = u0 + wide / 32F;
            var a = beam.from.add(beam.points.at(x0, y0, from));
            var b = beam.from.add(beam.points.at(x1, y1, from));
            var c = beam.from.add(beam.points.at(x1, y1, to));
            var d = beam.from.add(beam.points.at(x0, y0, to));
            boolean outward = b.subtract(a).cross(d.subtract(a)).dot(beam.points.at(x0 + x1, y0 + y1, 0)) > 0;
            StarBrush.vertex(buffer, pose, a, u0, v0, color);
            if (outward)
                StarBrush.vertex(buffer, pose, b, u1, v0, color);
            else
                StarBrush.vertex(buffer, pose, d, u0, v1, color);
            StarBrush.vertex(buffer, pose, c, u1, v1, color);
            if (outward)
                StarBrush.vertex(buffer, pose, d, u0, v1, color);
            else
                StarBrush.vertex(buffer, pose, b, u1, v0, color);
        }
    }

    /** Strands of fire wound about it, each lifting off toward its tail. */
    private static void strands(PoseStack.Pose pose, VertexConsumer buffer, Drawn beam, Vec3 eye)
    {
        double flown = beam.time * FLIES;
        int last = Mth.floor(flown / APART);
        int first = last - Mth.ceil((beam.to + SHORTEST + LONGER) / APART);
        for (int lane = 0; lane < LANES; lane++)
        {
            for (int strand = first; strand <= last; strand++)
            {
                double head = flown - (strand + StarBrush.chance(strand, lane, 1)) * APART;
                double length = SHORTEST + LONGER * StarBrush.chance(strand, lane, 2);
                double turn = (lane + StarBrush.chance(strand, lane, 3) * 0.8) / LANES * Math.PI * 2;
                double peels = PEELS * (0.3 + 0.7 * StarBrush.chance(strand, lane, 4));
                Vec3 before = null, beforeSide = null;
                for (int joint = 0; joint <= PIECES; joint++)
                {
                    double back = joint / (double) PIECES;
                    double at = head - back * length;
                    if (at < Math.max(beam.cut, 0.5) || at > beam.to)
                    {
                        before = null;
                        continue;
                    }
                    double out = beam.wide(at, 1, 2) * PIXEL / 2 + peels * back * back;
                    double angle = turn + at * WINDS;
                    var place = beam.from.add(beam.points.at(Math.cos(angle) * out, Math.sin(angle) * out, at));
                    var toEye = eye.subtract(place);
                    var side = beam.points.ahead().cross(toEye).normalize().scale((back < 0.5 ? 2 : 1) * PIXEL / 2);
                    if (toEye.length() < NEAR)
                    {
                        before = null;
                        continue;
                    }
                    if (before != null)
                    {
                        float shade = Math.round(Mth.lerp((float) back, STRAND_HEAD, STRAND_TAIL) * 12) / 12F;
                        ribbon(pose, buffer, before, beforeSide, place, side, StarColors.shade(shade, beam.heat));
                    }
                    before = place;
                    beforeSide = side;
                }
            }
        }
    }

    /** Both sides of it, back to back, since which one the eye sees changes along it. */
    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 fromSide, Vec3 to, Vec3 toSide, int color)
    {
        var a = from.subtract(fromSide);
        var b = from.add(fromSide);
        var c = to.add(toSide);
        var d = to.subtract(toSide);
        StarBrush.vertex(buffer, pose, a, 0, 0, color);
        StarBrush.vertex(buffer, pose, b, 0.125F, 0, color);
        StarBrush.vertex(buffer, pose, c, 0.125F, 0.5F, color);
        StarBrush.vertex(buffer, pose, d, 0, 0.5F, color);
        StarBrush.vertex(buffer, pose, d, 0, 0.5F, color);
        StarBrush.vertex(buffer, pose, c, 0.125F, 0.5F, color);
        StarBrush.vertex(buffer, pose, b, 0.125F, 0, color);
        StarBrush.vertex(buffer, pose, a, 0, 0, color);
    }

    private static void glow(PoseStack.Pose pose, VertexConsumer buffer, Drawn beam, Vec3 eye)
    {
        int color = ARGB.color(GLOW_ALPHA, StarColors.shade(0.5F, beam.heat));
        double half = beam.wide() * PIXEL / 2 + GLOW_OVER;
        Vec3 before = null, beforeSide = null;
        int pieces = Math.max(1, Mth.ceil((beam.to - beam.cut) / GLOW_PIECE));
        for (int joint = 0; joint <= pieces; joint++)
        {
            double at = Mth.lerp(joint / (double) pieces, beam.cut, beam.to);
            var place = beam.along(at);
            double wide = beam.scale < 1 ? half * Mth.lerp(Math.min(1, at / GROWS[GROWS.length - 1]), beam.scale, 1) : half;
            var side = beam.points.ahead().cross(eye.subtract(place)).normalize().scale(wide);
            if (before != null)
            {
                StarBrush.vertex(buffer, pose, before.subtract(beforeSide), 0, 0, color);
                StarBrush.vertex(buffer, pose, before.add(beforeSide), 1, 0, color);
                StarBrush.vertex(buffer, pose, place.add(side), 1, 1, color);
                StarBrush.vertex(buffer, pose, place.subtract(side), 0, 1, color);
            }
            before = place;
            beforeSide = side;
        }
    }

    private static void lands(Drawn beam, Vec3 eye, PoseStack poseStack, SubmitNodeCollector collector)
    {
        var normal = Vec3.atLowerCornerOf(beam.face.getUnitVec3i());
        var at = beam.along(beam.length);
        var onFace = Frame.facing(normal);
        double half = beam.radius + SPLASH_OVER;
        int frame = Math.floorMod((int) (beam.time / SPLASH_TICKS) * 3, 4);
        collector.submitCustomGeometry(poseStack, SPLASH, (pose, buffer) ->
        {
            float u = frame / 4F;
            StarBrush.sheet(buffer, pose, at.add(normal.scale(SPLASH_OFF)), onFace, half, u, 0, u + 0.25F, 0.5F, StarColors.shade(SPLASH_EDGE, beam.heat));
            StarBrush.sheet(buffer, pose, at.add(normal.scale(SPLASH_OFF * 2)), onFace, half, u, 0.5F, u + 0.25F, 1, StarColors.shade(CORE_SHADE, beam.heat));
        });
        collector.submitCustomGeometry(poseStack, FLASH, (pose, buffer) -> StarBrush.sheet(buffer, pose, at.add(normal.scale(0.2)), Frame.facing(eye.subtract(at)), half * 1.6,
                0, 0, 1, 1, ARGB.color(FLASH_ALPHA, StarColors.shade(0.6F, beam.heat))));
        collector.submitCustomGeometry(poseStack, BEAD, (pose, buffer) ->
        {
            for (int tongue = 0; tongue < TONGUES; tongue++)
            {
                double lives = beam.time / TONGUE_LIFE + tongue / (double) TONGUES;
                int life = Mth.floor(lives);
                tongue(pose, buffer, at, onFace, (float) (lives - life) * (TONGUE_LIFE + BEADS * BEAD_APART), TONGUE_LIFE, tongue, life, beam.heat, beam.radius, half, 0);
            }
        });
    }

    /** One tongue thrown off a face and falling back to it, a string of beads after one another. It leaves it that far from the middle, {@code edge}. */
    static void tongue(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Frame face, float age, float life, int which, long seed, float heat, double edge, double strength, int thinner)
    {
        double angle = (which + StarBrush.chance(which, seed, 5)) * 2.4;
        double out = (0.05 + 0.10 * StarBrush.chance(which, seed, 6)) * strength;
        double high = (0.13 + 0.14 * StarBrush.chance(which, seed, 7)) * Math.sqrt(strength);
        for (int bead = 0; bead < BEADS; bead++)
        {
            float leapt = age - bead * BEAD_APART;
            if (leapt <= 0 || leapt >= life)
                continue;
            double over = high * leapt - FALLS * leapt * leapt;
            if (over < 0)
                continue;
            int side = bead < 1 ? 3 : bead < 4 ? 4 : bead < 6 ? 3 : 2;
            if (leapt > life * 0.7F)
                side--;
            side = Math.max(1, side - thinner);
            float shade = Math.round((0.95F - 0.05F * bead - 0.45F * leapt / life) * 12) / 12F;
            double from = -side * PIXEL / 2;
            double away = edge + out * leapt;
            StarBrush.cube(buffer, pose, at, face, Math.cos(angle) * away + from, Math.sin(angle) * away + from, over + from, side * PIXEL,
                    StarColors.shade(shade, heat), which * 3 + bead);
        }
    }
}
