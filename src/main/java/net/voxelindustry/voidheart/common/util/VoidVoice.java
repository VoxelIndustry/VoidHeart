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
 * is sent through {@link #sendUrgent}, and holds the void's lines back until it has been on screen long enough; the latest held line comes after.
 */
public final class VoidVoice
{
    public static final int COLOR = 0xB28FE0;

    /** How long an urgent message keeps the void's lines off the hotbar, about as long as the hotbar shows one at full strength. */
    public static final int HOLD_TICKS = 60;

    private static final Map<UUID, Long>      HELD_UNTIL = new HashMap<>();
    private static final Map<UUID, Component> PENDING    = new HashMap<>();

    private VoidVoice()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(VoidVoice::flush);
        ServerPlayerEvents.LEAVE.register(VoidVoice::onLeave);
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
        var line = line(key, args);
        if (isHeld(player))
            PENDING.put(player.getUUID(), line);
        else
            player.sendOverlayMessage(line);
    }

    /**
     * Shows a message that must not be covered, holding the void's lines back for {@link #HOLD_TICKS}.
     */
    public static void sendUrgent(ServerPlayer player, Component message)
    {
        player.sendOverlayMessage(message);
        HELD_UNTIL.put(player.getUUID(), (long) player.level().getServer().getTickCount() + HOLD_TICKS);
    }

    private static boolean isHeld(ServerPlayer player)
    {
        var until = HELD_UNTIL.get(player.getUUID());
        return until != null && player.level().getServer().getTickCount() < until;
    }

    private static void flush(MinecraftServer server)
    {
        if (PENDING.isEmpty())
            return;
        var iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null)
                iterator.remove();
            else if (!isHeld(player))
            {
                player.sendOverlayMessage(entry.getValue());
                iterator.remove();
            }
        }
    }

    private static void onLeave(ServerPlayer player)
    {
        HELD_UNTIL.remove(player.getUUID());
        PENDING.remove(player.getUUID());
    }

    public static void clear()
    {
        HELD_UNTIL.clear();
        PENDING.clear();
    }
}
