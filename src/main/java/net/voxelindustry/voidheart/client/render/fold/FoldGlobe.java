package net.voxelindustry.voidheart.client.render.fold;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.oculus.FoldMiniature;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import net.voxelindustry.voidheart.common.energy.fold.ReverseFieldFoldBlock;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Reverse Field Fold's globe, in block space: a ball of glass pixels over the recorded place cut to columns, the far pylons and lanterns it feeds as
 * sparks among them, and azurium motes drifting down while it passes energy. Shared by the block and its item, which shows the empty glass.
 * <ul>
 *     <li>Land: {@code entitySolid}, opaque, so it writes depth and the glass is drawn over it. Each column draws its top and only the parts of its
 *     sides that stand over a lower neighbour, at most about two thousand faces for a whole recording, rebuilt each frame from the cached relief.</li>
 *     <li>Glass: {@code entityTranslucentCull} on the ball's outer faces only, worked out once, so the near half shows and the far half is culled: a
 *     single translucent layer that never overlaps itself.</li>
 *     <li>Sparks and motes: {@code GLOW}, additive with no depth writes, a few dozen faces.</li>
 * </ul>
 */
public final class FoldGlobe
{
    private static final Identifier LAND_TEXTURE  = Identifier.withDefaultNamespace("textures/block/white_concrete.png");
    private static final Identifier GLASS_TEXTURE = Identifier.withDefaultNamespace("textures/block/white_stained_glass.png");
    // A texel inside each texture's border, so every face takes one flat colour
    private static final float      TEXEL         = 0.5F;

    private static final float PX = 1 / 16F;

    private static final float CENTER_Y    = ReverseFieldFoldBlock.GLOBE_CENTER_Y * PX;
    private static final float RADIUS      = ReverseFieldFoldBlock.GLOBE_RADIUS * PX;
    /** The recorded disc's radius inside the globe, and the floor it stands on, with the earth under it. */
    private static final float LAND_RADIUS = 5F * PX;
    private static final float FLOOR_Y     = 7.5F * PX;
    private static final float EARTH_Y     = 6F * PX;
    /** Heights stand twice as tall as the land is wide, so hills read at this size. */
    private static final float RELIEF      = 2F;
    /** How far under the glass the land and sparks stay. */
    private static final float GLASS_GAP   = 0.6F * PX;

    private static final float SIDE_SHADE  = 0.78F;
    private static final float SHADOW_SHADE = 0.6F;
    private static final int   EARTH_COLOR = 0xFF2A2433;

    private static final int GLASS_ALPHA     = 70;
    private static final int GLASS_TOP_ALPHA = 110;
    private static final int GLASS_RGB       = 0xDDEBFF;

    private static final float SPARK_SIZE  = 0.45F * PX;
    private static final int   SPARK_RGB   = 0x6FE0FF;
    private static final int   SPARK_IDLE_ALPHA = 70;
    private static final int   SPARK_FED_ALPHA  = 220;
    private static final float SPARK_PULSE_TICKS = 18;

    private static final int   MOTES       = 10;
    private static final float MOTE_SIZE   = 0.3F * PX;
    private static final int   MOTE_RGB    = 0x9FE8FF;
    private static final int   MOTE_ALPHA  = 160;
    private static final float MOTE_FALL_TICKS = 90;
    private static final float MOTE_TOP_Y  = 13.5F * PX;
    private static final float MOTE_REACH  = 4F * PX;

    /** The glass ball's outer faces, each as its pixel cube and side, worked out once. */
    private static final List<int[]> GLASS_FACES = glassFaces();

    private FoldGlobe()
    {
    }

