package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeRootBlock;
import net.voxelindustry.voidheart.common.content.glebe.SickleSight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The glebe looked over with a sickle in hand, traced where it ends: a line along the outer edge of its cells with a low curtain of light standing on it,
 * teal round the strain first planted, gold round each patch of its sports with a gold sheet laid over them, and rose, twice as tall, where it meets a
 * rival's ground.
 * <p>
 * Drawn through {@link VoidHeartRenderTypes#MARKER}, blended without writing depth, so the hues hold by day and the leaves that hide a line leave its
 * curtain. Lines float a little off the ground, wall or ceiling the cells keep to, and no two edges share a plane. It is laid out again only as the server
 * sends it or every half second while blocks may change; a frame copies two quads an edge and one a sport's cell, a few hundred for a glebe grown to its
 * full reach.
 */
public final class GlebeOutlineRender
{
    private static final int   PLANTED     = 0x36C5B0;
    private static final int   SPORT       = 0xF4D670;
    private static final int   RIVAL       = 0xEF8A98;
    private static final int   LINE_ALPHA  = 230;
    private static final int   VEIL_ALPHA  = 120;
    private static final int   SHEET_ALPHA = 75;
    private static final float LINE        = 0.07F;
    private static final float LIFT        = 0.04F;
    private static final float VEIL        = 0.35F;
    private static final float RIVAL_VEIL  = 0.7F;
    /** How far off its ground a sport's sheet lies, over most of its leaves. */
    private static final float SHEET       = 0.42F;
    /** Ticks it takes to come and to go. */
    private static final int   FADE        = 6;
    private static final int   LAY_AGAIN   = 10;

    /** One stretch of an edge, from a middle point: along it, into the cell, and off the surface. */
    private record Edge(Vec3 middle, Vec3 along, Vec3 inward, Vec3 off, int colour, float veil)
    {
    }

    /** The sheet over one cell of a sport: its middle, and half of it along either side. */
    private record Sheet(Vec3 middle, Vec3 across, Vec3 along)
    {
    }

    private static List<SickleSight.Spot> spots = List.of();
    private static List<Sheet>            sheets = List.of();
    private static List<Edge>             edges = List.of();
    private static boolean                shown;
    private static int                    light;
    private static int                    lastLight;
    private static int                    sinceLaid;

    private GlebeOutlineRender()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(SickleSight.Seen.TYPE, (seen, context) ->
        {
            shown = !seen.spots().isEmpty();
            // What was looked over stays to fade out
            if (shown)
            {
                spots = seen.spots();
                sinceLaid = LAY_AGAIN;
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(GlebeOutlineRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(GlebeOutlineRender::collectSubmits);
    }

    public static void clear()
    {
        spots = List.of();
        edges = List.of();
        sheets = List.of();
        shown = false;
        light = lastLight = 0;
    }

    /** How many stretches of edge are drawn, for game tests. */
    public static int edgeCount()
    {
        return light == 0 ? 0 : edges.size();
    }

    /** How many cells of sports are laid in gold, for game tests. */
    public static int sheetCount()
    {
        return light == 0 ? 0 : sheets.size();
    }

    private static void tick(Minecraft minecraft)
    {
        lastLight = light;
        light = Math.clamp(light + (shown ? 1 : -1), 0, FADE);
        if (minecraft.level == null || !shown || ++sinceLaid < LAY_AGAIN)
            return;
        sinceLaid = 0;
        lay(minecraft.level, spots);
    }

    private static void lay(ClientLevel level, List<SickleSight.Spot> spots)
    {
        Map<Long, SickleSight.Spot> byPosition = new HashMap<>();
        for (var spot : spots)
            byPosition.put(spot.position(), spot);
        edges = new ArrayList<>();
        sheets = new ArrayList<>();
        for (var spot : spots)
        {
            var pos = BlockPos.of(spot.position());
            var state = level.getBlockState(pos);
            if (!GlebeContent.isCell(state))
                continue;
            if (state.getBlock() instanceof GlebeCreeperBlock)
            {
                for (var wall : GlebeCreeperBlock.CLINGS)
                    if (state.getValue(GlebeCreeperBlock.FACES.get(wall)))
                        trace(byPosition, spot, pos, wall, wall.getOpposite(), false);
            }
            // A root fills the ground, so its glebe is traced over it
            else if (state.getBlock() instanceof GlebeRootBlock)
                trace(byPosition, spot, pos, Direction.UP, Direction.UP, true);
            // A stalk's column is traced round its foot alone, and again where a sport took it over higher up
            else if (!(byPosition.get(pos.below().asLong()) instanceof SickleSight.Spot under) || spot.sport() && !under.sport())
                trace(byPosition, spot, pos, Direction.DOWN, Direction.UP, true);
        }
    }

    /**
     * Traces the sides of one cell where its patch ends, on the face of its block it keeps to.
     *
     * @param off   which way is off that surface
     * @param steps whether its ground may step up or down between cells
     */
    private static void trace(Map<Long, SickleSight.Spot> spots, SickleSight.Spot spot, BlockPos pos, Direction face, Direction off, boolean steps)
    {
        var middle = Vec3.atCenterOf(pos).add(face.getUnitVec3().scale(0.5)).add(off.getUnitVec3().scale(LIFT));
        if (spot.sport())
        {
            var across = (off.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST).getUnitVec3().scale(0.5);
            sheets.add(new Sheet(middle.add(off.getUnitVec3().scale(SHEET)), across, across.cross(off.getUnitVec3())));
        }
        for (var side : Direction.values())
        {
            if (side.getAxis() == off.getAxis())
                continue;
            var beside = beside(spots, pos, side, steps);
            if (beside != null && beside.sport() == spot.sport())
                continue;
            // Where a sport meets the strain it came from, only the sport's side is drawn
            if (beside != null && !spot.sport())
                continue;
            boolean contested = beside == null && spot.meetsRival(side);
            var out = side.getUnitVec3();
            var along = out.cross(off.getUnitVec3());
            edges.add(new Edge(middle.add(out.scale(0.5)), along.scale(0.5), out.scale(-LINE), off.getUnitVec3(),
                    contested ? RIVAL : spot.sport() ? SPORT : PLANTED, contested ? RIVAL_VEIL : VEIL));
        }
    }

    /** The glebe's cell beside another, a step up or down included on the ground. */
    private static SickleSight.Spot beside(Map<Long, SickleSight.Spot> spots, BlockPos pos, Direction side, boolean steps)
    {
        var beside = pos.relative(side);
        var spot = spots.get(beside.asLong());
        if (spot != null || !steps)
            return spot;
        spot = spots.get(beside.above().asLong());
        return spot != null ? spot : spots.get(beside.below().asLong());
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        if (light == 0 && lastLight == 0 || edges.isEmpty())
            return;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float lit = (lastLight + (light - lastLight) * partial) / FADE;
        var camera = context.levelState().cameraRenderState.pos;
        var drawn = edges;
        var laid = sheets;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.MARKER, (pose, buffer) ->
        {
            for (var edge : drawn)
                draw(pose, buffer, edge, camera, lit);
            int gold = ARGB.color((int) (SHEET_ALPHA * lit), SPORT);
            for (var sheet : laid)
            {
                var at = sheet.middle.subtract(camera);
                vertex(pose, buffer, at.subtract(sheet.across).subtract(sheet.along), gold);
                vertex(pose, buffer, at.add(sheet.across).subtract(sheet.along), gold);
                vertex(pose, buffer, at.add(sheet.across).add(sheet.along), gold);
                vertex(pose, buffer, at.subtract(sheet.across).add(sheet.along), gold);
            }
        });
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Edge edge, Vec3 camera, float lit)
    {
        int line = ARGB.color((int) (LINE_ALPHA * lit), edge.colour);
        int veil = ARGB.color((int) (VEIL_ALPHA * lit), edge.colour);
        int clear = ARGB.color(0, edge.colour);
        var from = edge.middle.subtract(edge.along).subtract(camera);
        var to = edge.middle.add(edge.along).subtract(camera);
        vertex(pose, buffer, from, line);
        vertex(pose, buffer, to, line);
        vertex(pose, buffer, to.add(edge.inward), line);
        vertex(pose, buffer, from.add(edge.inward), line);

        var rise = edge.off.scale(edge.veil);
        vertex(pose, buffer, from, veil);
        vertex(pose, buffer, to, veil);
        vertex(pose, buffer, to.add(rise), clear);
        vertex(pose, buffer, from.add(rise), clear);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, int colour)
    {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour);
    }
}
