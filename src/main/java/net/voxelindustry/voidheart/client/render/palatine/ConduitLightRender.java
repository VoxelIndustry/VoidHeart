package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.world.palatine.ConduitLight;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;

/**
 * The conduits' slow light on the land: each drop falling down a conduit tube drawn as a soft glow round its core, additive and writing no depth,
 * submitted with the features so the tube's dark glass, drawn after them, lies over it and dims it. The horizon's conduits stay still.
 */
public final class ConduitLightRender
{
    /** How far from the camera tubes are drawn; the halls' fog has closed well before. */
    private static final double REACH = 320;
    /** How far out from the core's middle the glow lies: past the core's faces, inside the glass. */
    private static final float HALF = 1.3F;
    /** The drop's light, and how strongly it adds at its head before the glass dims it. */
    private static final int COLOR = 0x3FBF85;
    private static final float STRENGTH = 0.9F;
    /** Blocks between the rows a drop is drawn in, so its glow follows the fall-off. */
    private static final double ROW = 2;

    private static int drawn;

    private ConduitLightRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ConduitLightRender::collectSubmits);
    }

    /** How many drops were drawn last frame. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || level.dimension() != VoidPalatine.WORLD_KEY || !PalatineHorizon.known())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        double seconds = PalatineBreath.seconds(level.getGameTime(), minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        double reach = Math.min(REACH, minecraft.options.getEffectiveRenderDistance() * 16.0);
        int y = Mth.clamp(Mth.floor(camera.y), Palatine.MIN_Y, Palatine.MAX_Y);
        var drops = new ArrayList<double[]>();
        var pos = new BlockPos.MutableBlockPos();
        for (var tube : ConduitLight.tubesNear(PalatineHorizon.key(), camera.x, camera.z, reach))
        {
            double dx = tube.x() - camera.x;
            double dz = tube.z() - camera.z;
            // A node's hollow may have taken the bundle the frame drew, so only a tube the land holds glows
            if (dx * dx + dz * dz > reach * reach || !level.getBlockState(pos.set(ConduitLight.glassX(tube), y, ConduitLight.glassZ(tube))).is(PalatineContent.CONDUIT))
                continue;
            for (double head : ConduitLight.heads(tube, seconds))
                drops.add(new double[] { dx, dz, head - camera.y });
        }
        if (drops.isEmpty())
            return;
        drawn = drops.size();
        double floor = Palatine.MIN_Y - camera.y;
        double top = Palatine.MAX_Y + 1 - camera.y;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var drop : drops)
                drawDrop(pose, buffer, (float) drop[0], (float) drop[1], drop[2], floor, top);
        });
    }

    /** A drop as the four sides of a box round the core, in rows from under its head to the end of its tail, each row lit as the fall-off has it. */
    private static void drawDrop(PoseStack.Pose pose, VertexConsumer buffer, float x, float z, double head, double floor, double top)
    {
        double from = Math.max(head - ConduitLight.LEAD, floor);
        double to = Math.min(head + ConduitLight.TAIL, top);
        if (to <= from)
            return;
        double low = from;
        while (low < to)
        {
            // A row ends at the head, so the brightest light is drawn where it lies
            double high = Math.min(to, low < head && head < low + ROW ? head : low + ROW);
            int below = color(low - head);
            int above = color(high - head);
            side(pose, buffer, x - HALF, z - HALF, x + HALF, z - HALF, (float) low, (float) high, below, above);
            side(pose, buffer, x + HALF, z - HALF, x + HALF, z + HALF, (float) low, (float) high, below, above);
            side(pose, buffer, x + HALF, z + HALF, x - HALF, z + HALF, (float) low, (float) high, below, above);
            side(pose, buffer, x - HALF, z + HALF, x - HALF, z - HALF, (float) low, (float) high, below, above);
            low = high;
        }
    }

    private static int color(double aboveHead)
    {
        int alpha = Math.round((float) ConduitLight.glow(aboveHead) * STRENGTH * 255);
        return ARGB.color(alpha, ARGB.red(COLOR), ARGB.green(COLOR), ARGB.blue(COLOR));
    }

    private static void side(PoseStack.Pose pose, VertexConsumer buffer, float x0, float z0, float x1, float z1, float low, float high, int below, int above)
    {
        buffer.addVertex(pose, x0, low, z0).setColor(below);
        buffer.addVertex(pose, x1, low, z1).setColor(below);
        buffer.addVertex(pose, x1, high, z1).setColor(above);
        buffer.addVertex(pose, x0, high, z0).setColor(above);
    }
}
