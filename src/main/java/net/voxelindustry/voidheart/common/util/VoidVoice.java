package net.voxelindustry.voidheart.common.util;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The void speaking to a player over their hotbar, in its own faint violet italics. A message that must be read, such as a connection about to close,
 * is sent through {@link #sendUrgent}, and holds the void's lines back until it has been on screen long enough; the latest held line comes after
 * ({@link VoiceQueue}).
 */
public final class VoidVoice
{
    public static final int COLOR = 0xB28FE0;

    /** How long an urgent message keeps the void's lines off the hotbar, about as long as the hotbar shows one at full strength. */
    public static final int HOLD_TICKS = 60;

    private static final Map<UUID, VoiceQueue<Component>> QUEUES = new HashMap<>();

    private VoidVoice()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(VoidVoice::flush);
        ServerPlayerEvents.LEAVE.register(player -> QUEUES.remove(player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clear());
    }

    public static Component line(String key, Object... args)
    {
        return Component.translatable(key, args).withColor(COLOR).withStyle(style -> style.withItalic(true));
    }

    /**
     * Whispers a line to the player now, or once the urgent message on their hotbar has been read.
     */
    public static void whisper(ServerPlayer player, String key, Object... args)
    {
        var queue = QUEUES.get(player.getUUID());
        var line = line(key, args);
        if (queue != null)
            line = queue.offer(line, now(player));
        if (line != null)
            player.sendOverlayMessage(line);
    }

    /**
     * Shows a message that must not be covered, holding the void's lines back for {@link #HOLD_TICKS}.
     */
    public static void sendUrgent(ServerPlayer player, Component message)
    {
        player.sendOverlayMessage(message);
        QUEUES.computeIfAbsent(player.getUUID(), id -> new VoiceQueue<>()).hold(now(player), HOLD_TICKS);
    }

    private static long now(ServerPlayer player)
    {
        return player.level().getServer().getTickCount();
    }

    private static void flush(MinecraftServer server)
    {
        if (QUEUES.isEmpty())
            return;
        long now = server.getTickCount();
        var iterator = QUEUES.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null)
            {
                iterator.remove();
                continue;
            }
            var line = entry.getValue().flush(now);
            if (line != null)
                player.sendOverlayMessage(line);
            if (entry.getValue().isIdle(now))
                iterator.remove();
        }
    }

    public static void clear()
    {
        QUEUES.clear();
    }
}
