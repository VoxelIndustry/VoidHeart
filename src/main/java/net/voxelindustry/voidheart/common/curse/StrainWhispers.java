package net.voxelindustry.voidheart.common.curse;

import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.util.VoidVoice;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tells each player, in the void's voice, when their corruption nears what they bear, passes it and falls back under ({@link StrainSense}). The gauge
 * stays hidden: only crossing a line is heard. A player first seen this session is placed silently.
 */
public final class StrainWhispers
{
    private static final Map<UUID, StrainSense.Stage> STAGES = new HashMap<>();

    private StrainWhispers()
    {
    }

    public static void sense(ServerPlayer player)
    {
        if (player.isSpectator())
            return;
        int level = Corruption.get(player);
        int tolerance = Curses.tolerance(player);
        var last = STAGES.get(player.getUUID());
        if (last == null)
        {
            STAGES.put(player.getUUID(), StrainSense.stage(level, tolerance));
            return;
        }

        var now = StrainSense.settle(last, level, tolerance);
        STAGES.put(player.getUUID(), now);
        var key = StrainSense.whisper(last, now);
        if (key != null)
            VoidVoice.whisper(player, key);
    }

    public static void onLeave(ServerPlayer player)
    {
        STAGES.remove(player.getUUID());
    }

    public static void clear()
    {
        STAGES.clear();
    }
}
