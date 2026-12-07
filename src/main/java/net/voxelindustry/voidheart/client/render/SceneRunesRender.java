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
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneView;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * Runes at work in a scene, drawn in the glyphs of the script as the world draws them: a bolt's glyph in its halo, small glyphs lit along a beam, flat glyphs
 * round a burst or a ward, the element's glyph on what it reaches; and what they leave on the creatures they reach, rings and crowns and drips of the script.
 * <p>
 * Render types: the glyphs are the particle atlas's own, through entityTranslucentEmissive as RuneBoltRender draws them, so the stage's light leaves them
 * alone and blocks in front hide them. A bolt's trail and a field's floor are flat color, GLOW and MARKER. Every glyph's character, and when it flickers, is
 * rolled from its place and the scene's time, so a held scene stays still. A busy rune shows a few hundred glyphs, four vertices each.
 */
final class SceneRunesRender
{
    private static final RenderType GLYPHS = RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_PARTICLES);
    private static final Identifier HALO   = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "rune_halo");
    private static final int        FULL_BRIGHT = 15728880;
    // The pipeline shades each face by its normal, so a glyph turned to the viewer is lit as one lying face up, as RuneBoltRender's is
    private static final Vector3f   LIT = new Vector3f(0, 1, 0);

    // The shorter side of the stage, in the units the least size is given in, as the scene's particles count it
    private static final float SPAN_UNITS = 170;
    private static final float LEAST_SIZE = 1.2F;

    // As RuneBoltRender
    private static final float BOLT_HALF   = 0.2F;
    private static final float HALO_HALF   = BOLT_HALF * 2.6F;
    private static final int   HALO_ALPHA  = 0x90;
    private static final float GLYPH_WHITE = 0.3F;
    private static final float TURN_DEGREES = 9;
    private static final float TRAIL_BLOCKS = 1.4F;
    private static final float TRAIL_WIDTH  = 2.4F;
    private static final int   TRAIL_ALPHA  = 110;

    // As RuneCasting's lines, rings and marks
    private static final float LINE_HALF  = 0.12F;
    private static final double LINE_STEP = 0.6;
    private static final float RING_HALF  = LINE_HALF * 1.5F;
    private static final float MARK_HALF  = 0.35F;
    private static final float MARK_RISE  = 0.2F;
    private static final float LIFT       = 0.05F;

    // As RuneWard's: glyphs burn 16 ticks round the edge, a hole's run in to its middle over 20
    private static final float WARD_GLYPH_TICKS = 16;
    private static final float HOLE_RUN_TICKS   = 20;
    private static final float WARD_HEART_HALF  = 0.5F;
    private static final int   FIELD_FILL       = 30;
    private static final int   HOLE_FILL        = 90;

    private static final float LOOK_HALF     = 0.11F;
    private static final int   LOOK_GLYPHS   = 8;
    private static final float LOOK_TURN     = 0.03F;
    private static final int   STAKES        = 4;
    private static final int   STAKE_GLYPHS  = 3;
    private static final int   DRIPS         = 5;
    private static final float DRIP_TICKS    = 22;
    private static final int   MENDED_RGB    = 0xB8E07A;

    private SceneRunesRender()
    {
    }

    /**
     * Turned to face the stage's camera.
     */
    private record Facing(Vector3f right, Vector3f up, Vector3f toViewer, float least)
    {
    }

    static void submit(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame frame, SceneView view)
    {
        boolean looks = frame.creatures().stream().anyMatch(creature -> !creature.looks().isEmpty());
        if (frame.spells().isEmpty() && !looks)
            return;

        // The stage has +X to its right and +Y down it, and its depth runs negative towards the viewer
        var inverse = new Matrix4f(view.matrix()).invert();
        var facing = new Facing(inverse.transformDirection(new Vector3f(1, 0, 0)).normalize(), inverse.transformDirection(new Vector3f(0, -1, 0)).normalize(),
                inverse.transformDirection(new Vector3f(0, 0, -1)).normalize(), LEAST_SIZE * view.span() / SPAN_UNITS);
        var camera = new Vec3(facing.toViewer());

        boolean floors = frame.spells().stream().anyMatch(spell -> spell.shape() == Scene.Shape.WARD || spell.shape() == Scene.Shape.HOLE);
        if (floors)
        {
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.MARKER, (pose, buffer) ->
            {
                for (var spell : frame.spells())
                {
                    if (spell.shape() == Scene.Shape.WARD)
                        disc(pose, buffer, spell.start(), spell.size() * spell.progress(), ARGB.color((int) (FIELD_FILL * spell.alpha()), spell.rgb()));
                    else if (spell.shape() == Scene.Shape.HOLE)
                        disc(pose, buffer, spell.start(), spell.size() * spell.progress(), ARGB.color((int) (HOLE_FILL * spell.alpha()), 0x0A0414));
                }
            });
        }

        if (frame.spells().stream().anyMatch(spell -> spell.shape() == Scene.Shape.BOLT))
        {
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                for (var spell : frame.spells())
                {
                    if (spell.shape() != Scene.Shape.BOLT)
                        continue;
                    var at = spell.at();
                    var path = spell.end().subtract(spell.start());
                    double length = path.length();
                    if (length < 1.0E-3)
                        continue;
                    var tail = spell.start().lerp(spell.end(), Math.max(0, spell.progress() - TRAIL_BLOCKS / length));
                    ribbon(pose, buffer, tail, at, camera, facing.least() * TRAIL_WIDTH, ARGB.color(TRAIL_ALPHA, spell.rgb()));
                }
            });
        }

        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var glyphs = new TextureAtlasSprite[RuneScript.CHARACTERS];
        for (int character = 0; character < glyphs.length; character++)
            glyphs[character] = atlas.getSprite(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "glyph" + (character + 1)));
        var halo = atlas.getSprite(HALO);

        collector.submitCustomGeometry(poseStack, GLYPHS, (pose, buffer) ->
        {
            for (var spell : frame.spells())
                spell(pose, buffer, spell, glyphs, halo, facing);
            for (var creature : frame.creatures())
            {
                for (var look : creature.looks())
                    look(pose, buffer, creature, look, glyphs, facing);
            }
        });
    }

    private static void spell(PoseStack.Pose pose, VertexConsumer buffer, SceneFrame.ShownSpell spell, TextureAtlasSprite[] glyphs, TextureAtlasSprite halo,
                              Facing facing)
    {
        int alpha = (int) (255 * Math.clamp(spell.alpha(), 0, 1));
        if (alpha <= 0)
            return;
        var heart = glyphs[Math.floorMod(spell.glyph(), glyphs.length)];
        var up = new Vector3f(0, 1, 0);
        var flatRight = new Vector3f(1, 0, 0);
        var flatUp = new Vector3f(0, 0, -1);
        long seed = seed(spell.start(), spell.end());

        switch (spell.shape())
        {
            case BOLT ->
            {
                var at = spell.at();
                float turn = (float) Math.toRadians(spell.age() * TURN_DEGREES);
                int lit = ARGB.srgbLerp(GLYPH_WHITE, 0xFF000000 | spell.rgb(), 0xFFFFFFFF);
                glyph(pose, buffer, halo, at, facing.right(), facing.up(), LIT, Math.max(HALO_HALF, facing.least() * 2.6F), turn,
                        ARGB.color(HALO_ALPHA, spell.rgb()));
                glyph(pose, buffer, heart, at, facing.right(), facing.up(), LIT, Math.max(BOLT_HALF, facing.least()), turn, lit);
            }
            case LINE ->
            {
                var line = spell.end().subtract(spell.start());
                int steps = Math.max(1, (int) Math.ceil(line.length() / LINE_STEP));
                int color = ARGB.color(alpha, spell.rgb());
                for (int step = 0; step <= steps; step++)
                {
                    float t = step / (float) steps;
                    if (t > spell.progress())
                        break;
                    glyph(pose, buffer, glyphs[character(seed, step)], spell.start().add(line.scale(t)), facing.right(), facing.up(), LIT,
                            Math.max(LINE_HALF, facing.least()), 0, color);
                }
            }
            case BURST ->
            {
                int color = ARGB.color(alpha, spell.rgb());
                int count = ringCount(spell.size());
                for (int index = 0; index < count; index++)
                {
                    double angle = index * Math.PI * 2 / count;
                    var at = spell.start().add(Math.cos(angle) * spell.size(), LIFT, Math.sin(angle) * spell.size());
                    glyph(pose, buffer, glyphs[character(seed, index)], at, flatRight, flatUp, up, Math.max(RING_HALF, facing.least()), 0, color);
                }
                glyph(pose, buffer, heart, spell.start().add(0, LIFT, 0), flatRight, flatUp, up, MARK_HALF * 2, 0, color);
            }
            case WARD ->
            {
                float radius = spell.size() * spell.progress();
                int count = ringCount(radius);
                for (int index = 0; index < count; index++)
                {
                    float burning = flicker(seed, index, spell.age());
                    if (burning <= 0)
                        continue;
                    double angle = index * Math.PI * 2 / count;
                    var at = spell.start().add(Math.cos(angle) * radius, LIFT, Math.sin(angle) * radius);
                    glyph(pose, buffer, glyphs[character(seed + (long) (spell.age() / WARD_GLYPH_TICKS), index)], at, flatRight, flatUp, up,
                            Math.max(RING_HALF, facing.least()), 0, ARGB.color((int) (alpha * burning), spell.rgb()));
                }
                glyph(pose, buffer, heart, spell.start().add(0, LIFT, 0), flatRight, flatUp, up, WARD_HEART_HALF, 0, ARGB.color(alpha, spell.rgb()));
            }
            case HOLE ->
            {
                int count = ringCount(spell.size());
                for (int index = 0; index < count; index++)
                {
                    float run = ((spell.age() + index * HOLE_RUN_TICKS / count) % HOLE_RUN_TICKS) / HOLE_RUN_TICKS;
                    double radius = spell.size() * spell.progress() * (1 - run);
                    // Each runs in along its own spoke, a little turned from the last, so they spiral
                    double angle = index * 2.39996 + run * 1.2;
                    var at = spell.start().add(Math.cos(angle) * radius, LIFT, Math.sin(angle) * radius);
                    glyph(pose, buffer, glyphs[character(seed, index)], at, flatRight, flatUp, up, Math.max(RING_HALF, facing.least()), 0,
                            ARGB.color((int) (alpha * (1 - run * run)), spell.rgb()));
                }
            }
            case MARK -> glyph(pose, buffer, heart, spell.start().add(0, MARK_RISE * spell.progress(), 0), facing.right(), facing.up(), LIT,
                    Math.max(MARK_HALF, facing.least() * 2), 0, ARGB.color(alpha, spell.rgb()));
            case SEAL ->
            {
                var normal = spell.end().toVector3f().normalize();
                var across = Math.abs(normal.y) > 0.9F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0).cross(normal).normalize();
                var along = new Vector3f(normal).cross(across).normalize();
                var at = spell.start().add(spell.end().normalize().scale(0.01));
                glyph(pose, buffer, heart, at, across, along, normal, MARK_HALF, 0, ARGB.color(alpha, spell.rgb()));
            }
        }
    }

    private static void look(PoseStack.Pose pose, VertexConsumer buffer, SceneFrame.ShownCreature creature, SceneFrame.ShownLook look,
                             TextureAtlasSprite[] glyphs, Facing facing)
    {
        float height = creature.type().getHeight();
        float width = creature.type().getWidth();
        var feet = creature.pos();
        long seed = seed(feet, new Vec3(look.look().ordinal(), 0, 0));
        int alpha = (int) (230 * Math.clamp(look.strength(), 0, 1));
        float half = Math.max(LOOK_HALF, facing.least());
        var up = new Vector3f(0, 1, 0);
        var flatRight = new Vector3f(1, 0, 0);
        var flatUp = new Vector3f(0, 0, -1);

        switch (look.look())
        {
            case STILLED, PINNED ->
            {
                int color = ARGB.color(alpha, RuneCasting.rgb(Glyph.STILLNESS));
                double radius = width * 0.9 + 0.2;
                ring(pose, buffer, glyphs, seed, feet.add(0, LIFT, 0), radius, look.age() * LOOK_TURN, flatRight, flatUp, up, half, color);
                if (look.look() != Scene.Look.PINNED)
                    return;
                for (int stake = 0; stake < STAKES; stake++)
                {
                    double angle = stake * Math.PI * 2 / STAKES + Math.PI / 4;
                    for (int level = 0; level < STAKE_GLYPHS; level++)
                    {
                        var at = feet.add(Math.cos(angle) * radius, half + level * half * 2, Math.sin(angle) * radius);
                        glyph(pose, buffer, glyphs[character(seed, stake * STAKE_GLYPHS + level + LOOK_GLYPHS)], at, facing.right(), facing.up(),
                                LIT, half, 0, color);
                    }
                }
            }
            case FOLDED -> ring(pose, buffer, glyphs, seed, feet.add(0, height * 0.5, 0), width * 0.8 + 0.25, -look.age() * LOOK_TURN * 2, flatRight, flatUp, up,
                    half, ARGB.color(alpha, RuneCasting.rgb(Glyph.VOID)));
            case RADIANT -> ring(pose, buffer, glyphs, seed, feet.add(0, height + 0.25, 0), width * 0.4 + 0.15, look.age() * LOOK_TURN, flatRight, flatUp, up,
                    half * 0.8F, ARGB.color(alpha, RuneCasting.rgb(Glyph.OFFERING)));
            case BLEEDING, MENDED ->
            {
                boolean falling = look.look() == Scene.Look.BLEEDING;
                int rgb = falling ? RuneCasting.rgb(Glyph.SUFFERING) : MENDED_RGB;
                for (int drip = 0; drip < DRIPS; drip++)
                {
                    float run = ((look.age() + drip * DRIP_TICKS / DRIPS) % DRIP_TICKS) / DRIP_TICKS;
                    double angle = drip * 2.39996;
                    double rise = falling ? height * (0.75 - run * 0.7) : height * (0.15 + run * 0.9);
                    var at = feet.add(Math.cos(angle) * width * 0.6, rise, Math.sin(angle) * width * 0.6);
                    glyph(pose, buffer, glyphs[character(seed, drip)], at, facing.right(), facing.up(), LIT, half * 0.8F, 0,
                            ARGB.color((int) (alpha * Math.sin(run * Math.PI)), rgb));
                }
            }
            case BURNING, HURT ->
            {
                // The creature's own renderer shows these
            }
        }
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite[] glyphs, long seed, Vec3 center, double radius, float turn,
                             Vector3f right, Vector3f up, Vector3f normal, float half, int color)
    {
        for (int index = 0; index < LOOK_GLYPHS; index++)
        {
            double angle = turn + index * Math.PI * 2 / LOOK_GLYPHS;
            var at = center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
            glyph(pose, buffer, glyphs[character(seed, index)], at, right, up, normal, half, 0, color);
        }
    }

    private static int ringCount(double radius)
    {
        return Math.max(8, (int) Math.round(radius * 2 * Math.PI / LINE_STEP));
    }

    /**
     * How lit a ward's glyph is at this moment: each lights at its own beat and burns out over 16 ticks, then stays dark a while, as RuneWard's do at random.
     */
    static float flicker(long seed, int index, float age)
    {
        float period = WARD_GLYPH_TICKS * (1.5F + noise(seed + index * 977L));
        float t = (age + noise(seed + index * 131L) * period) % period;
        return t >= WARD_GLYPH_TICKS ? 0 : 1 - t / WARD_GLYPH_TICKS;
    }

    static int character(long seed, int index)
    {
        return (int) (noise(seed + index * 7919L) * RuneScript.CHARACTERS) % RuneScript.CHARACTERS;
    }

    private static long seed(Vec3 start, Vec3 end)
    {
        return Double.hashCode(start.x * 31 + start.y * 17 + start.z) * 31L + Double.hashCode(end.x * 13 + end.y * 7 + end.z * 3);
    }

    private static float noise(long seed)
    {
        seed = (seed ^ (seed >>> 33)) * 0xff51afd7ed558ccdL;
        seed = (seed ^ (seed >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return ((seed ^ (seed >>> 33)) & 0xFFFFFF) / (float) 0x1000000;
    }

    /**
     * A square of the sprite centered on a point, its sides along right and up, turned within them.
     */
    private static void glyph(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, Vec3 at, Vector3f right, Vector3f up, Vector3f normal,
                              float half, float turn, int color)
    {
        float cos = (float) Math.cos(turn) * half;
        float sin = (float) Math.sin(turn) * half;
        var across = new Vector3f(right).mul(cos).add(new Vector3f(up).mul(sin));
        var along = new Vector3f(up).mul(cos).sub(new Vector3f(right).mul(sin));

        corner(pose, buffer, at, across, along, -1, -1, sprite.getU0(), sprite.getV1(), color, normal);
        corner(pose, buffer, at, across, along, 1, -1, sprite.getU1(), sprite.getV1(), color, normal);
        corner(pose, buffer, at, across, along, 1, 1, sprite.getU1(), sprite.getV0(), color, normal);
        corner(pose, buffer, at, across, along, -1, 1, sprite.getU0(), sprite.getV0(), color, normal);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, Vector3f across, Vector3f along, int x, int y, float u, float v, int color,
                               Vector3f normal)
    {
        buffer.addVertex(pose, (float) at.x + across.x * x + along.x * y, (float) at.y + across.y * x + along.y * y, (float) at.z + across.z * x + along.z * y)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer buffer, Vec3 from, Vec3 to, Vec3 camera, float width, int color)
    {
        var side = to.subtract(from).cross(camera);
        if (side.lengthSqr() < 1.0E-8)
            return;
        side = side.normalize().scale(width / 2);
        for (var at : List.of(from.subtract(side), from.add(side), to.add(side), to.subtract(side)))
            buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
    }

    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vec3 center, float radius, int color)
    {
        if (radius < 0.05F)
            return;
        int steps = 48;
        float x = (float) center.x;
        float y = (float) center.y + LIFT / 2;
        float z = (float) center.z;
        for (int step = 0; step < steps; step += 2)
        {
            buffer.addVertex(pose, x, y, z).setColor(color);
            for (int corner = 0; corner <= 2; corner++)
            {
                double angle = (step + corner) * Math.PI * 2 / steps;
                buffer.addVertex(pose, x + (float) Math.cos(angle) * radius, y, z + (float) Math.sin(angle) * radius).setColor(color);
            }
        }
    }
}