    /**
     * @param reached far pylons and lanterns fed, as world positions in the recorded level
     * @param fed     whether energy passed on the last report, so the sparks burn and the motes fall
     */
    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, FoldMiniature.@Nullable Relief relief, List<BlockPos> reached,
                              boolean fed, float time)
    {
        if (relief != null)
            collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(LAND_TEXTURE), (pose, buffer) -> land(pose, buffer, relief, light));
        if (relief != null && !reached.isEmpty() || fed)
            collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
            {
                if (relief != null)
                    sparks(pose, buffer, relief, reached, fed, time);
                if (fed)
                    motes(pose, buffer, time);
            });
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(GLASS_TEXTURE), (pose, buffer) -> glass(pose, buffer, light));
    }

    private static float cellSize()
    {
        return LAND_RADIUS * 2 / FoldMiniature.CELLS;
    }

    private static float scale()
    {
        return LAND_RADIUS / CradleBalance.RECORD_RADIUS;
    }

    /**
     * The highest a column may stand at this distance from the middle and stay under the glass.
     */
    private static float ceiling(float distance)
    {
        float inside = Math.max(0, RADIUS - GLASS_GAP);
        return CENTER_Y + Mth.sqrt(Math.max(0, inside * inside - distance * distance));
    }

    private static float topOf(FoldMiniature.Relief relief, int x, int z)
    {
        if (!relief.filled(x, z))
            return Float.NaN;
        float cell = cellSize();
        float x0 = 0.5F - LAND_RADIUS + x * cell, z0 = 0.5F - LAND_RADIUS + z * cell;
        // The corner farthest from the middle, so the whole top stays under the glass
        float dx = Math.max(Math.abs(x0 - 0.5F), Math.abs(x0 + cell - 0.5F));
        float dz = Math.max(Math.abs(z0 - 0.5F), Math.abs(z0 + cell - 0.5F));
        float top = FLOOR_Y + (relief.top(x, z) - relief.surface()) * scale() * RELIEF;
        return Math.clamp(top, EARTH_Y + PX / 4, ceiling(Mth.sqrt(dx * dx + dz * dz)));
    }

    private static void land(PoseStack.Pose pose, VertexConsumer buffer, FoldMiniature.Relief relief, int light)
    {
        int cells = FoldMiniature.CELLS;
        float cell = cellSize();
        var tops = new float[cells * cells];
        for (int z = 0; z < cells; z++)
            for (int x = 0; x < cells; x++)
                tops[z * cells + x] = topOf(relief, x, z);

        for (int z = 0; z < cells; z++)
        {
            for (int x = 0; x < cells; x++)
            {
                float top = tops[z * cells + x];
                if (Float.isNaN(top))
                    continue;
                float x0 = 0.5F - LAND_RADIUS + x * cell, x1 = x0 + cell;
                float z0 = 0.5F - LAND_RADIUS + z * cell, z1 = z0 + cell;
                int color = relief.color(x, z);
                face(pose, buffer, Direction.UP, x0, EARTH_Y, z0, x1, top, z1, color, light);
                face(pose, buffer, Direction.DOWN, x0, EARTH_Y, z0, x1, top, z1, EARTH_COLOR, light);
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    int nx = x + side.getStepX(), nz = z + side.getStepZ();
                    float neighbour = nx < 0 || nz < 0 || nx >= cells || nz >= cells ? Float.NaN : tops[nz * cells + nx];
                    float from = Float.isNaN(neighbour) ? EARTH_Y : neighbour;
                    if (from >= top)
                        continue;
                    // Bare earth below where the neighbour stood, the block's own colour shaded on the rest
                    int shade = ARGB.scaleRGB(color, side.getAxis() == Direction.Axis.X ? SIDE_SHADE : SHADOW_SHADE);
                    face(pose, buffer, side, x0, from, z0, x1, top, z1, Float.isNaN(neighbour) ? ARGB.scaleRGB(EARTH_COLOR, 1.4F) : shade, light);
                }
            }
        }
    }

    private static void sparks(PoseStack.Pose pose, VertexConsumer buffer, FoldMiniature.Relief relief, List<BlockPos> reached, boolean fed, float time)
    {
        float scale = scale();
        for (int i = 0; i < reached.size(); i++)
        {
            var pos = reached.get(i);
            float x = 0.5F + (pos.getX() + 0.5F - relief.center().getX() - 0.5F) * scale;
            float z = 0.5F + (pos.getZ() + 0.5F - relief.center().getZ() - 0.5F) * scale;
            float distance = Mth.sqrt((x - 0.5F) * (x - 0.5F) + (z - 0.5F) * (z - 0.5F));
            float y = Math.clamp(FLOOR_Y + (pos.getY() + 1 - relief.surface()) * scale * RELIEF, EARTH_Y, ceiling(distance) - SPARK_SIZE);
            float pulse = fed ? 0.65F + 0.35F * Mth.sin((time + i * 7) / SPARK_PULSE_TICKS * Mth.TWO_PI) : 1;
            int alpha = Math.round((fed ? SPARK_FED_ALPHA : SPARK_IDLE_ALPHA) * pulse);
            glowCube(pose, buffer, x, y + SPARK_SIZE, z, SPARK_SIZE, ARGB.color(alpha, SPARK_RGB));
        }
    }

    private static void motes(PoseStack.Pose pose, VertexConsumer buffer, float time)
    {
        for (int i = 0; i < MOTES; i++)
        {
            float phase = (time / MOTE_FALL_TICKS + i * 0.618F) % 1;
            float angle = i * 2.39996F + Mth.sin(time / 40F + i) * 0.3F;
            float reach = MOTE_REACH * (0.25F + 0.75F * ((i * 0.381966F) % 1));
            float x = 0.5F + Mth.cos(angle) * reach;
            float z = 0.5F + Mth.sin(angle) * reach;
            float y = Mth.lerp(phase, MOTE_TOP_Y, FLOOR_Y + PX);
            int alpha = Math.round(MOTE_ALPHA * Mth.sin(phase * Mth.PI));
            glowCube(pose, buffer, x, y, z, MOTE_SIZE, ARGB.color(alpha, MOTE_RGB));
        }
    }

    private static void glowCube(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float half, int color)
    {
        float x0 = x - half, x1 = x + half, y0 = y - half, y1 = y + half, z0 = z - half, z1 = z + half;
        for (var side : Direction.values())
        {
            float[] c = corners(side, x0, y0, z0, x1, y1, z1);
            for (int v = 0; v < 4; v++)
                buffer.addVertex(pose, c[v * 3], c[v * 3 + 1], c[v * 3 + 2]).setColor(color);
        }
    }

    private static void glass(PoseStack.Pose pose, VertexConsumer buffer, int light)
    {
        for (var face : GLASS_FACES)
        {
            var side = Direction.values()[face[3]];
            float x0 = face[0] * PX, y0 = face[1] * PX, z0 = face[2] * PX;
            int alpha = side == Direction.UP ? GLASS_TOP_ALPHA : GLASS_ALPHA;
            face(pose, buffer, side, x0, y0, z0, x0 + PX, y0 + PX, z0 + PX, ARGB.color(alpha, GLASS_RGB), light);
        }
    }

    private static boolean inBall(int x, int y, int z)
    {
        float dx = x + 0.5F - 8, dy = y + 0.5F - ReverseFieldFoldBlock.GLOBE_CENTER_Y, dz = z + 0.5F - 8;
        float radius = ReverseFieldFoldBlock.GLOBE_RADIUS;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    private static List<int[]> glassFaces()
    {
        var faces = new ArrayList<int[]>();
        for (int x = 0; x < 16; x++)
            for (int y = 0; y < 17; y++)
                for (int z = 0; z < 16; z++)
                {
                    if (!inBall(x, y, z))
                        continue;
                    for (var side : Direction.values())
                    {
                        // The foot covers the ball's underside
                        if (side == Direction.DOWN && y == 3)
                            continue;
                        if (!inBall(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ()))
                            faces.add(new int[] { x, y, z, side.ordinal() });
                    }
                }
        return List.copyOf(faces);
    }

    /**
     * The four corners of one side of a box, counter-clockwise seen from outside.
     */
    private static float[] corners(Direction side, float x0, float y0, float z0, float x1, float y1, float z1)
    {
        return switch (side)
        {
            case SOUTH -> new float[] { x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1 };
            case NORTH -> new float[] { x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0 };
            case WEST -> new float[] { x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1 };
            case EAST -> new float[] { x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0 };
            case UP -> new float[] { x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0 };
            case DOWN -> new float[] { x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1 };
        };
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Direction side, float x0, float y0, float z0, float x1, float y1, float z1, int color,
                             int light)
    {
        float[] c = corners(side, x0, y0, z0, x1, y1, z1);
        var normal = side.getUnitVec3i();
        for (int v = 0; v < 4; v++)
            buffer.addVertex(pose, c[v * 3], c[v * 3 + 1], c[v * 3 + 2])
                    .setColor(color)
                    .setUv(TEXEL, TEXEL)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, normal.getX(), normal.getY(), normal.getZ());
    }
}
