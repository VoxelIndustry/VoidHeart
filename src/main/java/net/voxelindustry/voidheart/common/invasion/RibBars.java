package net.voxelindustry.voidheart.common.invasion;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a struck rib has left to bear, as a bar over the screen of everyone near its breach: shown by a blow or a cannon's beam, and gone a few seconds
 * after the last, or moments after it falls. Never saved.
 */
public final class RibBars
{
    public static final int SHOWN_TICKS  = 5 * 20;
    public static final int BROKEN_TICKS = 20;
    // How far from its breach's core a rib's bar is seen
    private static final int RADIUS = 64;

    private record Rib(long node, int rib)
    {
    }

    private static final class Bar
    {
        private final ServerBossEvent event = new ServerBossEvent(UUID.randomUUID(), Component.translatable("voidheart.breach.rib"), BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS);
        private final int x, z;
        private long until;

        private Bar(int x, int z)
        {
            this.x = x;
            this.z = z;
        }

        private void showNear(ServerLevel level)
        {
            for (var player : List.copyOf(event.getPlayers()))
                if (player.isRemoved() || !near(player.level(), player.getX(), player.getZ(), level))
                    event.removePlayer(player);
            for (var player : level.players())
                if (near(level, player.getX(), player.getZ(), level))
                    event.addPlayer(player);
        }

        private boolean near(Level at, double playerX, double playerZ, ServerLevel level)
        {
            double dx = playerX - x - 0.5, dz = playerZ - z - 0.5;
            return at == level && dx * dx + dz * dz <= (double) RADIUS * RADIUS;
        }
    }

    private static final Map<Rib, Bar> BARS = new HashMap<>();

    private RibBars()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && !BARS.isEmpty())
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BARS.clear());
    }

    /**
     * Shows how much of its health a rib just struck has left, from 0, fallen, to 1.
     */
    static void show(ServerLevel level, Breach breach, int rib, float left)
    {
        var bar = BARS.computeIfAbsent(new Rib(breach.node(), rib), key -> new Bar(breach.x(), breach.z()));
        bar.event.setProgress(Math.clamp(left, 0, 1));
        bar.until = level.getGameTime() + (left > 0 ? SHOWN_TICKS : BROKEN_TICKS);
        bar.showNear(level);
    }

    private static void tick(ServerLevel level)
    {
        long now = level.getGameTime();
        BARS.values().removeIf(bar ->
        {
            if (now >= bar.until)
            {
                bar.event.removeAllPlayers();
                return true;
            }
            if (now % 20 == 0)
                bar.showNear(level);
            return false;
        });
    }
}
