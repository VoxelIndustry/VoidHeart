package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals;
import net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.Fire;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A rehearsal's runes firing, on a loop, in the Foresight film's language: the rune's glyph flares on its face as it wakes, a Still rune's ring closes while
 * it gathers, then its form goes out, a bolt's glyph flying in its halo, a beam's line of glyphs, a chain's hops, a touch's seal, a ring of glyphs opening for a
 * burst, closing for a gullet, holding for a ward, and a message running along a link of the complex to the rune it wakes.
 * <p>
 * Render types: lines, rings, trails and sparks are GLOW_THROUGH ribbons, additive and seen through walls as the rehearsal's rings are; glyphs are the particle
 * atlas's own through entityTranslucentEmissive, as RuneBoltRender draws them. A few runes each show at most a ring of ribbons and a few dozen glyphs.
 */
final class RehearsalFiring
{
    private static final RenderType GLYPHS      = RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_PARTICLES);
    private static final Identifier HALO        = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "rune_halo");
    private static final int        FULL_BRIGHT = 15728880;

    private static final int    SEGMENTS      = 56;
    private static final float  LINE_HALF     = 0.035F;
    private static final float  RING_HALF     = 0.03F;
    private static final float  SPARK_HALF    = 0.05F;
    private static final double SPARK_LENGTH  = 0.5;
    private static final double TRAIL_LENGTH  = 1.4;
    private static final int    LINE_ALPHA    = 220;
    private static final int    TRAIL_ALPHA   = 120;
    // As RuneBoltRender's and the film's
    private static final float  BOLT_HALF     = 0.2F;
    private static final float  HALO_HALF     = BOLT_HALF * 2.6F;
    private static final int    HALO_ALPHA    = 0x90;
    private static final float  GLYPH_WHITE   = 0.3F;
    private static final float  TURN_DEGREES  = 9;
    private static final float  SMALL_HALF    = 0.12F;
    private static final double GLYPH_STEP    = 0.6;
    private static final int    MOST_GLYPHS   = 32;
    private static final float  SEAL_HALF     = 0.35F;
    private static final double SEAL_LIFT     = 0.03;
    private static final double RING_LIFT     = 0.06;
    private static final int    WAKE_TICKS    = 8;
    private static final float  STILL_WIDEST  = 0.9F;
    private static final double CHAIN_SWAY    = 0.7;
    private static final int    FLASH_TICKS   = 10;

    private RehearsalFiring()
    {
    }

    /** The tick into the loop at which each reached block is struck by the form going there. */
    static float struck(Fire fire, BlockPos pos)
    {
        double distance = fire.from().distanceTo(Vec3.atCenterOf(pos));
        float acts = fire.delay() + fire.waits();
        return switch (fire.shape().delivery())
        {
            case BOLT -> acts + (float) Math.ceil(distance / RuneRehearsals.BOLT_SPEED);
            case BEAM -> acts + RuneRehearsals.BEAM_GROW * (float) Math.min(1, distance / Math.max(0.1, fire.reach()));
            default -> fire.landsAt();
        };
    }

    /** How bright a reached block flashes at this tick, from 1 as its form strikes it down to 0. */
    static float flash(List<Fire> fires, BlockPos pos, float tick)
    {
        float brightest = 0;
        for (var fire : fires)
        {
            if (!fire.reached().contains(pos))
                continue;
            float since = tick - struck(fire, pos);
            if (since >= 0 && since < FLASH_TICKS)
                brightest = Math.max(brightest, 1 - since / FLASH_TICKS);
        }
        return brightest;
    }

    static void submit(PoseStack poseStack, SubmitNodeCollector collector, List<Fire> fires, float tick, Vec3 camera, Quaternionf orientation)
    {
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW_THROUGH, (pose, buffer) ->
        {
            for (var fire : fires)
                lines(pose, buffer, fire, tick, camera);
        });

        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var glyphs = new TextureAtlasSprite[RuneScript.CHARACTERS];
        for (int character = 0; character < glyphs.length; character++)
            glyphs[character] = atlas.getSprite(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "glyph" + (character + 1)));
        var halo = atlas.getSprite(HALO);
        var right = orientation.transform(new Vector3f(1, 0, 0));
        var up = orientation.transform(new Vector3f(0, 1, 0));
        collector.submitCustomGeometry(poseStack, GLYPHS, (pose, buffer) ->
        {
            for (var fire : fires)
                glyphs(pose, buffer, fire, tick, camera, glyphs, halo, right, up);
        });
    }

    // Ribbons

    private static void lines(PoseStack.Pose pose, VertexConsumer buffer, Fire fire, float tick, Vec3 camera)
    {
        int rgb = fire.rgb();
        // The message running along the link from the rune that wakes it
        if (fire.fedFrom().isPresent() && fire.feed() > 0)
        {
            float into = tick - (fire.delay() - fire.feed());
            if (into >= 0 && into < fire.feed())
            {
                var source = fire.fedFrom().get();
                var heading = fire.from().subtract(source);
                var at = source.add(heading.scale(into / fire.feed()));
                var tail = at.subtract(heading.normalize().scale(Math.min(SPARK_LENGTH, heading.length() * into / fire.feed())));
                RelayLinkPreviewRender.ribbon(pose, buffer, tail, at, camera, SPARK_HALF, ARGB.color(255, ARGB.srgbLerp(GLYPH_WHITE, 0xFF000000 | rgb, -1)));
            }
        }

        // A Still rune's ring closes on it while it gathers
        float gathering = tick - fire.delay();
        if (fire.waits() > 0 && gathering >= 0 && gathering < fire.waits())
            ring(pose, buffer, fire.from(), facePlane(fire.dir()), STILL_WIDEST * (1 - gathering / fire.waits()) + 0.1F, camera, ARGB.color(LINE_ALPHA, rgb), false);

        float acts = tick - fire.delay() - fire.waits();
        if (acts < 0 || acts >= RuneRehearsals.lasts(fire.shape(), fire.reach()))
            return;
        switch (fire.shape().delivery())
        {
            case BOLT ->
            {
                double flown = Math.min(fire.reach(), acts * RuneRehearsals.BOLT_SPEED);
                if (acts <= RuneRehearsals.lands(fire.shape(), fire.reach()))
                    RelayLinkPreviewRender.ribbon(pose, buffer, along(fire, Math.max(0, flown - TRAIL_LENGTH)), along(fire, flown), camera, LINE_HALF,
                            ARGB.color(TRAIL_ALPHA, rgb));
            }
            case BEAM ->
            {
                double length = fire.reach() * Math.min(1, acts / RuneRehearsals.BEAM_GROW);
                RelayLinkPreviewRender.ribbon(pose, buffer, fire.from(), along(fire, length), camera, LINE_HALF, ARGB.color((int) (LINE_ALPHA * lineFade(acts)), rgb));
            }
            case CHAIN ->
            {
                var points = hops(fire);
                for (int hop = 0; hop < points.size() - 1; hop++)
                {
                    float lit = acts - hop * RuneRehearsals.CHAIN_STEP;
                    if (lit < 0)
                        break;
                    float fade = Math.max(0, 1 - lit / (RuneRehearsals.CHAIN_STEP + RuneRehearsals.BEAM_HOLD));
                    RelayLinkPreviewRender.ribbon(pose, buffer, points.get(hop), points.get(hop + 1), camera, LINE_HALF, ARGB.color((int) (LINE_ALPHA * fade), rgb));
                }
            }
            case BURST, GULLET, WARD -> ring(pose, buffer, centre(fire), null, ringRadius(fire, acts), camera, ARGB.color((int) (LINE_ALPHA * ringFade(fire, acts)), rgb),
                    fire.shape().delivery() == FormDelivery.WARD);
            default ->
            {
            }
        }
    }

    /** A beam grows, holds and fades. */
    private static float lineFade(float acts)
    {
        float held = acts - RuneRehearsals.BEAM_GROW - RuneRehearsals.BEAM_HOLD;
        return held <= 0 ? 1 : Math.max(0, 1 - held / RuneRehearsals.FADE_TICKS);
    }

    /** A burst opens and fades as it opens out, a gullet opens then closes on its middle, a ward opens and holds. */
    private static float ringRadius(Fire fire, float acts)
    {
        float opening = Math.min(1, acts / RuneRehearsals.RING_OPEN);
        float open = 1 - (1 - opening) * (1 - opening);
        if (fire.shape().delivery() == FormDelivery.GULLET && acts > RuneRehearsals.RING_OPEN)
            open = Math.max(0, 1 - (acts - RuneRehearsals.RING_OPEN) / RuneRehearsals.RING_OPEN);
        return fire.reach() * open;
    }

    private static float ringFade(Fire fire, float acts)
    {
        float left = RuneRehearsals.lasts(fire.shape(), fire.reach()) - acts;
        return Math.min(1, left / RuneRehearsals.FADE_TICKS);
    }

    /**
     * A ring of ribbons around a point, flat on the ground, or in the plane given as its two axes. A ward's glows in dashes that turn, as its glyphs light and
     * go out round its edge.
     */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, Vec3 centre, Vec3[] plane, float radius, Vec3 camera, int color, boolean dashed)
    {
        if (radius < 0.05F)
            return;
        var lifted = plane == null ? centre.add(0, RING_LIFT, 0) : centre;
        for (int segment = 0; segment < SEGMENTS; segment++)
        {
            if (dashed && (segment & 1) == 1)
                continue;
            RelayLinkPreviewRender.ribbon(pose, buffer, around(lifted, plane, radius, segment), around(lifted, plane, radius, segment + 1), camera, RING_HALF, color);
        }
    }

    private static Vec3 around(Vec3 centre, Vec3[] plane, float radius, int segment)
    {
        double angle = segment * Math.PI * 2 / SEGMENTS;
        if (plane == null)
            return centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
        return centre.add(plane[0].scale(Math.cos(angle) * radius)).add(plane[1].scale(Math.sin(angle) * radius));
    }

    /** Two axes lying in the face that looks along this normal. */
    private static Vec3[] facePlane(Vec3 normal)
    {
        var across = Math.abs(normal.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0).cross(normal).normalize();
        return new Vec3[] { across, normal.cross(across).normalize() };
    }

    private static Vec3 along(Fire fire, double distance)
    {
        return fire.from().add(fire.dir().scale(distance));
    }

    /** Where a burst, a gullet or a ward opens: just in front of the rune, as its rings show. */
    private static Vec3 centre(Fire fire)
    {
        return fire.from().add(fire.dir().scale(0.45));
    }

    /** A chain's hops out to its reach, swaying from side to side across its way. */
    private static List<Vec3> hops(Fire fire)
    {
        var side = Math.abs(fire.dir().y) > 0.9 ? new Vec3(1, 0, 0) : fire.dir().cross(new Vec3(0, 1, 0)).normalize();
        var points = new ArrayList<Vec3>();
        points.add(fire.from());
        for (int hop = 1; hop <= RuneRehearsals.CHAIN_HOPS; hop++)
        {
            double sway = hop == RuneRehearsals.CHAIN_HOPS ? 0 : (hop % 2 == 1 ? CHAIN_SWAY : -CHAIN_SWAY);
            points.add(along(fire, fire.reach() * hop / RuneRehearsals.CHAIN_HOPS).add(side.scale(sway)));
        }
        return points;
    }

    // Glyphs

    private static void glyphs(PoseStack.Pose pose, VertexConsumer buffer, Fire fire, float tick, Vec3 camera, TextureAtlasSprite[] glyphs, TextureAtlasSprite halo,
                               Vector3f right, Vector3f up)
    {
        var own = glyphs[Math.floorMod(fire.glyph(), glyphs.length)];
        int rgb = fire.rgb();
        var plane = facePlane(fire.dir());
        // The pipeline shades each face by its normal, so every glyph is lit as one lying face up, whichever way it faces
        var normal = new Vector3f(0, 1, 0);

        // The rune's glyph flares on its face as it wakes
        float woken = tick - fire.delay();
        if (woken >= 0 && woken < WAKE_TICKS)
        {
            float flare = 1 - woken / WAKE_TICKS;
            quad(pose, buffer, own, fire.from().add(fire.dir().scale(SEAL_LIFT)), plane[0].toVector3f(), plane[1].toVector3f(), normal, camera,
                    SEAL_HALF * (1 + 0.5F * (1 - flare)), 0, ARGB.color((int) (255 * flare), lit(rgb)));
        }

        float acts = tick - fire.delay() - fire.waits();
        if (acts < 0 || acts >= RuneRehearsals.lasts(fire.shape(), fire.reach()))
            return;
        switch (fire.shape().delivery())
        {
            case BOLT ->
            {
                if (acts > RuneRehearsals.lands(fire.shape(), fire.reach()))
                    return;
                var at = along(fire, Math.min(fire.reach(), acts * RuneRehearsals.BOLT_SPEED));
                float turn = (float) Math.toRadians(acts * TURN_DEGREES);
                quad(pose, buffer, halo, at, right, up, new Vector3f(0, 1, 0), camera, HALO_HALF, turn, ARGB.color(HALO_ALPHA, rgb));
                quad(pose, buffer, own, at, right, up, new Vector3f(0, 1, 0), camera, BOLT_HALF, turn, lit(rgb));
            }
            case BEAM ->
            {
                double length = fire.reach() * Math.min(1, acts / RuneRehearsals.BEAM_GROW);
                int color = ARGB.color((int) (255 * lineFade(acts)), rgb);
                int count = Math.min(MOST_GLYPHS, (int) (length / GLYPH_STEP));
                for (int step = 1; step <= count; step++)
                    quad(pose, buffer, glyphs[character(fire, step, glyphs.length)], along(fire, step * GLYPH_STEP), right, up, new Vector3f(0, 1, 0), camera,
                            SMALL_HALF, 0, color);
            }
            case TOUCH ->
            {
                float fade = 1 - acts / RuneRehearsals.TOUCH_TICKS;
                quad(pose, buffer, own, fire.from().add(fire.dir().scale(SEAL_LIFT * 2)), plane[0].toVector3f(), plane[1].toVector3f(), normal, camera,
                        SEAL_HALF * 1.6F, 0, ARGB.color((int) (255 * fade), lit(rgb)));
            }
            case BURST, GULLET, WARD ->
            {
                float radius = ringRadius(fire, acts);
                int count = Math.min(MOST_GLYPHS, Math.max(8, (int) Math.round(radius * 2 * Math.PI / GLYPH_STEP)));
                int color = ARGB.color((int) (255 * ringFade(fire, acts)), rgb);
                var centre = centre(fire).add(0, RING_LIFT, 0);
                var flatRight = new Vector3f(1, 0, 0);
                var flatUp = new Vector3f(0, 0, -1);
                for (int index = 0; index < count && radius > 0.1F; index++)
                {
                    double angle = index * Math.PI * 2 / count;
                    quad(pose, buffer, glyphs[character(fire, index, glyphs.length)], centre.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), flatRight,
                            flatUp, new Vector3f(0, 1, 0), camera, SMALL_HALF * 1.5F, 0, color);
                }
            }
            default ->
            {
            }
        }
    }

    private static int lit(int rgb)
    {
        return ARGB.srgbLerp(GLYPH_WHITE, 0xFF000000 | rgb, 0xFFFFFFFF);
    }

    /** A glyph of the script for each place along a line or round a ring, the same each loop. */
    private static int character(Fire fire, int index, int characters)
    {
        return Math.floorMod(fire.glyph() * 31 + fire.node() * 17 + index * 7, characters);
    }

    /** A square of the sprite centred on a point, its sides along the two axes, turned within them, made camera relative in double. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, Vec3 at, Vector3f right, Vector3f up, Vector3f normal,
                             Vec3 camera, float half, float turn, int color)
    {
        float cos = (float) Math.cos(turn) * half;
        float sin = (float) Math.sin(turn) * half;
        var across = new Vector3f(right).mul(cos).add(new Vector3f(up).mul(sin));
        var along = new Vector3f(up).mul(cos).sub(new Vector3f(right).mul(sin));
        float x = (float) (at.x - camera.x);
        float y = (float) (at.y - camera.y);
        float z = (float) (at.z - camera.z);
        corner(pose, buffer, x, y, z, across, along, -1, -1, sprite.getU0(), sprite.getV1(), color, normal);
        corner(pose, buffer, x, y, z, across, along, 1, -1, sprite.getU1(), sprite.getV1(), color, normal);
        corner(pose, buffer, x, y, z, across, along, 1, 1, sprite.getU1(), sprite.getV0(), color, normal);
        corner(pose, buffer, x, y, z, across, along, -1, 1, sprite.getU0(), sprite.getV0(), color, normal);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, Vector3f across, Vector3f along, int dx, int dy, float u, float v,
                               int color, Vector3f normal)
    {
        buffer.addVertex(pose, x + across.x * dx + along.x * dy, y + across.y * dx + along.y * dy, z + across.z * dx + along.z * dy)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }
}
