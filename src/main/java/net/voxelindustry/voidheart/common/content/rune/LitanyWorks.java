package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.depths.BuddedBell;

import java.util.ArrayList;
import java.util.List;

/**
 * What a litany goes on doing after its cast: a ridge rising, a count running down. Each is ticked once a server tick until it says it is done, and all are
 * dropped when the server stops, so nothing a litany leaves outlives a restart but the blocks it already set.
 */
public final class LitanyWorks
{
    /** A litany's work under way. */
    public interface Work
    {
        /** @return whether it goes on */
        boolean tick();
    }

    private static final List<Work> RUNNING = new ArrayList<>();

    private LitanyWorks()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(LitanyWorks::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server ->
        {
            RUNNING.clear();
            TreantRootingLitany.forgetAll();
            TallymansCountLitany.forgetAll();
            BuddedBell.forgetAll();
        });
    }

    public static void start(Work work)
    {
        RUNNING.add(work);
    }

    private static void tick(MinecraftServer server)
    {
        if (RUNNING.isEmpty())
            return;
        // A work may start another while ticking, which waits for the next tick
        for (var work : List.copyOf(RUNNING))
        {
            if (!work.tick())
                RUNNING.remove(work);
        }
    }
}
