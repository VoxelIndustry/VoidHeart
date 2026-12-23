package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.HashMap;
import java.util.Map;

/**
 * The Ferryman's hall's own tide: the coast's starry dark laid half a block deep over its hall's open floor from each side wall in to where its front
 * stands, with a face along each front, a fringe of foam on it and crests rolling in behind. The slabs, stairs and dais stand out of it, so it is only
 * laid over open floor, which is read from the blocks every couple of seconds and kept.
 * <p>
 * The sheet is the coast's ({@link TideRender#TIDE}), opaque, writing depth and culling nothing; the foam is entity translucent a hair over it, taking the
 * hall's light, wound to face up. Where the two fronts meet the sheets split at the middle and the foam fades out. Each frame builds a quad for each run of
 * fully covered floor and each part covered cell per row and side, a face per front and a few quads of foam per row, up to a couple of thousand quads at
 * high water, and nothing while it is out.
 */
public final class HallTideRender
{
    /** How far over the sheet the foam floats, the crest band behind the fronts and the fringe on them, in blocks. */
    private static final float  FOAM_LIFT   = 0.012F;
    private static final double CREST_DEPTH = 3;
    private static final double CREST_TILE  = 2;
    private static final double CREST_SPEED = 0.03;
    private static final double EDGE_DEPTH  = 1;
    private static final int    CREST_ALPHA = 170;
    private static final int    EDGE_ALPHA  = 235;
    /** How far off a Ferryman's hall may be and still be drawn, and how often its open floor is read again. */
    private static final double SEEN_FROM   = 96;
    private static final int    REREAD      = 40;

    private static final RenderType CREST = RenderTypes.entityTranslucent(TideRender.CREST_TEXTURE);
    private static final RenderType EDGE  = RenderTypes.entityTranslucent(TideRender.EDGE_TEXTURE);

    /** A hall's open floor, a cell for each block across and along it, true where the tide lies over it. */
    private record Floor(boolean[] open, long readAt)
    {
    }

    private static final Map<BlockPos, Floor> FLOORS = new HashMap<>();
    private static ClientLevel                floorsOf;

