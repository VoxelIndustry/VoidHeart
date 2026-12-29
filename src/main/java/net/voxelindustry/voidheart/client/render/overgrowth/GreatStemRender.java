package net.voxelindustry.voidheart.client.render.overgrowth;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.glebe.GlebeSheets;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GreatStem;

import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The stem a garden's bud and a Monstrance stand on, one run of rings so that it bends without a gap, and the soil it broke and the leaves about its foot. */
final class GreatStemRender
{
    /** A bud's own sheet, its husk's patches on it as well. */
    static final RenderType         SHEET = RenderTypes.entityCutout(texture("entity/overgrowth/garden_bud"));
    private static final RenderType LEAF_DULL = RenderTypes.entityCutout(texture("entity/overgrowth/crown_dull"));
    private static final RenderType SOIL  = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/rooted_dirt.png"));

    private static final float PX = LumpRender.PX;
    /** Where the stem lies on the sheet, how long it is there and how wide a side of it, and where a bit of pith is. */
    private static final int   STEM_U = 48, STEM_V = 48, STEM_LONG = 48, STEM_SIDE = 8, PITH_U = 72;
    /** How many rings it is, and half how thick at its foot and its neck, in pixels. */
    static final int           RINGS = 18;
    private static final float FOOT = 3.4F, NECK = 2.2F;
    /** How thick a stem has to be for its sides to show twice as many ribs. */
    private static final float DOUBLED = 1.45F;

    /** The clods it heaved up: each its distance and way out, how large, and how tilted. */
    private static final float[][] CLODS = {
            { 6.5F, 10, 5, 3.2F, 14 }, { 7.5F, 62, 4, 2.4F, -18 }, { 6, 118, 5, 2.8F, 11 }, { 8, 170, 3, 2, 24 }, { 6.5F, 222, 5, 3, -12 },
            { 7.5F, 275, 4, 2.6F, 19 }, { 6, 325, 4, 2.2F, -15 } };
    /** The leaves round its foot, two of each strain's: which way out each goes, how far it is lifted, in degrees, and how much larger than on a bed. */
    private static final float[][] LEAVES = { { 24, 38 }, { 81, 22 }, { 146, 34 }, { 203, 18 }, { 262, 40 }, { 318, 26 } };
    private static final int       LEAF_WIDE = 11, LEAF_LONG = 14;

    private GreatStemRender()
    {
    }

    static Identifier texture(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/" + path + ".png");
    }

    /** What each side of each stretch between its rings is tinted, 0 for one that isn't drawn. */
    interface Tint
    {
        int at(int ring, int side);

        /** Which of its rings it ends at. */
        default int ends()
        {
            return RINGS;
        }

        default int end()
        {
            return -1;
        }
    }

    /** Half as wide as it is a share of its length up, in pixels. */
    static float half(float along, float thickness)
    {
        return Mth.lerp(along, FOOT, NECK) * thickness;
    }

    static void stem(PoseStack.Pose pose, VertexConsumer buffer, GreatStem stem, float thickness, int color, int light)
    {
        stem(pose, buffer, stem, thickness, (ring, side) -> color, light);
    }

    /** Four sides run along its rings, each ring shared by the stretch under it and the one over it. */
    static void stem(PoseStack.Pose pose, VertexConsumer buffer, GreatStem stem, float thickness, Tint tint, int light)
    {
        float stretch = stem.length() * 16 / RINGS;
        int ribbed = thickness >= DOUBLED ? 2 : 1;
        var rings = new float[RINGS + 1][4][];
        var over = new float[RINGS + 1];
        for (int i = 0; i <= RINGS; i++)
        {
            float along = (float) i / RINGS, half = half(along, thickness) * PX;
            over[i] = stem.over(along);
            float up = i == 0 ? -0.4F : stem.up(along), out = stem.out(along), rise = Mth.sin(over[i]) * half, runs = Mth.cos(over[i]) * half;
            rings[i][0] = new float[] { -half, up + rise, out - runs };
            rings[i][1] = new float[] { half, up + rise, out - runs };
            rings[i][2] = new float[] { half, up - rise, out + runs };
            rings[i][3] = new float[] { -half, up - rise, out + runs };
        }
        for (int i = 0; i < RINGS; i++)
        {
            float v0 = STEM_V + i * stretch % (STEM_LONG - stretch), v1 = v0 + stretch;
            float bent = (over[i] + over[i + 1]) / 2, sin = Mth.sin(bent), cos = Mth.cos(bent);
            for (int side = 0; side < 4; side++)
            {
                int next = (side + 1) % 4, color = tint.at(i, side);
                if (color == 0)
                    continue;
                float nx = side == 1 ? 1 : side == 3 ? -1 : 0, ny = side == 0 ? sin : side == 2 ? -sin : 0, nz = side == 0 ? -cos : side == 2 ? cos : 0;
                for (int rib = 0; rib < ribbed; rib++)
                {
                    float from = (float) rib / ribbed, to = (rib + 1F) / ribbed;
                    float u1 = STEM_U + (side + rib) % 4 * STEM_SIDE, u0 = u1 + STEM_SIDE;
                    vertex(pose, buffer, rings[i][side], rings[i][next], to, u1, v0, color, light, nx, ny, nz);
                    vertex(pose, buffer, rings[i][side], rings[i][next], from, u0, v0, color, light, nx, ny, nz);
                    vertex(pose, buffer, rings[i + 1][side], rings[i + 1][next], from, u0, v1, color, light, nx, ny, nz);
                    vertex(pose, buffer, rings[i + 1][side], rings[i + 1][next], to, u1, v1, color, light, nx, ny, nz);
                }
            }
        }
        // The end it was cut at, or the neck its head hides
        int end = tint.ends();
        for (int corner = 0; corner < 4; corner++)
            vertex(pose, buffer, rings[end][3 - corner], rings[end][3 - corner], 0, PITH_U + (corner == 1 || corner == 2 ? 4 : 0), corner > 1 ? 4 : 0, tint.end(), light, 0,
                    Mth.cos(over[end]), Mth.sin(over[end]));
    }

