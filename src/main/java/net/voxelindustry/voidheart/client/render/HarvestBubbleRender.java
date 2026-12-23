package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.oculus.FoldMiniature;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.trawler.HarvestMiniature;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPalette;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * A harvest in the armillary's rings: the hauled dungeon in small, turning slowly inside a translucent bubble, breaking up voxel by voxel from where its
 * anchor stood while the pieces are drawn up out of the bubble's top.
 * <ul>
 *     <li>Dungeon: {@code entitySolid}, opaque and full bright, coloured as its theme's blocks are, so it writes depth and the bubble is drawn over it. Only
 *     faces between a standing voxel and an empty one are drawn, a run of one colour as one face. The mesh is worked out again when a rank of voxels goes,
 *     every four ticks or so, and is at most some ten thousand faces.</li>
 *     <li>Pieces: the same render type, the voxels gone in the last {@value #FLIGHT_TICKS} ticks, a few hundred cubes.</li>
 *     <li>Bubble: {@code entityTranslucentCull} on the outer faces of a ball of pixels, so the near half shows and the far half is culled: a single
 *     translucent layer that never overlaps itself. Its pixels go missing as the harvest runs on, and in the end it closes into the solid knot the last of
 *     the harvest waits in.</li>
 * </ul>
 */
final class HarvestBubbleRender
{
    // A texel inside the border, so every face takes one flat colour
    private static final Identifier FLAT_TEXTURE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private static final float      TEXEL        = 0.5F;
    private static final int        FULL_BRIGHT  = LightCoordsUtil.FULL_BRIGHT;
    private static final float      PX           = 1 / 16F;

    /** The bubble's radius in pixels, just inside the armillary's inner ring, and the knot's it closes into. */
    static final int   RADIUS = 11;
    static final int   KNOT   = 2;
    /** How far under the bubble's skin the dungeon stays, in pixels. */
    private static final float SKIN_GAP      = 0.8F;
    private static final float SPIN_RATE     = 0.35F;

    private static final int   SKIN_ALPHA    = 58;
    private static final int   BAND_ALPHA    = 92;
    private static final int   BAND_EVERY    = 5;
    private static final int   BAND_TICKS    = 8;
    /** The skin starts to lose pixels at this share of the harvest, and has lost this share of them when it starts to close. */
    private static final float HOLES_FROM    = 0.35F;
    private static final float HOLES_SHARE   = 0.45F;
    private static final float CLOSES_FROM   = 0.88F;

    /** The share of the harvest over which the dungeon breaks up: whole a moment first, and gone just before the bubble is a knot. */
    private static final float BREAKS_FROM   = 0.03F;
    private static final float BREAKS_TO     = 0.95F;
    /** Ranks before a voxel goes that it takes the bubble's colour, so the front shows as a lit seam. */
    private static final int   SEAM_RANKS    = 4;
    private static final int   FLIGHT_TICKS  = 34;
    /** How far a piece swings out from the middle on its way up, in voxels. */
    private static final float FLIGHT_SWING  = 5;

    /** Steps taken to find the smallest ball round a dungeon, once for each. */
    private static final int   FIT_STEPS     = 40;
    /** How much brighter than its blocks the dungeon is shown, since many themes are built in near black stone. */
    private static final float LIFT          = 1.45F;

    private static final Direction[] DIRECTIONS = Direction.values();

    /**
     * A miniature made ready to draw.
     */
    static final class Mesh
    {
        /** When each voxel goes, copied: holding the miniature itself would keep its entry in {@link #MESHES} forever. */
        private final int[]    ranks  = new int[HarvestMiniature.SIDE * HarvestMiniature.SIDE * HarvestMiniature.SIDE];
        final int[]            colors = new int[HarvestMiniature.SIDE * HarvestMiniature.SIDE * HarvestMiniature.SIDE];
        /** The voxels of each rank. */
        final int[][]          byRank = new int[HarvestMiniature.RANKS + 1][];
        /** The middle of the dungeon, and pixels to a voxel that keep its farthest corner under the skin. */
        final float            midX;
        final float            midY;
        final float            midZ;
        final float            scale;
        private int            gone   = -1;
        private int            seamColor;
        /** The standing faces: x, y, z, direction, how long a run of voxels it covers and its colour. */
        private int[]          faces  = new int[0];
        private int            faceInts;

        private Mesh(HarvestMiniature miniature, DungeonTheme theme)
        {
            var palette = DungeonPalette.of(theme);
            var voxelsOf = new ArrayList<List<Integer>>();
            for (int rank = 0; rank <= HarvestMiniature.RANKS; rank++)
                voxelsOf.add(new ArrayList<>());
            int x0 = HarvestMiniature.SIDE, y0 = x0, z0 = x0, x1 = 0, y1 = 0, z1 = 0;
            for (int voxel = 0; voxel < colors.length; voxel++)
            {
                int rank = miniature.rank(voxel);
                ranks[voxel] = rank;
                if (rank == 0)
                    continue;
                int x = HarvestMiniature.x(voxel), y = HarvestMiniature.y(voxel), z = HarvestMiniature.z(voxel);
                colors[voxel] = lift(FoldMiniature.colorOf(palette.state(DungeonCell.of(miniature.material(voxel)), x, y, z)));
                voxelsOf.get(rank).add(voxel);
                x0 = Math.min(x0, x);
                y0 = Math.min(y0, y);
                z0 = Math.min(z0, z);
                x1 = Math.max(x1, x + 1);
                y1 = Math.max(y1, y + 1);
                z1 = Math.max(z1, z + 1);
            }
            for (int rank = 0; rank < byRank.length; rank++)
                byRank[rank] = voxelsOf.get(rank).stream().mapToInt(Integer::intValue).toArray();
            // The smallest ball round it, nearly: from the middle of its bounds, ever smaller steps toward whichever corner is farthest
            var middle = new Vector3f((x0 + x1) / 2F, (y0 + y1) / 2F, (z0 + z1) / 2F);
            var best = new Vector3f(middle);
            float farthest = Float.MAX_VALUE;
            for (int step = 0; step < FIT_STEPS; step++)
            {
                var corner = farthestCorner(middle);
                float reach = corner.distance(middle);
                if (reach < farthest)
                {
                    farthest = reach;
                    best.set(middle);
                }
                middle.lerp(corner, 1F / (step + 2) / 2);
            }
            midX = best.x;
            midY = best.y;
            midZ = best.z;
            scale = (RADIUS - SKIN_GAP) / farthest;
        }

        private Vector3f farthestCorner(Vector3f from)
        {
            var farthest = new Vector3f(from);
            float most = 0;
            for (int voxel = 0; voxel < colors.length; voxel++)
            {
                if (colors[voxel] == 0)
                    continue;
                float x = HarvestMiniature.x(voxel) + (HarvestMiniature.x(voxel) + 0.5F > from.x ? 1 : 0);
                float y = HarvestMiniature.y(voxel) + (HarvestMiniature.y(voxel) + 0.5F > from.y ? 1 : 0);
                float z = HarvestMiniature.z(voxel) + (HarvestMiniature.z(voxel) + 0.5F > from.z ? 1 : 0);
                float distance = from.distanceSquared(x, y, z);
                if (distance <= most)
                    continue;
                most = distance;
                farthest.set(x, y, z);
            }
            return farthest;
        }

        /** Works the standing faces out again if voxels went since. */
        void breakTo(int gone, int seamColor)
        {
            if (gone == this.gone && seamColor == this.seamColor)
                return;
            this.gone = gone;
            this.seamColor = seamColor;
            faceInts = 0;
            for (var side : DIRECTIONS)
                collect(side);
        }

        private boolean stands(int x, int y, int z)
        {
            int edge = HarvestMiniature.SIDE;
            return x >= 0 && y >= 0 && z >= 0 && x < edge && y < edge && z < edge && ranks[HarvestMiniature.index(x, y, z)] > gone;
        }

        private int shown(int x, int y, int z)
        {
            int voxel = HarvestMiniature.index(x, y, z);
            return ranks[voxel] <= gone + SEAM_RANKS ? seamColor : colors[voxel];
        }

        /** Every face to a side, a run of one colour along x, or along z for the sides facing x, taken as one. */
        private void collect(Direction side)
        {
            boolean alongZ = side.getAxis() == Direction.Axis.X;
            int edge = HarvestMiniature.SIDE;
            for (int y = 0; y < edge; y++)
            {
                for (int across = 0; across < edge; across++)
                {
                    int run = 0;
                    int color = 0;
                    for (int along = 0; along <= edge; along++)
                    {
                        int x = alongZ ? across : along, z = alongZ ? along : across;
                        boolean open = along < edge && stands(x, y, z) && !stands(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ());
                        int next = open ? shown(x, y, z) : 0;
                        if (run > 0 && next != color)
                        {
                            add(alongZ ? across : along - run, y, alongZ ? along - run : across, side, run, color);
                            run = 0;
                        }
                        color = next;
                        if (open)
                            run++;
                    }
                }
            }
        }

        private void add(int x, int y, int z, Direction side, int run, int color)
        {
            if (faceInts + 6 > faces.length)
                faces = Arrays.copyOf(faces, Math.max(6 * 1024, faces.length * 2));
            faces[faceInts++] = x;
            faces[faceInts++] = y;
            faces[faceInts++] = z;
            faces[faceInts++] = side.ordinal();
            faces[faceInts++] = run;
            faces[faceInts++] = color;
        }
    }

    // Keyed by the synced miniature itself, which a crown keeps until it is sent another dungeon
    private static final Map<HarvestMiniature, Mesh> MESHES = new WeakHashMap<>();

    private HarvestBubbleRender()
    {
    }

    /** Main thread only, as it reads the blocks' colours. */
    static Mesh mesh(HarvestMiniature miniature, DungeonTheme theme)
    {
        return MESHES.computeIfAbsent(miniature, key -> new Mesh(key, theme));
    }

    private static int lift(int color)
    {
        return ARGB.color(255, Math.min(255, Math.round(ARGB.red(color) * LIFT)), Math.min(255, Math.round(ARGB.green(color) * LIFT)),
                Math.min(255, Math.round(ARGB.blue(color) * LIFT)));
    }

    /** How far the dungeon has turned, in degrees, worked out in doubles as a float loses the ticks of an old world. */
    static float spin(long gameTime, float partialTicks)
    {
        return (float) (GameClock.exact(gameTime, partialTicks) * SPIN_RATE % 360);
    }

    /** The bubble's radius in whole pixels at this share of the harvest. */
    static int radius(float spent)
    {
        return Math.round(Mth.lerp(closing(spent), RADIUS, KNOT));
    }

    private static float closing(float spent)
    {
        return Math.clamp((spent - CLOSES_FROM) / (1 - CLOSES_FROM), 0, 1);
    }

    /** How many ranks of voxels have gone at this share of the harvest, with the part of the next. */
    private static float goneAt(float spent)
    {
        return Math.clamp((spent - BREAKS_FROM) / (BREAKS_TO - BREAKS_FROM), 0, 1) * (HarvestMiniature.RANKS + 1);
    }

    /**
     * The dungeon and the bubble round it.
     *
     * @param poseStack at the crown's block
     * @param middleY   the bubble's middle over the crown's block
     * @param spent     the share of the harvest that is over
     * @param ticks     how long the whole harvest takes
     * @param spin      how far the dungeon has turned, see {@link #spin}
     */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, Mesh mesh, float middleY, float spent, int ticks, int color, float spin, float time)
    {
        int radius = radius(spent);
        float gone = goneAt(spent);
        mesh.breakTo((int) gone, color);

        poseStack.pushPose();
        poseStack.translate(0.5F, middleY, 0.5F);
        poseStack.pushPose();
        poseStack.rotate(com.mojang.math.Axis.YP.rotationDegrees(spin));
        float scale = mesh.scale * PX * radius / RADIUS;
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-mesh.midX, -mesh.midY, -mesh.midZ);
        // A copy of the count, since the geometry is built later in the frame
        int[] faces = mesh.faces;
        int count = mesh.faceInts;
        float ticksPerRank = ticks * (BREAKS_TO - BREAKS_FROM) / (HarvestMiniature.RANKS + 1);
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(FLAT_TEXTURE), (pose, buffer) ->
        {
            standing(pose, buffer, faces, count);
            pieces(pose, buffer, mesh, gone, ticksPerRank);
        });
        poseStack.popPose();
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(FLAT_TEXTURE), (pose, buffer) -> skin(pose, buffer, radius, spent, color, (int) time));
        poseStack.popPose();
    }

    private static void standing(PoseStack.Pose pose, VertexConsumer buffer, int[] faces, int count)
    {
        for (int at = 0; at < count; at += 6)
        {
            var side = DIRECTIONS[faces[at + 3]];
            boolean alongZ = side.getAxis() == Direction.Axis.X;
            int x = faces[at], y = faces[at + 1], z = faces[at + 2], run = faces[at + 4];
            face(pose, buffer, side, x, y, z, x + (alongZ ? 1 : run), y + 1, z + (alongZ ? run : 1), faces[at + 5]);
        }
    }

    /** The voxels just gone: each lifts off, swings out a little and is drawn thin up through the bubble's top. */
    private static void pieces(PoseStack.Pose pose, VertexConsumer buffer, Mesh mesh, float gone, float ticksPerRank)
    {
        float reach = (RADIUS - SKIN_GAP) / mesh.scale;
        for (int rank = (int) gone; rank > 0 && (gone - rank) * ticksPerRank < FLIGHT_TICKS; rank--)
        {
            if (rank > HarvestMiniature.RANKS)
                continue;
            float flown = (gone - rank) * ticksPerRank / FLIGHT_TICKS;
            float rise = flown * flown * (3 - 2 * flown);
            for (int voxel : mesh.byRank[rank])
            {
                float x = HarvestMiniature.x(voxel) + 0.5F - mesh.midX;
                float y = HarvestMiniature.y(voxel) + 0.5F - mesh.midY;
                float z = HarvestMiniature.z(voxel) + 0.5F - mesh.midZ;
                float out = 1 - rise + FLIGHT_SWING * Mth.sin(flown * Mth.PI) / Math.max(FLIGHT_SWING, Mth.sqrt(x * x + z * z));
                x *= out;
                z *= out;
                y = Mth.lerp(rise, y, reach);
                float distance = Mth.sqrt(x * x + y * y + z * z);
                if (distance > reach)
                {
                    x *= reach / distance;
                    y *= reach / distance;
                    z *= reach / distance;
                }
                float half = 0.5F * (1 - 0.7F * flown);
                float tall = 0.5F * (1 + 1.5F * flown);
                x += mesh.midX;
                y += mesh.midY;
                z += mesh.midZ;
                for (var side : DIRECTIONS)
                    face(pose, buffer, side, x - half, y - tall, z - half, x + half, y + tall, z + half, mesh.colors[voxel]);
            }
        }
    }

    private static void skin(PoseStack.Pose pose, VertexConsumer buffer, int radius, float spent, int color, int time)
    {
        float closing = closing(spent);
        float holes = HOLES_SHARE * Math.clamp((spent - HOLES_FROM) / (CLOSES_FROM - HOLES_FROM), 0, 1) * (1 - closing);
        int band = time / BAND_TICKS;
        for (var at : TrawlerCrownRender.shell(radius))
        {
            int x = at[0], y = at[1], z = at[2];
            if ((Mth.murmurHash3Mixer(x * 31 * 31 + y * 31 + z + 7919) & 0xFFFF) < holes * 0x10000)
                continue;
            int alpha = Math.floorMod(y + band, BAND_EVERY) == 0 ? BAND_ALPHA : SKIN_ALPHA;
            face(pose, buffer, DIRECTIONS[at[3]], x * PX, y * PX, z * PX, (x + 1) * PX, (y + 1) * PX, (z + 1) * PX,
                    ARGB.color(Math.round(Mth.lerp(closing, alpha, 255)), color));
        }
    }

    /** One side of a box, its corners counter-clockwise seen from outside. */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Direction side, float x0, float y0, float z0, float x1, float y1, float z1, int color)
    {
        switch (side)
        {
            case DOWN -> quad(pose, buffer, side, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, color);
            case UP -> quad(pose, buffer, side, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, color);
            case NORTH -> quad(pose, buffer, side, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, color);
            case SOUTH -> quad(pose, buffer, side, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, color);
            case WEST -> quad(pose, buffer, side, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, color);
            case EAST -> quad(pose, buffer, side, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, color);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Direction side, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, int color)
    {
        vertex(pose, buffer, side, ax, ay, az, color);
        vertex(pose, buffer, side, bx, by, bz, color);
        vertex(pose, buffer, side, cx, cy, cz, color);
        vertex(pose, buffer, side, dx, dy, dz, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Direction side, float x, float y, float z, int color)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(TEXEL, TEXEL)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
    }
}
