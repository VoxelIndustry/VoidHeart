package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.client.glebe.GlebeSheets;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.GraftedStem;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A strain's graft as quads on the blocks' atlas, worked out once for each strain's looks, each way it grows and each host, then only replayed.
 */
final class ChangelingPlant
{
    private static final float PX = 1 / 16F;
    private static final int WHITE = 0xFFFFFFFF;
    /** What a withered plant's unpainted leaves and stems are coloured. */
    private static final int DEAD  = 0xFFB98A52;

    /** Each face's corners seen from outside, its top left one first and counter-clockwise from there, each a bit an axis: x, y, z. */
    private static final Map<Direction, int[]> CORNERS = Map.of(
            Direction.DOWN, new int[] { 4, 0, 1, 5 },
            Direction.UP, new int[] { 2, 6, 7, 3 },
            Direction.NORTH, new int[] { 3, 1, 0, 2 },
            Direction.SOUTH, new int[] { 6, 4, 5, 7 },
            Direction.WEST, new int[] { 2, 0, 4, 6 },
            Direction.EAST, new int[] { 7, 5, 1, 3 });

    private record Key(Allele habit, Allele feed, Allele temper, Allele yield, int variation, GraftedStem.Perch perch, boolean withered)
    {
    }

    /** @param glows the light it gives itself */
    record Quad(float[][] corners, float[] uv, float[] normal, int color, int glows)
    {
    }

    /** What it yields, hung from a point, in pixels from its root. */
    record Hung(float[] at, List<Quad> quads, boolean stays)
    {
    }

    /** What the quads' sprites were cut from, anything drawn from an older atlas being cut anew. */
    private static @Nullable TextureAtlasSprite cutFrom;
    private static final Map<Key, ChangelingPlant> GROWN = new HashMap<>();

    /** Where its bud turns, in pixels from its root, and how it moves. */
    final float[] tip;
    final GraftedStem.Manner manner;
    /** What lies on its host's hide, and what stands out of it. */
    final List<Quad> bed, stem;
    final List<Hung> hung;

    private ChangelingPlant(List<Quad> bed, List<Quad> stem, List<Hung> hung, float[] tip, GraftedStem.Manner manner)
    {
        this.bed = bed;
        this.stem = stem;
        this.hung = hung;
        this.tip = tip;
        this.manner = manner;
    }

    static ChangelingPlant of(Genome strain, int seed, GraftedStem.Perch perch, boolean withered)
    {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        var stems = sprite(atlas, GlebeFoliage.CANE.sheet());
        if (stems != cutFrom)
        {
            GROWN.clear();
            cutFrom = stems;
        }
        var key = new Key(strain.expressed(Locus.HABIT), strain.expressed(Locus.FEED), strain.expressed(Locus.TEMPER), strain.expressed(Locus.YIELD),
                Math.floorMod(seed, GraftedStem.VARIATIONS),
                perch, withered);
        return GROWN.computeIfAbsent(key, missing -> grow(atlas, missing));
    }

    private static ChangelingPlant grow(TextureAtlas atlas, Key key)
    {
        var grown = GraftedStem.grow(key.habit, key.temper, key.yield, key.variation, key.perch);
        var hung = grown.hung().stream().map(piece -> new Hung(piece.at(), quads(atlas, key, piece.parts()), piece.stays())).toList();
        return new ChangelingPlant(quads(atlas, key, grown.bed()), quads(atlas, key, grown.stem()), hung, grown.tip(), grown.manner());
    }

    private static List<Quad> quads(TextureAtlas atlas, Key key, List<GlebeFoliage.Part> parts)
    {
        var quads = new ArrayList<Quad>();
        for (var part : parts)
        {
            var corners = part.corners();
            boolean flat = part.from()[1] == part.to()[1];
            part.faces().forEach((way, face) ->
            {
                boolean painted = part.tint() == GlebeFoliage.Tint.FEED && GlebeFoliage.PAINTED.contains(face.texture());
                // Green can't be tinted brown, so a dead leaf is coloured on the grey sheet the painted ones are made from
                var sprite = sprite(atlas, painted && !key.withered ? face.texture() + "_" + key.feed.name().toLowerCase(Locale.ROOT) : face.texture());
                int color = switch (part.tint())
                {
                    case FEED -> key.withered ? DEAD : painted ? WHITE : GlebeTints.feed(key.feed);
                    case YIELD -> key.withered ? GlebeTints.wilted(GlebeFoliage.Tint.YIELD.index) : GlebeTints.yield(key.yield);
                    case UNDER, NONE -> WHITE;
                    // A temper's marks have colours of their own to brown
                    default -> key.withered ? GlebeTints.wilted(GlebeSheets.PAINTED) : WHITE;
                };
                var at = new float[4][];
                var picked = CORNERS.get(way);
                for (int i = 0; i < 4; i++)
                    at[i] = corners.get(picked[i]);
                float u0 = sprite.getU(face.u0() * PX), v0 = sprite.getV(face.v0() * PX), u1 = sprite.getU(face.u1() * PX), v1 = sprite.getV(face.v1() * PX);
                // A leaf is as bright from under as from over
                quads.add(new Quad(at, new float[] { u0, v0, u0, v1, u1, v1, u1, v0 }, flat ? new float[] { 0, 1, 0 } : part.normal(way), color, key.withered ? 0 : part.light()));
            });
        }
        return List.copyOf(quads);
    }

    private static TextureAtlasSprite sprite(TextureAtlas atlas, String sheet)
    {
        return atlas.getSprite(Identifier.fromNamespaceAndPath(MODID, "block/" + sheet));
    }

    /** Draws its bed or its stem in its own colours under a tint. */
    static void draw(List<Quad> quads, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int tint)
    {
        for (var quad : quads)
        {
            int lit = LightCoordsUtil.lightCoordsWithEmission(light, quad.glows);
            for (int i = 0; i < 4; i++)
            {
                var at = quad.corners[i];
                buffer.addVertex(pose, at[0] * PX, at[1] * PX, at[2] * PX).setColor(ARGB.multiply(quad.color, tint)).setUv(quad.uv[i * 2], quad.uv[i * 2 + 1]).setOverlay(overlay)
                        .setLight(lit).setNormal(pose, quad.normal[0], quad.normal[1], quad.normal[2]);
            }
        }
    }
}
