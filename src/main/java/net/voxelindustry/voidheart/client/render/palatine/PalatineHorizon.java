package net.voxelindustry.voidheart.client.render.palatine;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicGpuDataStorage;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.palatine.PalatineAbyssClient;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.client.palatine.PalatineFlaresClient;
import net.voxelindustry.voidheart.common.world.palatine.HorizonForm;
import net.voxelindustry.voidheart.common.world.palatine.HorizonKey;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineAbyss;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatineSeat;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.compat.iris.IrisCompat;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The halls beyond the loaded land, out to {@link #RADIUS} blocks: each cell's {@link HorizonForm} built off the render
 * thread from the key the server sends, nearest first and coarser further off, uploaded a few a frame and drawn as black
 * masses with green lines in a haze of their own, coming in where the loaded land is wholly fogged. The Seat stands beyond
 * them all on its bearing, and the abyss glows faintly behind everything. The halls' breath runs over their lines and the Seat's as it does over the land's.
 * <p>
 * Under a shader pack nothing is drawn, since the pack may not run this pipeline; that path is unverified.
 */
public final class PalatineHorizon
{
    /** How far out cells are drawn, from the camera to their nearest edge. */
    public static final int RADIUS = 4096;
    /** Cells nearer than these, to their nearest edge, are drawn at the finest and the middle scale; further, at the coarsest. */
    private static final int FINE_WITHIN = 1200;
    private static final int MIDDLE_WITHIN = 2400;
    /** A cell keeps its scale until the camera is this much past the line, so walking along one doesn't rebuild it back and forth. */
    private static final int HYSTERESIS = 96;
    private static final int UPLOADS_PER_FRAME = 4;
    private static final int BUILDERS = 2;
    /** Builds queued at once beyond those running, so the nearest wanted cells are always the next to go. */
    private static final int QUEUED = 2;

    /** Blocks over which the haze thickens past the land, and the most of it; the Seat keeps more of itself. */
    private static final float HAZE_LENGTH = 3200;
    private static final float HAZE_MOST = 0.6F;
    private static final float SEAT_HAZE = 0.2F;
    /** Blocks past the land over which the lines come in. */
    private static final float LINE_RAMP = 128;
    /** The horizon's depth matches the terrain's own this share of the far plane off, past every loaded block, and falls as one over distance from there. */
    private static final float DEPTH_MATCHED = 0.5F;
    /** Half the abyss's box round the camera, past the furthest of the Seat, so it lies behind everything. */
    private static final float BACKDROP_SIZE = 60_000;

    private static final int FRAME_UBO_SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4().putVec4().get() + BreathPass.FLARES_SIZE;
    private static final int DRAW_UBO_SIZE = new Std140SizeCalculator().putVec4().putVec4().get();

    private static final Map<NodePos, CellMesh> MESHES = new HashMap<>();
    private static final Map<NodePos, Integer> BUILDING = new HashMap<>();
    private static final ConcurrentLinkedQueue<Built> BUILT = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger EPOCH = new AtomicInteger();
    private static final ExecutorService BUILDER = Executors.newFixedThreadPool(BUILDERS, task ->
    {
        var thread = new Thread(task, "VoidHeart halls horizon");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private static volatile boolean known;
    private static volatile long key;
    /** Set by tests to capture the same view without the horizon, or without its cells. */
    private static boolean hidden;
    private static boolean cellsHidden;

    private static @Nullable DynamicGpuDataStorageMapped<FrameData> frameUbos;
    private static @Nullable DynamicGpuDataStorageMapped<DrawData> drawUbos;
    private static @Nullable Fixed seat;
    private static long seatKey;
    private static @Nullable Fixed backdrop;

    private static final List<RenderPass.Draw<GpuBufferSlice[]>> FRAME_DRAWS = new ArrayList<>();
    private static GpuBufferSlice @Nullable [] frameDrawSlices;
    private static @Nullable GpuBufferSlice frameSlice;
    private static @Nullable GpuBuffer frameIndexBuffer;
    private static @Nullable IndexType frameIndexType;

    private static int drawnCells;
    private static int drawnQuads;

    /** A cell's mesh at a scale; a cell with nothing to draw, or that failed to build, is held with no buffer so it isn't asked for again every frame. */
    private record CellMesh(int scale, int quadCount, @Nullable GpuBuffer vertices)
    {
        void close()
        {
            if (vertices != null)
                vertices.close();
        }
    }

    private record Fixed(int quadCount, GpuBuffer vertices)
    {
    }

    private record Built(int epoch, long key, NodePos node, int scale, @Nullable ByteBuffer vertices, int quadCount)
    {
    }

    private record FrameData(Matrix4fc view, float depthMatched, float sphericalEnd, float cylindricalEnd, float cameraY, Vector4f fog,
                             float murk, float[] breath, List<PalatineFlaresClient.Flare> flares) implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            var builder = Std140Builder.intoBuffer(buffer)
                    .putMat4f(view)
                    .putVec4(depthMatched, sphericalEnd, cylindricalEnd, 0)
                    .putVec4(HAZE_LENGTH, HAZE_MOST, LINE_RAMP, cameraY)
                    .putVec4(fog.x(), fog.y(), fog.z(), murk)
                    .putVec4(breath[0], breath[1], breath[2], breath[3])
                    .putVec4((float) PalatineBreath.SWELL, (float) PalatineBreath.EBB, PalatineBreath.LIFT, PalatineBreath.FLARE);
            BreathPass.putFlares(builder, flares);
        }
    }

    private record DrawData(float x, float y, float z, float unit, float aheadX, float aheadZ, float kind, float haze)
            implements DynamicGpuDataStorage.DynamicGpuData
    {
        @Override
        public void write(ByteBuffer buffer)
        {
            Std140Builder.intoBuffer(buffer).putVec4(x, y, z, unit).putVec4(aheadX, aheadZ, kind, haze);
        }
    }

    /** What the horizon holds and drew last frame, for tests. */
    public record Stats(boolean known, int cells, int building, int drawnCells, int drawnQuads)
    {
    }

    private PalatineHorizon()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(HorizonKey.Sync.TYPE, (payload, context) ->
        {
            if (payload.known() && known && key == payload.key())
                return;
            clear();
            known = payload.known();
            key = payload.key();
        });
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckSync.Mended.TYPE, (payload, context) ->
        {
            net.voxelindustry.voidheart.common.world.palatine.HorizonForm.mended(payload.ids());
            if (known && !payload.ids().isEmpty())
                dropCells();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PalatineHorizon::clear));
    }

    /** Whether the client knows what the halls are planned from, and so is in them. */
    public static boolean known()
    {
        return known;
    }

    /** What the halls are planned from, once {@link #known}. */
    public static long key()
    {
        return key;
    }

    public static void hide(boolean hide)
    {
        hidden = hide;
    }

    public static void hideCells(boolean hide)
    {
        cellsHidden = hide;
    }

    public static Stats stats()
    {
        return new Stats(known, MESHES.size(), BUILDING.size(), drawnCells, drawnQuads);
    }

    /** Forgets the key and every cell, dropping builds still running. Render thread only. */
    public static void clear()
    {
        known = false;
        dropCells();
    }

    /** Forgets every cell, dropping builds still running, but keeps the key, so the horizon is raised again once it may be shown. Render thread only. */
    private static void dropCells()
    {
        EPOCH.incrementAndGet();
        for (var mesh : MESHES.values())
            mesh.close();
        MESHES.clear();
        BUILDING.clear();
        Built built;
        while ((built = BUILT.poll()) != null)
        {
            if (built.vertices() != null)
                MemoryUtil.memFree(built.vertices());
        }
        if (seat != null)
        {
            seat.vertices().close();
            seat = null;
        }
        FRAME_DRAWS.clear();
    }

    private static boolean shown()
    {
        var level = Minecraft.getInstance().level;
        return known && level != null && level.dimension() == VoidPalatine.WORLD_KEY && !IrisCompat.shaderPackInUse();
    }

    /** Takes in finished cells, asks for the next and writes this frame's uniforms. No render pass may be open. */
    public static void prepare(CameraRenderState camera)
    {
        FRAME_DRAWS.clear();
        drawnCells = 0;
        drawnQuads = 0;
        BreathPass.landReach(0, 0);
        if (!shown())
        {
            // Only the cells: under a shader pack turned on in the halls the key is still wanted by the conduits and the breath, and by the horizon once it's off
            if (!MESHES.isEmpty() || !BUILDING.isEmpty())
                dropCells();
            return;
        }
        upload();
        var fog = camera.fogData;
        // Where the loaded land is wholly fogged, as vanilla's fog works it out
        float sphericalEnd = fog.environmentalEnd;
        float cylindricalEnd = fog.renderDistanceEnd;
        BreathPass.landReach(sphericalEnd, cylindricalEnd);
        if (hidden)
            return;

        double cameraX = camera.pos.x;
        double cameraY = camera.pos.y;
        double cameraZ = camera.pos.z;
        float landReach = Math.min(sphericalEnd, cylindricalEnd);
        // Sunk deep enough into the abyss, the murk has swallowed every cell and the Seat: they are kept as they are for the way back up
        float murk = PalatineAbyss.horizonMurk(PalatineAbyssClient.sunk());
        boolean swallowed = murk >= 1;

        if (!swallowed)
        {
            var wanted = wantedCells(cameraX, cameraZ, landReach);
            for (var iterator = MESHES.entrySet().iterator(); iterator.hasNext(); )
            {
                var entry = iterator.next();
                if (!wanted.containsKey(entry.getKey()))
                {
                    entry.getValue().close();
                    iterator.remove();
                }
            }
            requestBuilds(wanted, cameraX, cameraZ);
        }

        if (frameUbos == null || drawUbos == null)
        {
            frameUbos = new DynamicGpuDataStorageMapped<>("Halls horizon frame UBO", FRAME_UBO_SIZE, GpuBuffer.USAGE_UNIFORM, 2);
            drawUbos = new DynamicGpuDataStorageMapped<>("Halls horizon draw UBO", DRAW_UBO_SIZE, GpuBuffer.USAGE_UNIFORM, 1024);
        }
        frameUbos.endFrame();
        drawUbos.endFrame();

        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double breath = PalatineBreathClient.cameraPhase(cameraX, cameraZ, partialTick);
        // Outside the halls, where the horizon is never drawn, a phase midway between two waves keeps everything still
        frameSlice = frameUbos.writeData(new FrameData(camera.viewRotationMatrix, DEPTH_MATCHED * camera.depthFar, sphericalEnd, cylindricalEnd,
                (float) cameraY, fog.color, murk, BreathPass.travel(Double.isNaN(breath) ? 0.5 : breath),
                PalatineFlaresClient.now(cameraX, cameraY, cameraZ, partialTick)));

        var sides = sidePlanes(camera.projectionMatrix, camera.viewRotationMatrix);
        var drawData = new ArrayList<DrawData>();
        var buffers = new ArrayList<GpuBuffer>();
        var counts = new ArrayList<Integer>();
        // Nearest first, so what a nearer cell hides of a further one fails the depth test before it is shaded
        var inView = new ArrayList<NodePos>();
        if (!swallowed && !cellsHidden)
        {
            float y0 = (float) (Palatine.MIN_Y - HorizonForm.EXTENT - cameraY);
            float y1 = (float) (Palatine.MAX_Y + 1 + HorizonForm.EXTENT - cameraY);
            for (var node : MESHES.keySet())
            {
                float x = (float) (node.minX() - cameraX);
                float z = (float) (node.minZ() - cameraZ);
                if (inside(sides, x, y0, z, x + Palatine.PITCH, y1, z + Palatine.PITCH))
                    inView.add(node);
            }
            inView.sort(Comparator.comparingDouble(node -> nearest(node, cameraX, cameraZ)));
        }
        for (var node : inView)
        {
            var mesh = MESHES.get(node);
            if (mesh.vertices() == null)
                continue;
            drawData.add(new DrawData((float) (node.minX() - cameraX), (float) -cameraY, (float) (node.minZ() - cameraZ), 1, 0, 1, 0, 0));
            buffers.add(mesh.vertices());
            counts.add(mesh.quadCount());
            drawnCells++;
            drawnQuads += mesh.quadCount();
        }

        if (!swallowed)
        {
            var seatMesh = seat();
            double bearing = PalatineSeat.bearing(key);
            float aheadX = (float) Math.sin(bearing);
            float aheadZ = (float) -Math.cos(bearing);
            drawData.add(new DrawData(aheadX * PalatineSeat.DISTANCE, (float) -cameraY, aheadZ * PalatineSeat.DISTANCE, PalatineSeat.UNIT, aheadX, aheadZ, 1,
                    SEAT_HAZE));
            buffers.add(seatMesh.vertices());
            counts.add(seatMesh.quadCount());
        }

        var backdropMesh = backdrop();
        drawData.add(new DrawData(0, 0, 0, BACKDROP_SIZE, 0, 1, 2, 0));
        buffers.add(backdropMesh.vertices());
        counts.add(backdropMesh.quadCount());

        frameDrawSlices = drawUbos.writeData(drawData.toArray(DrawData[]::new));
        int largest = 0;
        for (int i = 0; i < buffers.size(); i++)
        {
            int index = i;
            int indexCount = counts.get(i) * 6;
            largest = Math.max(largest, indexCount);
            FRAME_DRAWS.add(new RenderPass.Draw<>(0, buffers.get(i), null, null, 0, indexCount, 0,
                    (slices, uploader) -> uploader.setUniform(HorizonPipeline.DRAW_UNIFORM, slices[index])));
        }
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        frameIndexBuffer = indices.getBuffer(largest);
        frameIndexType = indices.type();
    }

    /** Draws what {@link #prepare} laid out into the open solid pass. */
    public static void draw(RenderPass renderPass)
    {
        if (FRAME_DRAWS.isEmpty() || frameIndexBuffer == null || frameSlice == null || frameDrawSlices == null)
            return;
        renderPass.pushDebugGroup(() -> "Halls horizon");
        renderPass.setPipeline(RenderSystem.getCompiledPipeline(HorizonPipeline.PIPELINE));
        renderPass.setUniform(HorizonPipeline.FRAME_UNIFORM, frameSlice);
        renderPass.drawMultipleIndexed(FRAME_DRAWS, frameIndexBuffer, frameIndexType, List.of(HorizonPipeline.DRAW_UNIFORM), frameDrawSlices);
        renderPass.popDebugGroup();
        FRAME_DRAWS.clear();
    }

    /** Every cell within reach not wholly inside the loaded land, with the scale it should be drawn at. */
    private static Map<NodePos, Integer> wantedCells(double cameraX, double cameraZ, float landReach)
    {
        var wanted = new HashMap<NodePos, Integer>();
        int lowI = Palatine.nodeOf((int) Math.floor(cameraX) - RADIUS);
        int highI = Palatine.nodeOf((int) Math.floor(cameraX) + RADIUS);
        int lowJ = Palatine.nodeOf((int) Math.floor(cameraZ) - RADIUS);
        int highJ = Palatine.nodeOf((int) Math.floor(cameraZ) + RADIUS);
        for (int i = lowI; i <= highI; i++)
        {
            for (int j = lowJ; j <= highJ; j++)
            {
                var node = new NodePos(i, j);
                double near = nearest(node, cameraX, cameraZ);
                double farX = Math.max(Math.abs(node.minX() - cameraX), Math.abs(node.maxX() + 1 - cameraX));
                double farZ = Math.max(Math.abs(node.minZ() - cameraZ), Math.abs(node.maxZ() + 1 - cameraZ));
                if (near > RADIUS || Math.max(farX, farZ) < landReach)
                    continue;
                wanted.put(node, scaleFor(near, MESHES.get(node)));
            }
        }
        return wanted;
    }

    /** How far the camera stands from the nearest column of a cell. */
    private static double nearest(NodePos node, double cameraX, double cameraZ)
    {
        double nearX = Math.clamp(cameraX, node.minX(), node.maxX() + 1) - cameraX;
        double nearZ = Math.clamp(cameraZ, node.minZ(), node.maxZ() + 1) - cameraZ;
        return Math.sqrt(nearX * nearX + nearZ * nearZ);
    }

    private static int scaleFor(double near, @Nullable CellMesh held)
    {
        int scale = near < FINE_WITHIN ? 4 : near < MIDDLE_WITHIN ? 8 : 16;
        if (held == null || held.scale() == scale)
            return scale;
        // Keep what is held while the camera is still near the line between two scales
        int line = Math.min(held.scale(), scale) == 4 ? FINE_WITHIN : MIDDLE_WITHIN;
        return Math.abs(near - line) < HYSTERESIS ? held.scale() : scale;
    }

    private static void requestBuilds(Map<NodePos, Integer> wanted, double cameraX, double cameraZ)
    {
        if (BUILDING.size() >= BUILDERS + QUEUED)
            return;
        var missing = new ArrayList<NodePos>();
        for (var entry : wanted.entrySet())
        {
            var held = MESHES.get(entry.getKey());
            if ((held == null || held.scale() != entry.getValue()) && !BUILDING.containsKey(entry.getKey()))
                missing.add(entry.getKey());
        }
        missing.sort(Comparator.comparingDouble(node -> sq(node.centreX() - cameraX) + sq(node.centreZ() - cameraZ)));
        int epoch = EPOCH.get();
        long buildKey = key;
        for (var node : missing)
        {
            if (BUILDING.size() >= BUILDERS + QUEUED)
                break;
            int scale = wanted.get(node);
            BUILDING.put(node, scale);
            BUILDER.execute(() -> BUILT.add(build(epoch, buildKey, node, scale)));
        }
    }

    private static Built build(int epoch, long buildKey, NodePos node, int scale)
    {
        if (epoch != EPOCH.get())
            return new Built(epoch, buildKey, node, scale, null, 0);
        try
        {
            var form = HorizonForm.form(buildKey, node, scale);
            if (form.quadCount() == 0)
                return new Built(epoch, buildKey, node, scale, null, 0);
            return new Built(epoch, buildKey, node, scale, vertices(form.quads(), form.quadCount()), form.quadCount());
        }
        catch (RuntimeException e)
        {
            VoidHeart.LOGGER.log(java.util.logging.Level.SEVERE, "Could not raise the horizon cell at " + node, e);
            return new Built(epoch, buildKey, node, scale, null, 0);
        }
    }

    private static void upload()
    {
        for (int uploaded = 0; uploaded < UPLOADS_PER_FRAME; )
        {
            var built = BUILT.poll();
            if (built == null)
                return;
            if (built.epoch() != EPOCH.get() || built.key() != key)
            {
                if (built.vertices() != null)
                    MemoryUtil.memFree(built.vertices());
                continue;
            }
            BUILDING.remove(built.node());
            var old = MESHES.remove(built.node());
            if (old != null)
                old.close();
            if (built.vertices() == null)
            {
                // Nothing to draw, or it failed: held empty at its scale, so it is neither drawn nor built again until its scale changes
                MESHES.put(built.node(), new CellMesh(built.scale(), 0, null));
                continue;
            }
            try
            {
                if (built.quadCount() > 0)
                {
                    var buffer = RenderSystem.getDevice().createBuffer(() -> "Halls horizon " + built.node(), GpuBuffer.USAGE_VERTEX, built.vertices());
                    MESHES.put(built.node(), new CellMesh(built.scale(), built.quadCount(), buffer));
                }
            } finally
            {
                MemoryUtil.memFree(built.vertices());
            }
            uploaded++;
        }
    }

    private static Fixed seat()
    {
        if (seat == null || seatKey != key)
        {
            if (seat != null)
                seat.vertices().close();
            int[] quads = PalatineSeat.quads();
            int count = quads.length / HorizonForm.STRIDE;
            seat = upload("Halls horizon seat", vertices(quads, count), count);
            seatKey = key;
        }
        return seat;
    }

    private static Fixed backdrop()
    {
        if (backdrop == null)
        {
            int[] quads = {
                    0, -1, -1, -1, 1, -1, 1, 0,
                    1, -1, 1, -1, 1, 1, 1, 0,
                    2, -1, -1, -1, 1, 1, -1, 0,
                    3, -1, -1, 1, 1, 1, 1, 0,
                    4, -1, -1, -1, -1, 1, 1, 0,
                    5, 1, -1, -1, 1, 1, 1, 0 };
            backdrop = upload("Halls horizon abyss", vertices(quads, 6), 6);
        }
        return backdrop;
    }

    private static Fixed upload(String label, ByteBuffer vertices, int quadCount)
    {
        try
        {
            return new Fixed(quadCount, RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, vertices));
        } finally
        {
            MemoryUtil.memFree(vertices);
        }
    }

    /** Four corners a quad, each its position, face, light step and which corner of the quad it is, laid out by {@link HorizonPipeline#VERTEX_FORMAT}. */
    static ByteBuffer vertices(int[] quads, int quadCount)
    {
        var buffer = MemoryUtil.memAlloc(quadCount * 4 * HorizonPipeline.VERTEX_BYTES);
        for (int q = 0; q < quadCount; q++)
        {
            int at = q * HorizonForm.STRIDE;
            int face = quads[at];
            int x0 = quads[at + 1], y0 = quads[at + 2], z0 = quads[at + 3];
            int x1 = quads[at + 4], y1 = quads[at + 5], z1 = quads[at + 6];
            byte light = (byte) Math.round(quads[at + 7] * 255F / HorizonForm.GLOW_LEVELS);
            switch (face)
            {
                case 0, 1 ->
                {
                    corner(buffer, x0, y0, z0, face, light, 0, 0);
                    corner(buffer, x1, y0, z0, face, light, 1, 0);
                    corner(buffer, x1, y0, z1, face, light, 1, 1);
                    corner(buffer, x0, y0, z1, face, light, 0, 1);
                }
                case 2, 3 ->
                {
                    corner(buffer, x0, y0, z0, face, light, 0, 0);
                    corner(buffer, x1, y0, z0, face, light, 1, 0);
                    corner(buffer, x1, y1, z0, face, light, 1, 1);
                    corner(buffer, x0, y1, z0, face, light, 0, 1);
                }
                default ->
                {
                    corner(buffer, x0, y0, z0, face, light, 0, 0);
                    corner(buffer, x0, y1, z0, face, light, 1, 0);
                    corner(buffer, x0, y1, z1, face, light, 1, 1);
                    corner(buffer, x0, y0, z1, face, light, 0, 1);
                }
            }
        }
        return buffer.flip();
    }

    private static void corner(ByteBuffer buffer, int x, int y, int z, int face, byte light, int u, int v)
    {
        buffer.putShort((short) x).putShort((short) y).putShort((short) z).putShort((short) face);
        buffer.put(light).put((byte) (u * 255)).put((byte) (v * 255)).put((byte) -1);
    }

    /** The view's four side planes, left, right, bottom and top, each pointing inward; near and far are left out, since cells lie past the far plane. */
    private static float[][] sidePlanes(Matrix4fc projection, Matrix4fc view)
    {
        var m = new Matrix4f(projection).mul(view);
        float[][] planes = new float[4][];
        planes[0] = new float[] { m.m03() + m.m00(), m.m13() + m.m10(), m.m23() + m.m20(), m.m33() + m.m30() };
        planes[1] = new float[] { m.m03() - m.m00(), m.m13() - m.m10(), m.m23() - m.m20(), m.m33() - m.m30() };
        planes[2] = new float[] { m.m03() + m.m01(), m.m13() + m.m11(), m.m23() + m.m21(), m.m33() + m.m31() };
        planes[3] = new float[] { m.m03() - m.m01(), m.m13() - m.m11(), m.m23() - m.m21(), m.m33() - m.m31() };
        return planes;
    }

    private static boolean inside(float[][] planes, float x0, float y0, float z0, float x1, float y1, float z1)
    {
        for (var plane : planes)
        {
            float x = plane[0] >= 0 ? x1 : x0;
            float y = plane[1] >= 0 ? y1 : y0;
            float z = plane[2] >= 0 ? z1 : z0;
            if (plane[0] * x + plane[1] * y + plane[2] * z + plane[3] < 0)
                return false;
        }
        return true;
    }

    private static double sq(double value)
    {
        return value * value;
    }
}
