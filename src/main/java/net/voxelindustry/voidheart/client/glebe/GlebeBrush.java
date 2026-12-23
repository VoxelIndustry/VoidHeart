package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Gathers the quads of an Armed glebe's strikes and thickets in world space, then draws them about an origin. All of it is cutout, writing depth and taking
 * world light, so overlaps never sort. The render type culls, so each sheet is drawn once a side, both lit as one. Everything keeps to whole pixels of a
 * block.
 *
 * @param eye    where it is seen from
 * @param origin what its pose stands at: the camera for the level, or a block's corner
 */
record GlebeBrush(Vec3 eye, Vec3 origin, List<Quad> quads)
{
    static final RenderType TYPE  = RenderTypes.entityCutoutCull(Identifier.fromNamespaceAndPath(MODID, "textures/entity/glebe_strike.png"));
    static final double     PIXEL = 1 / 16D;
    static final int        WHITE = 0xFFFFFFFF;

    private static final float SHEET = 64;
    private static final Vec3  UP    = new Vec3(0, 1, 0);
    // How bright a stage's sides stand against its tops
    private static final float SHADE_X    = 0.6F;
    private static final float SHADE_Z    = 0.8F;
    private static final float SHADE_DOWN = 0.5F;
    /** How far a lobe's spines stand off it, in blocks. */
    private static final double SPINE_LIFT = 0.002;

    // The sheet's sprites, drawn by `glebe_thistle_textures.lua`: a corner, a width and a height in texels
    static final int[]   LEAF           = { 0, 0, 9, 12 };
    static final int[]   SPINES         = { 9, 0, 9, 12 };
    static final int[]   PETAL          = { 0, 17, 7, 12 };
    static final int[]   RIB            = { 21, 0, 2, 16 };
    static final int[]   SHAFT          = { 23, 0, 2, 8 };
    static final int[]   TIP            = { 25, 0, 1, 6 };
    static final int[][] DOWN           = { { 0, 12, 5, 5 }, { 5, 12, 3, 3 }, { 8, 12, 3, 3 }, { 11, 12, 2, 2 } };
    static final int[]   RUNNER         = { 32, 0, 2, 16 };
    static final int[]   BARBS          = { 34, 0, 6, 16 };
    static final int[]   THIN_BARBS     = { 0, 48, 3, 16 };
    static final int[]   LEAFLET        = { 40, 0, 5, 5 };
    static final int[]   RING           = { 48, 0, 14, 14 };
    static final int[]   CUP            = { 32, 16, 6, 6 };
    static final int[]   TUFT           = { 38, 16, 9, 5 };
    static final int[]   TUFT_TOP       = { 38, 21, 4, 4 };
    static final int[]   GREAT_CUP      = { 0, 32, 10, 10 };
    static final int[]   GREAT_TUFT     = { 0, 42, 16, 6 };
    static final int[]   GREAT_TUFT_TOP = { 42, 21, 6, 6 };
    static final int[]   GREAT_RING     = { 16, 30, 12, 12 };
    /** Its shaft from the tip down, each stretch wider than the last. */
    static final int[][] GREAT_SHAFT    = { { 29, 30, 3, 7 }, { 28, 37, 4, 5 } };
    static final int[]   GREAT_TIP      = { 32, 30, 2, 8 };

    /** One quad's corners, their texels, and how it is tinted and lit. */
    record Quad(Vec3[] corners, float[] uv, int color, int light, Vec3 normal)
    {
    }

    GlebeBrush(Vec3 eye, Vec3 origin)
    {
        this(eye, origin, new ArrayList<>());
    }

    /** A sheet from the middle of its base edge along one way, its rows counted from its tip, seen from both sides and lit as one. */
    void sheet(Vec3 base, Vec3 along, Vec3 across, int[] sprite, int fromRow, int toRow, int color, int light, Vec3 normal)
    {
        var half = across.scale(sprite[2] / 2D * PIXEL);
        var end = base.add(along.scale((toRow - fromRow) * PIXEL));
        var corners = new Vec3[] { end.subtract(half), base.subtract(half), base.add(half), end.add(half) };
        float u0 = sprite[0], u1 = sprite[0] + sprite[2], v0 = sprite[1] + fromRow, v1 = sprite[1] + toRow;
        quads.add(new Quad(corners, new float[] { u0, v0, u0, v1, u1, v1, u1, v0 }, color, light, normal));
        quads.add(new Quad(new Vec3[] { corners[3], corners[2], corners[1], corners[0] }, new float[] { u1, v0, u1, v1, u0, v1, u0, v0 }, color, light,
                normal));
    }

