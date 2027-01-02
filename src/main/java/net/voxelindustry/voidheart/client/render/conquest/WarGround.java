package net.voxelindustry.voidheart.client.render.conquest;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteOrder;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** One world's land in small, worked out off the render thread, and what of it lies on the graphics card. */
public final class WarGround implements AutoCloseable
{
    private record Built(WarLand land, int[] mesh, int[] mist)
    {
    }

    private final CompletableFuture<Built> building;

    private @Nullable WarLand        land;
    private @Nullable GpuBuffer      mesh;
    private @Nullable GpuBuffer      mist;
    private @Nullable DynamicTexture cells;
    private int                      meshQuads;
    private int                      mistQuads;
    private @Nullable CompletableFuture<HaulRoots> digging;
    private @Nullable GpuBuffer      roots;
    private int                      rootQuads;

    WarGround(WorldSpec spec)
    {
        building = CompletableFuture.supplyAsync(() ->
        {
            var land = new WarLand(WorldPlan.of(spec));
            return new Built(land, land.voxels.mesh(), WarMist.mesh(land));
        }, Util.backgroundExecutor());
    }

    /** Null until it has been worked out. */
    @Nullable WarLand land()
    {
        if (land == null && building.isDone())
            land = building.join().land;
        return land;
    }

    /** No render pass may be open. */
    void upload()
    {
        if (land() == null || mesh != null)
            return;
        var built = building.join();
        mesh = buffer(built.mesh, "Conquest land");
        mist = buffer(built.mist, "Conquest mist");
        meshQuads = built.mesh.length / Voxels.INTS_PER_QUAD;
        mistQuads = built.mist.length / Voxels.INTS_PER_QUAD;
        cells = new DynamicTexture(() -> "Conquest cells", land.span, land.span, true);
        for (int z = 0; z < land.span; z++)
            for (int x = 0; x < land.span; x++)
                cells.getPixels().setPixel(x, z, 0xFF000000 | land.plan.owner(x, z) + 1 << 16 | Math.round(land.thirst[land.cell(x, z)] * 255) << 8
                        | Rent.byteAt(land.plan, x, z));
        cells.upload();
    }

    /** Digs out what hangs under the land, which shows only once it is hauled up. No render pass may be open. */
    void uploadRoots()
    {
        if (land() == null || roots != null)
            return;
        if (digging == null)
            digging = CompletableFuture.supplyAsync(() -> HaulRoots.of(land), Util.backgroundExecutor());
        if (!digging.isDone())
            return;
        var dug = digging.join().mesh();
        roots = buffer(dug, "Conquest roots");
        rootQuads = dug.length / Voxels.INTS_PER_QUAD;
    }

    /** As {@link HaulRoots#glows}, once they are dug out. */
    List<int[]> glows()
    {
        return roots == null ? List.of() : digging.join().glows();
    }

    @Nullable GpuBuffer roots()
    {
        return roots;
    }

    int rootQuads()
    {
        return rootQuads;
    }

    public static GpuBuffer buffer(int[] vertices, String name)
    {
        var data = MemoryUtil.memAlloc(vertices.length * Integer.BYTES).order(ByteOrder.LITTLE_ENDIAN);
        try
        {
            data.asIntBuffer().put(vertices);
            return RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, data);
        }
        finally
        {
            MemoryUtil.memFree(data);
        }
    }

    boolean ready()
    {
        return mesh != null;
    }

    GpuBuffer mesh()
    {
        return mesh;
    }

    GpuBuffer mist()
    {
        return mist;
    }

    DynamicTexture cells()
    {
        return cells;
    }

    int meshQuads()
    {
        return meshQuads;
    }

    int mistQuads()
    {
        return mistQuads;
    }

    @Override
    public void close()
    {
        if (mesh != null)
            mesh.close();
        if (mist != null)
            mist.close();
        if (cells != null)
            cells.close();
        if (roots != null)
            roots.close();
        roots = null;
        mesh = null;
        mist = null;
        cells = null;
    }
}
