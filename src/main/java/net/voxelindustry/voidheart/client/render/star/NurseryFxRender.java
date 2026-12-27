package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.star.KindlingBeam;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryGeometry;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What shows of a star over its nursery's glass, everything placed from the middle of that glass, where the pose stands: the kindling beam down to it, the
 * star's light on the ring and ribs, motes rising out of it, and the tongues of plasma it flares with.
 * <p>
 * The beam's core and winding and the tongues are cutouts at full light with one normal for all their faces, solid and writing depth, so they show as well
 * by day; the light, the motes and the glow round the beam only add to what is behind them and write no depth. Everything keeps to whole pixels of a block.
 */
final class NurseryFxRender
{
    private static final Identifier BEAM   = texture("kindling_beam");
    private static final Identifier GLOW   = texture("kindling_glow");
    private static final Identifier LIGHT  = texture("star_light");
    private static final Identifier PLASMA = texture("star_plasma");

    private static final float PIXEL = 1 / 16F;

    // The beam. The way to the seed goes on under the glass, where star_mouth.fsh draws it: its BEAM_UNDER is this one's
    private static final float NOZZLE      = NurseryLayout.HEIGHT - NurseryGeometry.SURFACE / 16F + PIXEL;
    static final float         BEAM_UNDER  = 1.5F;
    private static final float BEAM_LENGTH = NOZZLE - PIXEL + BEAM_UNDER;
    private static final int   SHEET_WIDTH = 128;
    private static final int   CORE_LEFT   = 96;
    private static final int   TILE        = 16;
    /** Pixels it runs down in a tick. */
    private static final float BEAM_PACE   = 2;
    private static final int   GLOW_WIDTH  = 14;
    private static final int   GLOW_ALPHA  = 150;

    // The light on the ring and ribs
    private static final float LIFT        = 0.004F;
    private static final int   LIGHT_ALPHA = 200;
    /** How wide the bright front of a climbing light is, fading behind it, how brightly it leads, and how high it climbs, in blocks. */
    private static final float FRONT       = 1.4F;
    private static final float FRONT_LIGHT = 0.6F;
    private static final float CLIMB       = 6.5F;

    // Motes
    private static final int   MOTES      = 11;
    /** Whole in a day, so that they don't jump as it turns over. */
    private static final float MOTE_LIFE  = 120;
    /** Lives before a mote goes through the same ones again, as the time it is drawn by starts over each day. */
    private static final int   MOTE_LIVES = 200;
    private static final float MOTE_RISE  = 3.2F;
    private static final float MOTE_REACH = 2;
    private static final int   MOTE_ALPHA = 200;

    // Tongues of plasma: how many and how long a flare throws them, the beads each is made of and how far apart they follow, and how high and wide they leap.
    // Each is long enough to stand rooted in the glass while its head already comes down, a loop rather than something thrown; it is thickest at its body and
    // darkens toward its head and as it falls
    static final float         FLARE_TICKS   = 44;
    private static final int   TONGUES       = 9;
    private static final int   BEADS         = 48;
    private static final float BEAD_APART    = 0.3F;
    private static final float TONGUE_TICKS  = 19;
    private static final float TONGUE_LOW    = 1.6F;
    private static final float TONGUE_HIGH   = 3.7F;
    private static final float TONGUE_REACH  = 1.9F;
    private static final int   BEAD_LARGEST  = 5;
    private static final int   BEAD_SMALLEST = 2;
    private static final float BODY          = 0.6F;
    /** Its shade at its head and at its tail, and how much of it goes as it falls back. */
    private static final float HEAD_SHADE    = 0.3F;
    private static final float TAIL_SHADE    = 0.74F;
    private static final float COOLS         = 0.22F;
    private static final float SHADE_STEPS   = 16;

    private NurseryFxRender()
    {
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/star/" + name + ".png");
    }

    // The beam

    /** How far a place on the beam's way to the seed lies past the glass, as a share of what of it is under the glass. */
    static float under(float share)
    {
        return Mth.clamp((share * BEAM_LENGTH - (BEAM_LENGTH - BEAM_UNDER)) / BEAM_UNDER, 0, 1);
    }

    static void beam(PoseStack poseStack, SubmitNodeCollector collector, KindlingBeam beam, float kindled, double time, float eyeX, float eyeZ)
    {
        int core = KindlingBeam.width(kindled);
        float top = beam.from() * BEAM_LENGTH / PIXEL;
        float bottom = Math.min(beam.to() * BEAM_LENGTH, BEAM_LENGTH - BEAM_UNDER) / PIXEL;
        if (top >= bottom)
            return;
        float scroll = (float) (time % TILE) * BEAM_PACE;
        int wound = core + 4;
        int left = wound == 6 ? 0 : wound == 8 ? 24 : 56;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(BEAM), (pose, buffer) ->
        {
            // Cut where its texture closes, each piece within one tile
            for (float at = top; at < bottom - 1.0E-3F; )
            {
                float row = Mth.positiveModulo(at - scroll, TILE);
                float end = Math.min(bottom, at + TILE - row);
                if (end - at < 1.0E-3F)
                    end = Math.min(bottom, at + 1.0E-2F);
                float lastRow = Math.min(TILE, row + end - at);
                for (int side = 0; side < 4; side++)
                {
                    column(buffer, pose, side, core, at, end, CORE_LEFT + side * 4 % 8, core, row, lastRow);
                    column(buffer, pose, side, wound, at, end, left + side * wound, wound, row, lastRow);
                }
                at = end;
            }
        });