    /** Some of the way from one corner to another. */
    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] from, float[] to, float share, float u, float v, int color, int light, float nx, float ny,
            float nz)
    {
        buffer.addVertex(pose, Mth.lerp(share, from[0], to[0]), Mth.lerp(share, from[1], to[1]), Mth.lerp(share, from[2], to[2])).setColor(color)
                .setUv(u / LumpRender.SHEET, v / LumpRender.SHEET).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /**
     * The soil it broke, and the leaves about its foot.
     *
     * @param comes  how far it is out of the ground, from 0 to 1
     * @param spread how much further out both lie than round a bud
     * @param dead   how far it has browned, from 0 to 1
     * @param dull   how far a Barren graft over it has its colour gone, from 0 to 1
     */
    static void foot(PoseStack poseStack, SubmitNodeCollector collector, Allele[] feeds, int seed, float comes, float spread, float dead, float dull, int light)
    {
        float turned = Math.floorMod(seed, 360), out = Mth.smoothstep(comes), heaved = Mth.smoothstep(Math.min(1, comes * 3));
        for (var clod : CLODS)
        {
            poseStack.pushPose();
            poseStack.rotate(Axis.YP.rotationDegrees(turned + clod[1]));
            poseStack.translate(0, (heaved - 1) * 5 * PX, clod[0] * spread * PX * Mth.lerp(out, 0.55F, 1));
            poseStack.rotate(Axis.XP.rotationDegrees(clod[4]));
            collector.submitCustomGeometry(poseStack, SOIL, (pose, buffer) -> clod(pose, buffer, clod[2] / 2, clod[3], light, (int) clod[1] % 11));
            poseStack.popPose();
        }
        for (int i = 0; i < LEAVES.length; i++)
        {
            float lifts = LEAVES[i][1] + (1 - out) * 40 - dead * 16;
            boolean grey = Dulling.leaf(dull, i);
            var type = grey ? LEAF_DULL : RenderTypes.entityCutout(texture("block/glebe_crown_" + feeds[i % 3].name().toLowerCase(Locale.ROOT)));
            poseStack.pushPose();
            poseStack.rotate(Axis.YP.rotationDegrees(turned + LEAVES[i][0]));
            poseStack.translate(0, (out - 1) * LEAF_LONG * PX, 2.5F * spread * PX);
            poseStack.rotate(Axis.XP.rotationDegrees(-lifts));
            int color = grey ? -1 : ARGB.linearLerp(dead, -1, GlebeTints.wilted(GlebeSheets.PAINTED));
            collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> leaf(pose, buffer, color, light));
            poseStack.popPose();
        }
    }

    /** A leaf lying out along Z in two halves, the outer one drooping. */
    private static void leaf(PoseStack.Pose pose, VertexConsumer buffer, int color, int light)
    {
        float half = LEAF_WIDE / 2F * PX, mid = LEAF_LONG * 0.55F * PX, end = mid + LEAF_LONG * 0.36F * PX, down = -LEAF_LONG * 0.27F * PX;
        float[][] at = { { 0, 0, 14 }, { mid, 0, 14 - 14 * 0.55F }, { end, down, 0 } };
        for (int i = 0; i < 2; i++)
        {
            float[] near = at[i], far = at[i + 1];
            leafPoint(pose, buffer, -half, near, 0, color, light);
            leafPoint(pose, buffer, half, near, LEAF_WIDE, color, light);
            leafPoint(pose, buffer, half, far, LEAF_WIDE, color, light);
            leafPoint(pose, buffer, -half, far, 0, color, light);
        }
    }

    private static void leafPoint(PoseStack.Pose pose, VertexConsumer buffer, float x, float[] at, float u, int color, int light)
    {
        buffer.addVertex(pose, x, at[1], at[0]).setColor(color).setUv(u * PX, at[2] * PX).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** A lump of soil sunk half way in the ground, its texture's pixels a pixel each. */
    private static void clod(PoseStack.Pose pose, VertexConsumer buffer, float half, float high, int light, int shift)
    {
        float low = -high;
        float[][] sides = { { 0, 0, -1 }, { 1, 0, 0 }, { 0, 0, 1 }, { -1, 0, 0 } };
        for (var way : sides)
        {
            // Across it, to the right seen from outside
            float ax = way[2], az = -way[0];
            float[][] corners = { { -1, high }, { -1, low }, { 1, low }, { 1, high } };
            for (var corner : corners)
                soil(pose, buffer, (way[0] + ax * corner[0]) * half, corner[1], (way[2] + az * corner[0]) * half, shift % 6 + half + corner[0] * half, high - corner[1], light, way);
        }
        float[][] top = { { -1, 1 }, { 1, 1 }, { 1, -1 }, { -1, -1 } };
        for (var corner : top)
            soil(pose, buffer, corner[0] * half, high, corner[1] * half, shift % 6 + half + corner[0] * half, 8 + corner[1] * half, light, new float[] { 0, 1, 0 });
    }

    private static void soil(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int light, float[] normal)
    {
        buffer.addVertex(pose, x * PX, y * PX, z * PX).setColor(-1).setUv(u * PX, v * PX).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, normal[0], normal[1], normal[2]);
    }
}
