package net.voxelindustry.voidheart.client.render.conquest.last;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.render.conquest.WarGround;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** The last scene's hall as built for one player, its back set with a globe for each world they hauled. It is laid off the render thread, then kept until closed. */
public final class LastHall implements AutoCloseable
{
    final List<Integer>                    hues;
    private final CompletableFuture<int[]> laying;
    private @Nullable GpuBuffer            built;
    private int                            quads;

    /** @param hues of its globes, the first world hauled first */
    public LastHall(List<Integer> hues)
    {
        this.hues = List.copyOf(hues);
        laying = CompletableFuture.supplyAsync(() -> HallMesh.of(HallPlan.lay(hues.size())), Util.backgroundExecutor());
    }

    public boolean ready()
    {
        return laying.isDone();
    }

    /** No render pass may be open. */
    boolean upload()
    {
        if (built != null)
            return true;
        if (!laying.isDone())
            return false;
        var laid = laying.join();
        built = WarGround.buffer(laid, "Last hall");
        quads = laid.length / HallMesh.PER_QUAD;
        return true;
    }

    @Nullable GpuBuffer built()
    {
        return built;
    }

    int quads()
    {
        return quads;
    }

    @Override
    public void close()
    {
        if (built != null)
            built.close();
        built = null;
    }
}