    private HallTideRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(HallTideRender::collectSubmits);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(HallTideRender::forget));
    }

    private static void forget()
    {
        FLOORS.clear();
        floorsOf = null;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
        {
            if (floorsOf != null)
                forget();
            return;
        }
        if (level != floorsOf)
        {
            forget();
            floorsOf = level;
        }
        var levelState = context.levelState();
        Vec3 camera = levelState.cameraRenderState.pos;
        for (var ferryman : level.getEntitiesOfClass(Ferryman.class, new AABB(camera, camera).inflate(SEEN_FROM)))
        {
            long age = ferryman.tideAge();
            if (age >= 0 && ferryman.tideLevel() > 0)
                draw(context, level, ferryman, age, levelState.worldPartialTicks, camera);
        }
    }

    private static void draw(LevelRenderContext context, ClientLevel level, Ferryman ferryman, long age, float partialTicks, Vec3 camera)
    {
        var low = ferryman.hallLow();
        var high = ferryman.hallHigh();
        int width = high.getX() + 1 - low.getX(), length = high.getZ() + 1 - low.getZ();
        if (width <= 0 || length <= 0)
            return;
        boolean[] open = floor(level, low, width, length);
        int broken = ferryman.broken();

        // Each front at each edge between rows, split at the middle where they meet
        double[] west = new double[length + 1], east = new double[length + 1];
        boolean[] met = new boolean[length + 1];
        for (int edge = 0; edge <= length; edge++)
        {
            double z = low.getZ() + edge;
            west[edge] = Math.min(width, FerrymanTide.front(age, partialTicks, broken, z, -1));
            east[edge] = Math.min(width, FerrymanTide.front(age, partialTicks, broken, z, 1));
            if (west[edge] + east[edge] >= width)
            {
                met[edge] = true;
                west[edge] = east[edge] = width / 2.0;
            }
        }

        var sides = new Side[] { new Side(low.getX(), 1, west), new Side(high.getX() + 1, -1, east) };
        float floorY = (float) (low.getY() - camera.y);
        float top = (float) (low.getY() + FerrymanTide.DEPTH - camera.y);
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        collector.submitCustomGeometry(poseStack, TideRender.TIDE, (pose, buffer) ->
        {
            for (var side : sides)
                for (int row = 0; row < length; row++)
                    sheet(pose, buffer, side, row, open, width, low, camera, top, floorY, met);
        });

        double scroll = GameClock.exact(level.getGameTime(), partialTicks) * CREST_SPEED / CREST_TILE % 1;
        int[] lights = new int[length];
        for (int row = 0; row < length; row++)
        {
            int light = LightCoordsUtil.getLightCoords(level, new BlockPos(low.getX() + width / 2, low.getY() + 1, low.getZ() + row));
            lights[row] = LightCoordsUtil.pack(Math.max(TideRender.FOAM_LIGHT, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));
        }
        float foamY = top + FOAM_LIFT;
        collector.submitCustomGeometry(poseStack, CREST, (pose, buffer) ->
        {
            for (var side : sides)
                for (int row = 0; row < length; row++)
                    foam(pose, buffer, side, row, open, width, low, camera, foamY, met, CREST_DEPTH, CREST_TILE, -scroll, CREST_ALPHA, lights[row]);
        });
        collector.submitCustomGeometry(poseStack, EDGE, (pose, buffer) ->
        {
            for (var side : sides)
                for (int row = 0; row < length; row++)
                    foam(pose, buffer, side, row, open, width, low, camera, foamY + FOAM_LIFT, met, EDGE_DEPTH, EDGE_DEPTH, 0, EDGE_ALPHA, lights[row]);
        });
    }

    /** One side wall's tide: its inner face's x, which way inward runs in x, and its front's distance in at each edge between rows. */
    private record Side(double wall, int inward, double[] fronts)
    {
        float x(double in, Vec3 camera)
        {
            return (float) (wall + inward * in - camera.x);
        }

        /** The column of the hall that a cell so many in from this wall is. */
        int column(int cell, int width)
        {
            return inward > 0 ? cell : width - 1 - cell;
        }
    }

    /** A row's sheet on one side: one quad over each run of fully covered open cells, one over each part covered one, and a face along its front. */
    private static void sheet(PoseStack.Pose pose, VertexConsumer buffer, Side side, int row, boolean[] open, int width, BlockPos low, Vec3 camera,
                              float top, float floorY, boolean[] met)
    {
        double f0 = side.fronts()[row], f1 = side.fronts()[row + 1];
        double reach = Math.max(f0, f1);
        if (reach <= 0)
            return;
        float z0 = (float) (low.getZ() + row - camera.z), z1 = z0 + 1;
        int cells = Math.min(width, (int) Math.ceil(reach));
        int runFrom = -1;
        for (int cell = 0; cell <= cells; cell++)
        {
            boolean inside = cell < cells && open[row * width + side.column(cell, width)];
            double a0 = inside ? Math.clamp(f0 - cell, 0, 1) : 0, a1 = inside ? Math.clamp(f1 - cell, 0, 1) : 0;
            boolean full = inside && a0 >= 1 && a1 >= 1;
            if (full && runFrom < 0)
                runFrom = cell;
            if (!full && runFrom >= 0)
            {
                face(pose, buffer, side.x(runFrom, camera), side.x(cell, camera), side.x(cell, camera), side.x(runFrom, camera), z0, z1, top);
                runFrom = -1;
            }
            if (inside && !full && (a0 > 0 || a1 > 0))
                face(pose, buffer, side.x(cell, camera), side.x(cell + a0, camera), side.x(cell + a1, camera), side.x(cell, camera), z0, z1, top);
        }
        // Its front's face, down to the floor: where it runs into a slab, stair or the dais the block hides it
        if (!met[row] || !met[row + 1])
        {
            float x0 = side.x(f0, camera), x1 = side.x(f1, camera);
            buffer.addVertex(pose, x0, floorY, z0);
            buffer.addVertex(pose, x1, floorY, z1);
            buffer.addVertex(pose, x1, top, z1);
            buffer.addVertex(pose, x0, top, z0);
        }
    }

    /** A flat quad at a height, its near edge at z0 running from x0a to x0b and its far one at z1 from x1a to x1b. */
    private static void face(PoseStack.Pose pose, VertexConsumer buffer, float x0a, float x0b, float x1b, float x1a, float z0, float z1, float y)
    {
        buffer.addVertex(pose, x0a, y, z0);
        buffer.addVertex(pose, x0b, y, z0);
        buffer.addVertex(pose, x1b, y, z1);
        buffer.addVertex(pose, x1a, y, z1);
    }

    /**
     * A band of foam on one side's row from its front back toward its wall, fading out toward its back and where the two fronts meet, laid only over open
     * cells and each row's tile shifted so the rows never line up.
     */
    private static void foam(PoseStack.Pose pose, VertexConsumer buffer, Side side, int row, boolean[] open, int width, BlockPos low, Vec3 camera,
                             float y, boolean[] met, double depth, double tile, double scroll, int alpha, int light)
    {
        if (met[row] && met[row + 1])
            return;
        double f0 = side.fronts()[row], f1 = side.fronts()[row + 1];
        if (f0 <= 0 && f1 <= 0)
            return;
        int z = low.getZ() + row;
        float z0 = (float) (z - camera.z), z1 = z0 + 1;
        float u0 = Math.floorMod(z * 0x9E3779B1, 16) / 16F;
        double shift = scroll + Math.floorMod(z * 0x7F4A7C15, 7) / 7.0;
        float fade0 = met[row] ? 0 : 1, fade1 = met[row + 1] ? 0 : 1;
        int from = Math.max(0, (int) Math.floor(Math.min(f0, f1) - depth)), to = Math.min(width, (int) Math.ceil(Math.max(f0, f1)));
        for (int cell = from; cell < to; cell++)
        {
            if (!open[row * width + side.column(cell, width)])
                continue;
            // The band's back and front at each edge, cut to this cell
            double back0 = Math.clamp(f0 - depth, cell, cell + 1), front0 = Math.clamp(f0, cell, cell + 1);
            double back1 = Math.clamp(f1 - depth, cell, cell + 1), front1 = Math.clamp(f1, cell, cell + 1);
            if (front0 <= back0 && front1 <= back1)
                continue;
            int frontColor0 = color(alpha, fade0, f0, front0, depth), backColor0 = color(alpha, fade0, f0, back0, depth);
            int frontColor1 = color(alpha, fade1, f1, front1, depth), backColor1 = color(alpha, fade1, f1, back1, depth);
            float vFront0 = (float) (shift + (f0 - front0) / tile), vBack0 = (float) (shift + (f0 - back0) / tile);
            float vFront1 = (float) (shift + (f1 - front1) / tile), vBack1 = (float) (shift + (f1 - back1) / tile);
            float xBack0 = side.x(back0, camera), xFront0 = side.x(front0, camera);
            float xBack1 = side.x(back1, camera), xFront1 = side.x(front1, camera);
            // Wound to face up seen from above: the east side, running inward toward the west, goes round from its front instead
            if (side.inward() < 0)
            {
                vertex(pose, buffer, xBack0, y, z0, u0, vBack0, backColor0, light);
                vertex(pose, buffer, xFront0, y, z0, u0, vFront0, frontColor0, light);
                vertex(pose, buffer, xFront1, y, z1, u0 + 1, vFront1, frontColor1, light);
                vertex(pose, buffer, xBack1, y, z1, u0 + 1, vBack1, backColor1, light);
            }
            else
            {
                vertex(pose, buffer, xBack0, y, z0, u0, vBack0, backColor0, light);
                vertex(pose, buffer, xBack1, y, z1, u0 + 1, vBack1, backColor1, light);
                vertex(pose, buffer, xFront1, y, z1, u0 + 1, vFront1, frontColor1, light);
                vertex(pose, buffer, xFront0, y, z0, u0, vFront0, frontColor0, light);
            }
        }
    }

    /** Foam's colour at a distance in from the wall, full at the front and gone at the band's back. */
    private static int color(int alpha, float fade, double front, double at, double depth)
    {
        double into = Math.clamp((front - at) / depth, 0, 1);
        return ARGB.color((int) (alpha * fade * (1 - into)), TideRender.FOAM_TINT);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light)
    {
        buffer.addVertex(pose, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0, 1, 0);
    }

    /** Its hall's open floor, read again every couple of seconds so blood pooling or a block broken shows. */
    private static boolean[] floor(ClientLevel level, BlockPos low, int width, int length)
    {
        long now = level.getGameTime();
        var kept = FLOORS.get(low);
        if (kept != null && kept.open().length == width * length && now - kept.readAt() < REREAD && now >= kept.readAt())
            return kept.open();
        boolean[] open = new boolean[width * length];
        var cursor = new BlockPos.MutableBlockPos();
        for (int row = 0; row < length; row++)
            for (int column = 0; column < width; column++)
                open[row * width + column] = Ferryman.tideLiesOver(level, cursor.set(low.getX() + column, low.getY(), low.getZ() + row));
        FLOORS.put(low, new Floor(open, now));
        return open;
    }
}
