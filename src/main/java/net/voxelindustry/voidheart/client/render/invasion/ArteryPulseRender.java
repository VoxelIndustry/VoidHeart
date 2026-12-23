package net.voxelindustry.voidheart.client.render.invasion;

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
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.invasion.ArterySide;
import net.voxelindustry.voidheart.common.invasion.BreachArteryBlock;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Mass pulsing home along the arteries: swellings of the cord, each a box a little bigger than the cord round it so the cord hides inside, sliding from
 * the nexus toward the breach one after another on a steady beat. Each client follows the cords itself from the nexuses the server names, block to block
 * by the side each length flows to, so a cut cord ends its pulses at the cut.
 */
public final class ArteryPulseRender
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/breach_artery.png");
    private static final RenderType TYPE    = RenderTypes.entitySolid(TEXTURE);

    // How fast a pulse runs, in blocks a tick, and how far apart they follow one another
    private static final double SPEED   = 0.2;
    private static final double SPACING = 14;
    // A swelling's length along the cord, its width and height, all in blocks, and how much it throbs as it goes
    private static final double LENGTH  = 0.8;
    private static final double WIDTH   = 0.62;
    private static final double HEIGHT  = 0.44;
    private static final double THROB   = 0.12;
    // How many blocks it takes to swell out of the nexus and to shrink into the flesh at the end
    private static final double EASE    = 1.5;
    // How far from the camera cords are followed and drawn, how often they are followed again, and the longest one followed
    private static final double DRAW_DISTANCE = 160;
    private static final int    RETRACE_TICKS = 20;
    private static final int    MAX_LENGTH    = 400;
    // How far up or down from the last length the next is looked for: a cord lies on its land's surface, which may step far between columns
    private static final int    MAX_STEP      = 24;

    private static final Map<BlockPos, List<BlockPos>> CHAINS = new HashMap<>();
    private static ClientLevel traced;
    private static long        tracedAt = Long.MIN_VALUE;

    private ArteryPulseRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ArteryPulseRender::collectSubmits);
        // Lets go of the level it followed cords in once the client leaves its world
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            CHAINS.clear();
            traced = null;
            tracedAt = Long.MIN_VALUE;
        }));
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || BreachSkiesClient.arteries().isEmpty())
        {
            CHAINS.clear();
            return;
        }
        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        double now = GameClock.exact(level.getGameTime(), levelState.worldPartialTicks);
        if (level != traced || Math.abs(level.getGameTime() - tracedAt) >= RETRACE_TICKS)
            retrace(level, camera);
        if (CHAINS.isEmpty())
            return;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            for (var entry : CHAINS.entrySet())
                drawChain(level, pose, buffer, camera, entry.getKey(), entry.getValue(), now);
        });
    }

    private static void retrace(ClientLevel level, Vec3 camera)
    {
        traced = level;
        tracedAt = level.getGameTime();
        CHAINS.clear();
        for (var nexus : BreachSkiesClient.arteries())
        {
            if (nexus.distToCenterSqr(camera) > (DRAW_DISTANCE + MAX_LENGTH / 2D) * (DRAW_DISTANCE + MAX_LENGTH / 2D))
                continue;
            var chain = follow(level, nexus);
            if (chain.size() >= 2)
                CHAINS.put(nexus, chain);
        }
    }

    /**
     * The cord from a nexus, length by length, as far as it lies unbroken and loaded.
     */
    public static List<BlockPos> follow(ClientLevel level, BlockPos nexus)
    {
        var chain = new ArrayList<BlockPos>();
        BlockPos current = null;
        for (var side : ArterySide.values())
        {
            current = arteryFrom(level, nexus.offset(side.dx(), 0, side.dz()), nexus);
            if (current != null)
                break;
        }
        while (current != null && chain.size() < MAX_LENGTH)
        {
            chain.add(current);
            var flow = level.getBlockState(current).getValue(BreachArteryBlock.FLOW);
            current = arteryFrom(level, current.offset(flow.dx(), 0, flow.dz()), current);
        }
        return chain;
    }

    /**
     * The length lying in a column near a height whose mass comes from a given column, if one does.
     */
    private static BlockPos arteryFrom(ClientLevel level, BlockPos near, BlockPos from)
    {
        if (!level.hasChunkAt(near))
            return null;
        // Nearest heights first, the cord most often keeping level
        for (int step = 0; step <= MAX_STEP * 2; step++)
        {
            int dy = (step & 1) == 0 ? step / 2 : -(step + 1) / 2;
            var pos = near.above(dy);
            if (level.isOutsideBuildHeight(pos))
                continue;
            var state = level.getBlockState(pos);
            if (!state.is(InvasionContent.BREACH_ARTERY))
                continue;
            var side = state.getValue(BreachArteryBlock.FROM);
            if (pos.getX() + side.dx() == from.getX() && pos.getZ() + side.dz() == from.getZ())
                return pos;
        }
        return null;
    }

    private static void drawChain(ClientLevel level, PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, BlockPos nexus, List<BlockPos> chain, double now)
    {
        int last = chain.size() - 1;
        // Each cord on a beat of its own
        double offset = Math.floorMod(nexus.asLong() * 0x9E3779B97F4A7C15L, 1000) / 1000D * SPACING;
        double lead = (now * SPEED + offset) % SPACING;
        for (double along = lead; along < last; along += SPACING)
        {
            int index = (int) Math.floor(along);
            double t = along - index;
            var a = chain.get(index);
            var b = chain.get(Math.min(last, index + 1));
            // Over a step it runs level to the edge, down or up the face the cord hangs on, and on level again, held out from the face by half
            // its length at its fullest throb, since it keeps lying along the way it runs, so it swells round the hanging cord rather than into the step
            double across = Math.sqrt((b.getX() - a.getX()) * (b.getX() - a.getX()) + (b.getZ() - a.getZ()) * (b.getZ() - a.getZ()));
            int rise = b.getY() - a.getY();
            double run = across + Math.abs(rise), s = t * run, edge = across / 2;
            double level0, y;
            if (s <= edge)
            {
                level0 = s / Math.max(across, 1e-6);
                y = a.getY();
            }
            else if (s <= edge + Math.abs(rise))
            {
                // Up or down the face, in the lower of the two columns
                level0 = 0.5 + (rise > 0 ? -1 : 1) * LENGTH / 2 * (1 + THROB) / Math.max(across, 1e-6);
                y = a.getY() + Math.signum(rise) * (s - edge);
            }
            else
            {
                level0 = (s - Math.abs(rise)) / Math.max(across, 1e-6);
                y = b.getY();
            }
            double x = a.getX() + 0.5 + (b.getX() - a.getX()) * level0;
            double z = a.getZ() + 0.5 + (b.getZ() - a.getZ()) * level0;
            if ((x - camera.x) * (x - camera.x) + (z - camera.z) * (z - camera.z) > DRAW_DISTANCE * DRAW_DISTANCE)
                continue;
            double grow = Math.min(1, Math.min(along / EASE, (last - along) / EASE));
            double throb = 1 + THROB * Math.sin(along * 1.7 + now * 0.25);
            double size = grow * throb;
            if (size <= 0.05)
                continue;
            // Turned the way it runs, aslant where the cord does
            double fx = b.getX() - a.getX(), fz = b.getZ() - a.getZ(), norm = Math.sqrt(fx * fx + fz * fz);
            if (norm == 0)
            {
                fx = 1;
                norm = 1;
            }
            fx /= norm;
            fz /= norm;
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(x, y + 0.5, z));
            box(pose, buffer, camera, x, y, z, fx, fz, LENGTH / 2 * size, WIDTH / 2 * size, HEIGHT * size, light);
        }
    }

    /**
     * A box with no bottom standing on a point, its length along (fx, fz), its faces wound counter-clockwise seen from outside, its top showing the
     * cord's top and its sides the cord's flank.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, double x, double y, double z, double fx, double fz, double halfLong,
            double halfWide, double height, int light)
    {
        // Across it, to its left as it runs
        double sx = fz, sz = -fx;
        float topU0 = 4 / 16F, topU1 = 12 / 16F, topV0 = 0, topV1 = 11 / 16F;
        // Its four corners at the ground: front left, front right, back right, back left
        double[][] at = {
                { x + fx * halfLong + sx * halfWide, z + fz * halfLong + sz * halfWide },
                { x + fx * halfLong - sx * halfWide, z + fz * halfLong - sz * halfWide },
                { x - fx * halfLong - sx * halfWide, z - fz * halfLong - sz * halfWide },
                { x - fx * halfLong + sx * halfWide, z - fz * halfLong + sz * halfWide } };
        float bottom = (float) (y - camera.y), top = (float) (y + height - camera.y);
        float[][] c = new float[4][];
        for (int i = 0; i < 4; i++)
            c[i] = new float[] { (float) (at[i][0] - camera.x), (float) (at[i][1] - camera.z) };
        // Top, counter-clockwise seen from above whichever way it is turned
        int[] order = clockwiseFromAbove(c) ? new int[] { 3, 2, 1, 0 } : new int[] { 0, 1, 2, 3 };
        float[][] uv = { { topU1, topV0 }, { topU0, topV0 }, { topU0, topV1 }, { topU1, topV1 } };
        for (int index : order)
            vertex(pose, buffer, light, 0, 1, 0, c[index][0], top, c[index][1], uv[index][0], uv[index][1]);
        // Each side, from one ground corner to the next, faced outward
        for (int i = 0; i < 4; i++)
        {
            var p = c[i];
            var q = c[(i + 1) % 4];
            float mx = (p[0] + q[0]) / 2 - (float) (x - camera.x), mz = (p[1] + q[1]) / 2 - (float) (z - camera.z);
            float length = (float) Math.sqrt(mx * mx + mz * mz);
            float nx = mx / length, nz = mz / length;
            // Seen from outside, right lies along up crossed with the outward normal
            float rx = nz, rz = -nx;
            boolean pRight = (p[0] - q[0]) * rx + (p[1] - q[1]) * rz > 0;
            var left = pRight ? q : p;
            var right = pRight ? p : q;
            vertex(pose, buffer, light, nx, 0, nz, left[0], bottom, left[1], 0, 1);
            vertex(pose, buffer, light, nx, 0, nz, right[0], bottom, right[1], 1, 1);
            vertex(pose, buffer, light, nx, 0, nz, right[0], top, right[1], 1, 11 / 16F);
            vertex(pose, buffer, light, nx, 0, nz, left[0], top, left[1], 0, 11 / 16F);
        }
    }

    /**
     * Whether corners taken in order turn clockwise seen from above, x east and z south.
     */
    private static boolean clockwiseFromAbove(float[][] c)
    {
        float area = 0;
        for (int i = 0; i < c.length; i++)
        {
            var p = c[i];
            var q = c[(i + 1) % c.length];
            area += p[0] * q[1] - q[0] * p[1];
        }
        // Vanilla's top face, west north to west south to east south to east north, has this sign negative
        return area > 0;
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float nx, float ny, float nz, float x, float y, float z, float u, float v)
    {
        buffer.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
