package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.curse.Corruption;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a Scoured rune leaves on a player it reaches: for a while their corruption rises more slowly, as a ward would hold it. Asked by {@link Corruption}
 * only while corruption rises.
 */
public final class ScouredTaint
{
    private static final Map<UUID, Long> SLOWED = new ConcurrentHashMap<>();

    private ScouredTaint()
    {
    }

    public static void register()
    {
        Corruption.addModifier(player -> slowed(player) ? 1 - RuneBalance.SCOUR_TAINT_SLOW : 1);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SLOWED.clear());
    }

    public static void slow(ServerPlayer player, int ticks)
    {
        SLOWED.merge(player.getUUID(), player.level().getGameTime() + ticks, Math::max);
    }

    public static boolean slowed(ServerPlayer player)
    {
        var until = SLOWED.get(player.getUUID());
        if (until == null)
            return false;
        if (until > player.level().getGameTime())
            return true;
        SLOWED.remove(player.getUUID());
        return false;
    }
}