    /** A leaf's rows, returning where its far edge's middle lies. */
    Vec3 leaf(Vec3 base, Vec3 along, Vec3 across, int[] sprite, int fromRow, int toRow, int color, int light)
    {
        sheet(base, along, across, sprite, fromRow, toRow, color, light, UP);
        return base.add(along.scale((toRow - fromRow) * PIXEL));
    }

    /** A leaf's spines, a hair off each side of it. */
    void spines(Vec3 base, Vec3 along, Vec3 across, int fromRow, int toRow, int color, int light)
    {
        var off = along.cross(across).normalize().scale(SPINE_LIFT);
        leaf(base.add(off), along, across, SPINES, fromRow, toRow, color, light);
        leaf(base.subtract(off), along, across, SPINES, fromRow, toRow, color, light);
    }

    /** A square rod from its foot, its sides taking a sprite foot down, as long as it. */
    void rod(Vec3 foot, Vec3 along, int[] sprite, int light)
    {
        rod(foot, along, sprite, sprite[3], WHITE, light);
    }

    /** So many pixels of a rod, tinted, taking its sprite's texels from its foot up. */
    void rod(Vec3 foot, Vec3 along, int[] sprite, double length, int color, int light)
    {
        var first = square(along);
        var top = new int[] { sprite[0], sprite[1], sprite[2], sprite[2] };
        var side = new double[] { sprite[0], sprite[1] + sprite[3] - length, sprite[2], length };
        box(foot, along, first, side, top, color, light);
    }

    /** A box square across standing on a foot, so wide and long in pixels, its sides and both its ends taking a texel a pixel. */
    void box(Vec3 foot, Vec3 along, Vec3 first, double[] side, int[] cap, int color, int light)
    {
        var second = along.cross(first);
        double half = side[2] / 2 * PIXEL;
        var end = foot.add(along.scale(side[3] * PIXEL));
        float u0 = (float) side[0], u1 = (float) (side[0] + side[2]), v0 = (float) side[1], v1 = (float) (side[1] + side[3]);
        var outs = new Vec3[] { first, second, first.reverse(), second.reverse() };
        for (int i = 0; i < 4; i++)
        {
            var out = outs[i].scale(half);
            var right = outs[(i + 1) % 4].scale(half);
            quads.add(new Quad(new Vec3[] { end.add(out).subtract(right), foot.add(out).subtract(right), foot.add(out).add(right), end.add(out).add(right) },
                    new float[] { u0, v0, u0, v1, u1, v1, u1, v0 }, color, light, outs[i]));
        }
        float cu0 = cap[0], cu1 = cap[0] + cap[2], cv0 = cap[1], cv1 = cap[1] + cap[3];
        for (int i = 0; i < 2; i++)
        {
            var at = i == 0 ? end : foot;
            var a = first.scale(half);
            var b = i == 0 ? second.scale(half) : second.scale(-half);
            quads.add(new Quad(new Vec3[] { at.subtract(a).add(b), at.subtract(a).subtract(b), at.add(a).subtract(b), at.add(a).add(b) },
                    new float[] { cu0, cv0, cu0, cv1, cu1, cv1, cu1, cv0 }, color, light, i == 0 ? along : along.reverse()));
        }
    }

