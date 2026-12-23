package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.shores.mark.BarqueHolds;
import net.voxelindustry.voidheart.common.world.shores.BarqueTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The tide in a Ferryman's barque's hold: the coast's starry dark laid as a sheet over the hold's floor, coming up through it as the coast's tide comes
 * in and sinking back as it goes out, with a fringe of foam where it laps against the sides and the stair.
 * <p>
 * The sheet is the coast's ({@link TideRender#TIDE}), opaque, writing depth and culling nothing, a little over the floor even as it first seeps up, and
 * laid over every column of the hold: shallower than a stair's lower half, it is hidden inside the stair, and the urn stands in it. The foam is entity
 * translucent a hair over it, taking the hold's light, wound to face up. Each barque in sight builds a quad per column and one of foam per edge it laps,
 * under a hundred quads, and nothing while the tide is out. Which columns it lies over, for the foam, is read from the blocks every couple of seconds.
 */
public final class BarqueHoldRender
{
    /** How far over the floor the sheet stands at least, so it never fights the flagstones as it seeps up. */
    private static final double LEAST_OVER = 0.04;
    private static final float  FOAM_LIFT  = 0.012F;
    /** How far in from what it laps against the foam reaches, and how strongly it shows there. */
    private static final double FOAM_DEPTH = 0.3;
    private static final int    FOAM_ALPHA = 200;
    /** How far off a hold may be and still be drawn, and how often its open floor is read again. */
    private static final double SEEN_FROM  = 96;
    private static final int    REREAD     = 40;

    private static final RenderType EDGE = RenderTypes.entityTranslucent(TideRender.EDGE_TEXTURE);

    private static final int[][] SIDES = { { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 } };

    private record Floor(Set<Long> open, long readAt)
    {
    }

    private static final Map<BlockPos, Floor> FLOORS = new HashMap<>();
    private static ClientLevel                floorsOf;

    private BarqueHoldRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(BarqueHoldRender::collectSubmits);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY || !ShoresClient.synced())
        {
            FLOORS.clear();
            floorsOf = null;
            return;
        }
        if (level != floorsOf)
        {
            FLOORS.clear();
            floorsOf = level;
        }
        var levelState = context.levelState();
        float partialTicks = levelState.worldPartialTicks;
        double depth = BarqueTide.depth(ShoresClient.times().tide(GameClock.exact(level.getGameTime(), partialTicks)));
        if (depth < BarqueTide.LEAST)
            return;
        Vec3 camera = levelState.cameraRenderState.pos;
        for (var hold : BarqueHolds.seen(level))
        {
            if (hold.box().getCenter().distanceToSqr(camera) > SEEN_FROM * SEEN_FROM)
                continue;
            draw(context, level, hold, Math.max(depth, LEAST_OVER), camera);
        }
    }

    private static void draw(LevelRenderContext context, ClientLevel level, BarqueHolds.Hold hold, double depth, Vec3 camera)
    {
        var open = open(level, hold);
        int floor = hold.floor();
        float top = (float) (floor + depth - camera.y);
        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        // Over every column of the hold: inside the stair's lower half it is hidden, and the urn stands in it
        collector.submitCustomGeometry(poseStack, TideRender.TIDE, (pose, buffer) ->
        {
            for (long key : hold.cells())
            {
                float x0 = (float) (BlockPos.getX(key) - camera.x), z0 = (float) (BlockPos.getZ(key) - camera.z);
                buffer.addVertex(pose, x0, top, z0);
                buffer.addVertex(pose, x0, top, z0 + 1);
                buffer.addVertex(pose, x0 + 1, top, z0 + 1);
                buffer.addVertex(pose, x0 + 1, top, z0);
            }
        });

        // Foam where it laps against the hull's sides and the stair, never round the urn's foot, which would ring it square
        long urn = BlockPos.asLong(hold.urn().getX(), floor, hold.urn().getZ());
        float foamY = top + FOAM_LIFT;
        collector.submitCustomGeometry(poseStack, EDGE, (pose, buffer) ->
        {
            for (long key : open)
            {
                int x = BlockPos.getX(key);
                int z = BlockPos.getZ(key);
                int raw = LightCoordsUtil.getLightCoords(level, new BlockPos(x, floor, z));
                int light = LightCoordsUtil.pack(Math.max(TideRender.FOAM_LIGHT, LightCoordsUtil.block(raw)), LightCoordsUtil.sky(raw));
                for (int[] side : SIDES)
                {
                    long beside = BlockPos.asLong(x + side[0], floor, z + side[1]);
                    if (beside != urn && !open.contains(beside))
                        foam(pose, buffer, x - camera.x, z - camera.z, side, foamY, light, x * 31 + z * 17);
                }
            }
        });
    }

    /** A band of foam along one side of a column, full where it laps and gone a little way in, wound to face up. */
    private static void foam(PoseStack.Pose pose, VertexConsumer buffer, double x, double z, int[] side, float y, int light, int seed)
    {
        // The band's rectangle in the column, and which of its corners lie on the side it laps
        double x0 = x, x1 = x + 1, z0 = z, z1 = z + 1;
        if (side[0] > 0)
            x0 = x1 - FOAM_DEPTH;
        else if (side[0] < 0)
            x1 = x0 + FOAM_DEPTH;
        else if (side[1] > 0)
            z0 = z1 - FOAM_DEPTH;
        else
            z1 = z0 + FOAM_DEPTH;
        float u0 = Math.floorMod(seed * 0x9E3779B1, 16) / 16F;
        int full = ARGB.color(FOAM_ALPHA, TideRender.FOAM_TINT);
        int none = ARGB.color(0, TideRender.FOAM_TINT);
        // Corners counter-clockwise seen from above: north-west, south-west, south-east, north-east
        double[][] corners = { { x0, z0 }, { x0, z1 }, { x1, z1 }, { x1, z0 } };
        for (double[] corner : corners)
        {
            boolean lapping = side[0] > 0 && corner[0] == x1 || side[0] < 0 && corner[0] == x0 || side[1] > 0 && corner[1] == z1 || side[1] < 0 && corner[1] == z0;
            double along = side[0] != 0 ? corner[1] - z : corner[0] - x;
            buffer.addVertex(pose, (float) corner[0], y, (float) corner[1])
                    .setColor(lapping ? full : none)
                    .setUv((float) (u0 + along), lapping ? 0 : 1)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, 0, 1, 0);
        }
    }

    /** The hold's columns its tide lies over, read again every couple of seconds so a block set or broken in it shows. */
    private static Set<Long> open(ClientLevel level, BarqueHolds.Hold hold)
    {
        long now = level.getGameTime();
        var kept = FLOORS.get(hold.urn());
        if (kept != null && now - kept.readAt() < REREAD && now >= kept.readAt())
            return kept.open();
        var open = new HashSet<Long>();
        var cursor = new BlockPos.MutableBlockPos();
        for (long key : hold.cells())
        {
            cursor.set(BlockPos.getX(key), hold.floor(), BlockPos.getZ(key));
            if (level.isLoaded(cursor) && BarqueHolds.tideLiesOver(level, cursor))
                open.add(key);
        }
        FLOORS.put(hold.urn(), new Floor(open, now));
        return open;
    }
}
