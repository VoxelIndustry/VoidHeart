package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartPipelines;
import net.voxelindustry.voidheart.client.shores.ShoresClient;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tide of nothing over the strand: a sheet of the void's starry dark a block and a half deep, laid from the strand's edge to the tide's line, with a
 * face along its front and a skirt down its seaward edge. A broken fringe of foam marks the front and crests roll back out to sea over the surface behind
 * it. Its front wanders by a few waves of noise, so it never comes in as a ruled line.
 * <p>
 * The sheet uses its own copy of the end portal's pipeline, {@code shores_tide.fsh}, opaque and writing depth, culling nothing so it shows from under the
 * surface too; the foam is entity translucent, lifted a hair over the surface and taking the world's light. Each frame rebuilds a quad of sheet, two of
 * foam and two faces per block of coast within {@link #REACH} of the camera, a few hundred in all, and nothing while the tide is out.
 */
public final class TideRender
{
    /** How far along the coast either side of the camera the tide is drawn, and how far inland of the tide zone the camera may be. */
    public static final int    REACH           = 160;
    public static final double SURFACE         = ShoresTide.SURFACE;
    private static final double FRONT_FOOT     = ShoresTerrain.STRAND_TOP + 1;
    private static final double SKIRT_FOOT     = ShoresTerrain.STRAND_TOP - 4;
    /** How far the front wanders either side of the tide's line once it has come a little way in, in blocks. */
    private static final double WANDER         = 1.4;
    private static final double WANDER_FULL_AT = 4;
    private static final double FOAM_LIFT      = 0.012;
    /** How deep the fringe and the crests behind it run seaward from the front, and how fast the crests roll out, in blocks per tick. */
    private static final double EDGE_DEPTH     = 1;
    private static final double CREST_DEPTH    = 5;
    private static final double CREST_SPEED    = 0.03;
    /** Blocks one tile of the crest texture covers along the front's depth. */
    private static final double CREST_TILE     = 2;
    private static final int    EDGE_ALPHA     = 235;
    /** The least block light the foam takes, so the dusk doesn't grey it into the dark it lies on. */
    public static final int     FOAM_LIGHT     = 9;
    private static final int    CREST_ALPHA    = 200;
    /** A cool cast on the foam, so the dusk's warm light leaves it bone white rather than sand. */
    public static final int     FOAM_TINT      = 0xD4D8F4;
    /** How far inland of the strand's edge the shoreline is searched for, past the seaward slack. */
    private static final int    SHORE_SEARCH   = 12;
    private static final int    NO_LAND        = Integer.MIN_VALUE;

    public static final Identifier EDGE_TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_surf_edge.png");
    public static final Identifier CREST_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/environment/shores_surf.png");

    private static final RenderPipeline TIDE_PIPELINE = VoidHeartPipelines.register(RenderPipeline.builder(RenderPipelines.END_PORTAL_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/shores_tide"))
            .withVertexShader(Identifier.fromNamespaceAndPath(MODID, "core/shores_tide"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, "core/shores_tide"))
            .withCull(false)
            .build());

    /** The tide's sheet, positions only, opaque and unculled; the Ferryman's current is drawn in it too. */
    public static final RenderType TIDE = RenderType.create(MODID + "_shores_tide", RenderSetup.builder(TIDE_PIPELINE)
            .withTexture("Sampler0", AbstractEndPortalRenderer.END_SKY_LOCATION)
            .withTexture("Sampler1", AbstractEndPortalRenderer.END_PORTAL_LOCATION)
            .createRenderSetup());

    /** The block z of each column's seaward-most land on the strand's top, or {@link #NO_LAND}, found once its chunk is loaded. */
    private static final Int2IntOpenHashMap  SHORES   = new Int2IntOpenHashMap();
    /** When each column was looked at, looked at again a while later, since its blocks may only just be coming in, or be mined or placed. */
    private static final Int2LongOpenHashMap LOOKED   = new Int2LongOpenHashMap();
    private static final int                 NO_SHORE_RETRY = 40;
    private static final int                 SHORE_REFRESH  = 20;
    private static ClientLevel               shoresOf;

    private TideRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(TideRender::collectSubmits);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(TideRender::forget));
    }

    private static void forget()
    {
        SHORES.clear();
        LOOKED.clear();
        shoresOf = null;
    }

    /** How far inland the tide's front stands over a column, its line wandering by noise. */
    public static double front(double time, double x)
    {
        double line = ShoresTide.line(time);
        double wander = Math.sin(x * 0.21 + time * 0.013) * 0.6 + Math.sin(x * 0.077 - time * 0.021) * 0.9 + Math.sin(x * 0.43 + time * 0.05) * 0.35;
        return line + WANDER * wander * Math.min(1, line / WANDER_FULL_AT);
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY)
        {
            if (shoresOf != null)
                forget();
            return;
        }
        if (level != shoresOf)
        {
            forget();
            shoresOf = level;
        }
        var levelState = context.levelState();
        float partialTicks = levelState.worldPartialTicks;
        double time = ShoresClient.times().tide(GameClock.exact(level.getGameTime(), partialTicks));
        if (!ShoresClient.synced() || ShoresTide.line(time) <= 0)
            return;
        Vec3 camera = levelState.cameraRenderState.pos;
        if (-camera.z > ShoresTide.REACH + REACH)
            return;

        int from = (int) Math.floor(camera.x) - REACH;
        int to = (int) Math.floor(camera.x) + REACH;
        int[] seaward = new int[to - from + 1];
        double[] fronts = new double[to - from + 2];
        for (int x = from; x <= to; x++)
            seaward[x - from] = shoreZ(level, x);
        for (int x = from; x <= to + 1; x++)
            fronts[x - from] = -front(time, x);

        var poseStack = context.poseStack();
        var collector = context.submitNodeCollector();
        collector.submitCustomGeometry(poseStack, TIDE, (pose, buffer) ->
        {
            for (int x = from; x <= to; x++)
            {
                int shore = seaward[x - from];
                if (shore == NO_LAND)
                    continue;
                double zSea = shore + 1;
                double front0 = Math.min(fronts[x - from], zSea);
                double front1 = Math.min(fronts[x - from + 1], zSea);
                if (front0 >= zSea && front1 >= zSea)
                    continue;
                float x0 = (float) (x - camera.x);
                float x1 = (float) (x + 1 - camera.x);
                float top = (float) (SURFACE - camera.y);
                float foot = (float) (FRONT_FOOT - camera.y);
                float skirt = (float) (SKIRT_FOOT - camera.y);
                float sea = (float) (zSea - camera.z);
                float f0 = (float) (front0 - camera.z);
                float f1 = (float) (front1 - camera.z);
                plain(pose, buffer, x0, top, f0, x1, top, f1, x1, top, sea, x0, top, sea);
                plain(pose, buffer, x0, foot, f0, x1, foot, f1, x1, top, f1, x0, top, f0);
                plain(pose, buffer, x0, skirt, sea, x0, top, sea, x1, top, sea, x1, skirt, sea);
            }
        });

        double scroll = GameClock.exact(level.getGameTime(), partialTicks) * CREST_SPEED / CREST_TILE % 1;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CREST_TEXTURE), (pose, buffer) ->
                foam(pose, buffer, level, camera, from, to, seaward, fronts, CREST_DEPTH, CREST_TILE, -scroll, CREST_ALPHA));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(EDGE_TEXTURE), (pose, buffer) ->
                foam(pose, buffer, level, camera, from, to, seaward, fronts, EDGE_DEPTH, EDGE_DEPTH, 0, EDGE_ALPHA));
    }

    /** A band of foam on the surface from the front seaward, its alpha fading out toward its back, each column's tile shifted so it never lines up. */
    private static void foam(PoseStack.Pose pose, VertexConsumer buffer, ClientLevel level, Vec3 camera, int from, int to, int[] seaward, double[] fronts,
                             double depth, double tile, double scroll, int alpha)
    {
        float y = (float) (SURFACE + FOAM_LIFT - camera.y);
        for (int x = from; x <= to; x++)
        {
            int shore = seaward[x - from];
            if (shore == NO_LAND)
                continue;
            double zSea = shore + 1;
            double front0 = Math.min(fronts[x - from], zSea);
            double front1 = Math.min(fronts[x - from + 1], zSea);
            if (front0 >= zSea && front1 >= zSea)
                continue;
            double back0 = Math.min(front0 + depth, zSea);
            double back1 = Math.min(front1 + depth, zSea);
            int light = LightCoordsUtil.getLightCoords(level, BlockPos.containing(x, SURFACE, front0));
            light = LightCoordsUtil.pack(Math.max(FOAM_LIGHT, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));
            float u0 = (Math.floorMod(x * 0x9E3779B1, 16)) / 16F;
            float vShift = (float) (scroll + Math.floorMod(x * 0x7F4A7C15, 7) / 7.0);
            float x0 = (float) (x - camera.x);
            float x1 = (float) (x + 1 - camera.x);
            int near = ARGB.color(alpha, FOAM_TINT);
            int far0 = ARGB.color((int) (alpha * (1 - (back0 - front0) / depth)), FOAM_TINT);
            int far1 = ARGB.color((int) (alpha * (1 - (back1 - front1) / depth)), FOAM_TINT);
            vertex(pose, buffer, x0, y, (float) (front0 - camera.z), u0, vShift, near, light);
            vertex(pose, buffer, x0, y, (float) (back0 - camera.z), u0, (float) (vShift + (back0 - front0) / tile), far0, light);
            vertex(pose, buffer, x1, y, (float) (back1 - camera.z), u0 + 1, (float) (vShift + (back1 - front1) / tile), far1, light);
            vertex(pose, buffer, x1, y, (float) (front1 - camera.z), u0 + 1, vShift, near, light);
        }
    }

    private static void plain(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
                              float z2, float x3, float y3, float z3)
    {
        buffer.addVertex(pose, x0, y0, z0);
        buffer.addVertex(pose, x1, y1, z1);
        buffer.addVertex(pose, x2, y2, z2);
        buffer.addVertex(pose, x3, y3, z3);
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

    /**
     * The block z of a column's seaward-most land on the strand's top, or {@link #NO_LAND} where the strand gives out or its chunk isn't there yet.
     */
    private static int shoreZ(ClientLevel level, int x)
    {
        long now = level.getGameTime();
        if (LOOKED.containsKey(x))
        {
            int known = SHORES.get(x);
            if (now - LOOKED.get(x) < (known == NO_LAND ? NO_SHORE_RETRY : SHORE_REFRESH))
                return known;
        }
        int seaward = ShoresTide.SHORE_SLACK;
        int inland = -SHORE_SEARCH;
        if (!level.hasChunk(x >> 4, seaward >> 4) || !level.hasChunk(x >> 4, inland >> 4))
            return NO_LAND;
        var pos = new BlockPos.MutableBlockPos(x, ShoresTerrain.STRAND_TOP, 0);
        int found = NO_LAND;
        for (int z = seaward; z >= inland; z--)
        {
            if (!level.getBlockState(pos.setZ(z)).isAir())
            {
                found = z;
                break;
            }
        }
        SHORES.put(x, found);
        LOOKED.put(x, now);
        return found;
    }
}
