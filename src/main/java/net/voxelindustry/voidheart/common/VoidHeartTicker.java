package net.voxelindustry.voidheart.common;

import com.google.common.collect.Multimap;
import com.google.common.collect.MultimapBuilder;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;

public class VoidHeartTicker
{
    private final static Multimap<Integer, Runnable> delayedTasks = MultimapBuilder.treeKeys().arrayListValues().build();

    public static void tickServer(MinecraftServer server)
    {
        if (delayedTasks.isEmpty())
            return;

        // Due tasks are taken out before any runs, since a task may schedule others, as loading a chunk does through its load event
        var dueDelays = new ArrayList<Integer>();
        for (var delay : delayedTasks.keySet())
        {
            if (delay > server.getTickCount())
                break;
            dueDelays.add(delay);
        }
        var due = new ArrayList<Runnable>();
        for (var delay : dueDelays)
            due.addAll(delayedTasks.removeAll(delay));

        for (var task : due)
            task.run();
    }

    public static void addDelayedTask(MinecraftServer server, int delay, Runnable runnable)
    {
        delayedTasks.put(server.getTickCount() + delay, runnable);
    }
}