    /** A direction square to another. */
    static Vec3 square(Vec3 along)
    {
        return (Math.abs(along.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(along).normalize();
    }

    /** A thorny cane between two points, one or two pixels thick, its barbs on a plane turned about it, or none for one that mends; whole when it is grown so far, from 0 to 1. */
    void cane(Vec3 from, Vec3 to, int thick, double grown, double turned, int row, int color, @Nullable Integer barbs, int light)
    {
        var way = to.subtract(from);
        double length = way.length() / PIXEL * Math.clamp(grown, 0, 1);
        if (length < 0.25)
            return;
        way = way.normalize();
        var first = square(way);
        var across = first.scale(Math.cos(turned)).add(way.cross(first).scale(Math.sin(turned)));
        // A stretch longer than its sprite is laid in as many as it takes
        for (double at = 0; at < length; at += RUNNER[3])
        {
            double part = Math.min(RUNNER[3], length - at);
            var foot = from.add(way.scale(at * PIXEL));
            box(foot, way, first, new double[] { RUNNER[0], RUNNER[1], thick, part }, new int[] { RUNNER[0], RUNNER[1], thick, thick }, color, light);
            int whole = (int) part;
            if (barbs != null && whole > 0)
            {
                int start = Math.floorMod(row, RUNNER[3] - whole + 1);
                sheet(foot, way, across, thick == 1 ? THIN_BARBS : BARBS, start, start + whole, barbs, light, way.cross(across).y < 0 ? across.cross(way) : way.cross(across));
            }
        }
    }

    /** A burr let go, as its head's model draws it: cup, crossed rings of thorns and tuft. */
    void burr(Vec3 foot, Vec3 along, boolean great, int feed, int tuft, int light)
    {
        var first = square(along);
        var second = along.cross(first);
        if (great)
        {
            box(foot, along, first, new double[] { GREAT_CUP[0] + 1, GREAT_CUP[1] + 8, 8, 2 }, new int[] { GREAT_CUP[0], GREAT_CUP[1], 8, 8 }, feed, light);
            box(foot.add(along.scale(2 * PIXEL)), along, first, new double[] { GREAT_CUP[0], GREAT_CUP[1] + 2, 10, 6 }, GREAT_CUP, feed, light);
            box(foot.add(along.scale(8 * PIXEL)), along, first, new double[] { GREAT_CUP[0] + 1, GREAT_CUP[1], 8, 2 },
                    new int[] { GREAT_CUP[0], GREAT_CUP[1], 8, 8 }, feed, light);
        }
        else
            box(foot, along, first, new double[] { CUP[0], CUP[1], CUP[2], CUP[3] }, CUP, feed, light);
        int size = great ? 10 : 6;
        var middle = foot.add(along.scale(size / 2D * PIXEL));
        var planes = new Vec3[][] { { along, first }, { along, second }, { first, second } };
        for (var plane : planes)
        {
            var normal = plane[0].cross(plane[1]);
            normal = normal.y < 0 ? normal.reverse() : normal;
            if (!great)
            {
                sheet(middle.subtract(plane[0].scale(RING[3] / 2D * PIXEL)), plane[0], plane[1], RING, 0, RING[3], WHITE, light, normal);
                continue;
            }
            // Four quarters, the sprite's bottom right corner at the middle
            for (int up = -1; up <= 1; up += 2)
                for (int across = -1; across <= 1; across += 2)
                    sheet(middle.add(plane[1].scale(across * GREAT_RING[2] / 2D * PIXEL)), plane[0].scale(up), plane[1].scale(-across), GREAT_RING, 0,
                            GREAT_RING[3], WHITE, light, normal);
        }
        var top = foot.add(along.scale(size * PIXEL));
        int[] mass = great ? GREAT_TUFT_TOP : TUFT_TOP;
        box(top, along, first, new double[] { mass[0], mass[1], mass[2], great ? 4 : 3 }, mass, tuft, light);
        int[] flare = great ? GREAT_TUFT : TUFT;
        sheet(top, along, first, flare, 0, flare[3], tuft, light, UP);
        sheet(top, along, second, flare, 0, flare[3], tuft, light, UP);
    }

    /** A sprite turned to the eye, at its own size. */
    void facing(Vec3 at, int[] sprite, int color, int light)
    {
        var to = eye.subtract(at);
        var flat = Math.abs(to.x) + Math.abs(to.z) < 1E-4 ? new Vec3(1, 0, 0) : new Vec3(to.z, 0, -to.x).normalize();
        var up = to.normalize().cross(flat).normalize();
        sheet(at.subtract(up.scale(sprite[3] / 2D * PIXEL)), up, flat, sprite, 0, sprite[3], color, light, UP);
    }

    /**
     * As {@link #draw}, for a research scene's stage, whose lamp leaves most sides of a box near black: every quad faces up to it, shaded by the way it
     * really faces as the stage shades its blocks.
     */
    void stage(PoseStack.Pose pose, VertexConsumer buffer)
    {
        var shaded = new GlebeBrush(eye, origin);
        for (var quad : quads)
        {
            var to = quad.normal;
            double shade = to.x * to.x * SHADE_X + to.z * to.z * SHADE_Z + to.y * to.y * (to.y < 0 ? SHADE_DOWN : 1);
            shaded.quads.add(new Quad(quad.corners, quad.uv, ARGB.scaleRGB(quad.color, (float) shade), quad.light, UP));
        }
        shaded.draw(pose, buffer);
    }

    void draw(PoseStack.Pose pose, VertexConsumer buffer)
    {
        for (var quad : quads)
            for (int i = 0; i < 4; i++)
            {
                var at = quad.corners[i].subtract(origin);
                buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                        .setColor(quad.color)
                        .setUv(quad.uv[i * 2] / SHEET, quad.uv[i * 2 + 1] / SHEET)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(quad.light)
                        .setNormal(pose, (float) quad.normal.x, (float) quad.normal.y, (float) quad.normal.z);
            }
    }
}