        // Its glow, a sheet turned to the eye
        float away = Math.max(1.0E-3F, Mth.sqrt(eyeX * eyeX + eyeZ * eyeZ));
        float half = (GLOW_WIDTH + core) / 2F * PIXEL;
        float x = -eyeZ / away * half, z = eyeX / away * half;
        float high = NOZZLE - top * PIXEL, low = NOZZLE - bottom * PIXEL;
        int color = ARGB.color(GLOW_ALPHA, StarColors.AMBER);
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(GLOW), (pose, buffer) ->
        {
            vertex(buffer, pose, -x, low, -z, 0, 1, color);
            vertex(buffer, pose, x, low, z, 1, 1, color);
            vertex(buffer, pose, x, high, z, 1, 0, color);
            vertex(buffer, pose, -x, high, -z, 0, 0, color);
        });
    }

    /** One side of an upright column, from one depth under the nozzle to another in pixels. Sides follow one another round it as the sheet does. */
    private static void column(VertexConsumer buffer, PoseStack.Pose pose, int side, int width, float from, float to, int left, int wide, float row, float lastRow)
    {
        float half = width / 2F * PIXEL;
        float x0 = side == 0 || side == 3 ? -half : half, z0 = side < 2 ? -half : half;
        float x1 = side < 2 ? half : -half, z1 = side == 1 || side == 2 ? half : -half;
        float y0 = NOZZLE - from * PIXEL, y1 = NOZZLE - to * PIXEL;
        float u0 = left / (float) SHEET_WIDTH, u1 = (left + wide) / (float) SHEET_WIDTH;
        vertex(buffer, pose, x1, y1, z1, u1, lastRow / TILE, -1);
        vertex(buffer, pose, x0, y1, z0, u0, lastRow / TILE, -1);
        vertex(buffer, pose, x0, y0, z0, u0, row / TILE, -1);
        vertex(buffer, pose, x1, y0, z1, u1, row / TILE, -1);
    }

    // The light

    /**
     * @param strength how brightly it lights the stone
     * @param climb    how far up it has climbed, 0 to 1, whole for a light that is simply there
     */
    static void light(PoseStack poseStack, SubmitNodeCollector collector, int color, float strength, float climb)
    {
        if (strength <= 0.01F || climb <= 0)
            return;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(LIGHT), (pose, buffer) ->
        {
            for (var strip : NurseryLight.all())
            {
                float level = strip.level() * strength;
                if (climb < 1)
                {
                    float behind = climb * CLIMB - strip.height();
                    if (behind <= 0)
                        continue;
                    if (behind < FRONT)
                        level = Math.max(level, FRONT_LIGHT * (1 - behind / FRONT));
                }
                int shown = ARGB.color(Mth.clamp(Math.round(level * LIGHT_ALPHA), 0, 255), color);
                var face = strip.face();
                var at = strip.corners();
                for (int corner = 0; corner < 4; corner++)
                {
                    float x = at[corner * 3], y = at[corner * 3 + 1], z = at[corner * 3 + 2];
                    float u = face.getStepX() != 0 ? z : x, v = face.getStepY() != 0 ? z : y;
                    // Within one tile, from the strip's own corner
                    float u0 = face.getStepX() != 0 ? Math.min(at[2], at[8]) : Math.min(at[0], at[6]);
                    float v0 = face.getStepY() != 0 ? Math.min(at[2], at[8]) : Math.min(at[1], at[7]);
                    vertex(buffer, pose, x + face.getStepX() * LIFT, y + face.getStepY() * LIFT, z + face.getStepZ() * LIFT, u - u0, v - v0, shown);
                }
            }
        });
    }

    // Motes

    static void motes(PoseStack poseStack, SubmitNodeCollector collector, int color, float strength, double time, float eyeX, float eyeZ)
    {
        if (strength <= 0.05F)
            return;
        float away = Math.max(1.0E-3F, Mth.sqrt(eyeX * eyeX + eyeZ * eyeZ));
        float x = -eyeZ / away * PIXEL / 2, z = eyeX / away * PIXEL / 2;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.radiant(LIGHT), (pose, buffer) ->
        {
            for (int mote = 0; mote < MOTES; mote++)
            {
                double lives = time / MOTE_LIFE + mote / (double) MOTES;
                long life = (long) lives;
                float age = (float) (lives - life);
                life %= MOTE_LIVES;
                float angle = chance(mote, life, 1) * Mth.TWO_PI;
                float out = Mth.sqrt(chance(mote, life, 2)) * MOTE_REACH;
                float sway = Mth.sin(age * 9 + mote) * 0.08F;
                float at = Mth.cos(angle) * out + sway, over = Mth.sin(angle) * out - sway;
                float y = age * MOTE_RISE * (0.6F + 0.4F * chance(mote, life, 3));
                // In flat steps, up as it leaves the glass and down as it goes out
                float shown = Mth.ceil(Math.min(1, Math.min(age * 8, (1 - age) * 2)) * 4) / 4F * strength;
                int head = ARGB.color(Math.round(shown * MOTE_ALPHA), color);
                int tail = ARGB.color(Math.round(shown * MOTE_ALPHA * 0.3F), color);
                sheet(buffer, pose, at, over, x, z, y, y + 2 * PIXEL, head);
                sheet(buffer, pose, at, over, x, z, Math.max(0, y - 4 * PIXEL), y, tail);
            }
        });
    }

    private static void sheet(VertexConsumer buffer, PoseStack.Pose pose, float at, float over, float x, float z, float low, float high, int color)
    {
        vertex(buffer, pose, at - x, low, over - z, 0, PIXEL, color);
        vertex(buffer, pose, at + x, low, over + z, PIXEL, PIXEL, color);
        vertex(buffer, pose, at + x, high, over + z, PIXEL, 0, color);
        vertex(buffer, pose, at - x, high, over - z, 0, 0, color);
    }

    // The flare

    /** Tongues leaping out of the glass and falling back into it, each a string of beads after one another along its leap. */
    static void flare(PoseStack poseStack, SubmitNodeCollector collector, float heat, float age, int seed)
    {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(PLASMA), (pose, buffer) ->
        {
            for (int tongue = 0; tongue < TONGUES; tongue++)
            {
                float starts = chance(tongue, seed, 1) * (FLARE_TICKS - TONGUE_TICKS - BEADS * BEAD_APART);
                float angle = (tongue + chance(tongue, seed, 2) * 0.7F) / TONGUES * Mth.TWO_PI;
                float high = Mth.lerp(chance(tongue, seed, 3), TONGUE_LOW, TONGUE_HIGH);
                float from = 0.2F + 0.5F * chance(tongue, seed, 4);
                float reach = (0.5F + 0.5F * chance(tongue, seed, 5)) * TONGUE_REACH;
                for (int bead = 0; bead < BEADS; bead++)
                {
                    float leap = (age - starts - bead * BEAD_APART) / TONGUE_TICKS;
                    if (leap <= 0 || leap >= 1)
                        continue;
                    float along = bead / (BEADS - 1F);
                    float out = Mth.lerp(leap, from, reach);
                    float curl = angle + Mth.sin(leap * 3 + tongue) * 0.25F;
                    float thick = along < BODY ? along / BODY : (1 - along) / (1 - BODY);
                    int size = Math.round(Mth.lerp(Mth.sqrt(thick), BEAD_SMALLEST, BEAD_LARGEST));
                    float shade = Mth.lerp(along, HEAD_SHADE, TAIL_SHADE) - COOLS * leap;
                    int color = StarColors.shade(Math.round(shade * SHADE_STEPS) / SHADE_STEPS, heat);
                    float y = 4 * leap * (1 - leap) * high;
                    cube(buffer, pose, Mth.cos(curl) * out, y, Mth.sin(curl) * out, size, color, tongue * 3 + bead);
                }
            }
        });
    }

    /** Each face counter-clockwise seen from outside: seen from behind, the entity shader turns its normal and it goes dull. */
    private static final int[][] CUBE = { { 1, 0, 2, 3 }, { 4, 5, 7, 6 }, { 0, 4, 6, 2 }, { 5, 1, 3, 7 }, { 3, 2, 6, 7 }, { 5, 4, 0, 1 } };

    private static void cube(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, int size, int color, int turn)
    {
        float half = size * PIXEL / 2;
        float left = turn * 5 % (TILE - size) / (float) TILE, top = turn * 7 % (TILE - size) / (float) TILE;
        float wide = size / (float) TILE;
        for (var face : CUBE)
        {
            for (int corner = 0; corner < 4; corner++)
            {
                int at = face[corner];
                vertex(buffer, pose, x + ((at & 1) == 0 ? -half : half), y + ((at & 2) == 0 ? -half : half), z + ((at & 4) == 0 ? -half : half),
                        left + (corner == 1 || corner == 2 ? wide : 0), top + (corner >= 2 ? wide : 0), color);
            }
        }
    }

    // Shared

    private static float chance(int which, long seed, int salt)
    {
        long mixed = (which * 0x9E3779B97F4A7C15L ^ seed * 0xC2B2AE3D27D4EB4FL) + salt * 0x165667B19E3779F9L;
        mixed = (mixed ^ mixed >>> 31) * 0xBF58476D1CE4E5B9L;
        return (mixed >>> 40) / (float) (1 << 24);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
