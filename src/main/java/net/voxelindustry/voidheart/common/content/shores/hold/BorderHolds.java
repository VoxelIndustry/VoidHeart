package net.voxelindustry.voidheart.common.content.shores.hold;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.world.shores.ShoresHold;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who may pass each border hold. A toll paid at a hold's box lets its payer by it a while, its herald and its Taken leaving them be; whoever its herald
 * sounds its horn at, strikes one of its guards or walks through its gate without having paid is refused a while, and its Taken fight them. Kept for the
 * server's run alone.
 */
public final class BorderHolds
{
    /** How long a toll lets its payer by, and how long one refused is fought. */
    public static final int PASSAGE = 2 * 60 * 20;
    public static final int REFUSED = 60 * 20;
    private static final int EVERY = 5;

    private record Key(UUID player, int border)
    {
    }

    private static final Map<Key, Long>    PAID    = new HashMap<>();
    private static final Map<Key, Long>    REFUSE  = new HashMap<>();
    /** The side of its wall each player standing at a hold's gate was last on, west -1 or east 1. */
    private static final Map<Key, Integer> SIDES   = new HashMap<>();

    private BorderHolds()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(BorderHolds::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        PAID.clear();
        REFUSE.clear();
        SIDES.clear();
    }

    /** The border nearest an x, 1 to 7 where it has one, which a hold standing there answers for. */
    public static int borderNear(double x)
    {
        return Math.round((float) ((x - ShoresTerrain.WEST) / VoidShores.DOMINION_WIDTH));
    }

    /** The hold nearest an x, if any. */
    public static @Nullable ShoresHold holdNear(ServerLevel level, double x)
    {
        return ShoresPlan.of(level.getSeed()).hold(borderNear(x));
    }

    /** Lets a player by a hold a while. */
    public static void pay(ServerLevel level, Player player, int border)
    {
        var key = new Key(player.getUUID(), border);
        PAID.put(key, level.getGameTime() + PASSAGE);
        REFUSE.remove(key);
    }

    /** Whether a player has paid their way by a hold and may still pass. */
    public static boolean passes(ServerLevel level, Player player, int border)
    {
        var until = PAID.get(new Key(player.getUUID(), border));
        return until != null && level.getGameTime() < until;
    }

    /** Has a hold's Taken fight a player a while, and takes back any toll they paid. */
    public static void refuse(ServerLevel level, Player player, int border)
    {
        var key = new Key(player.getUUID(), border);
        PAID.remove(key);
        REFUSE.put(key, level.getGameTime() + REFUSED);
    }

    /** Whether a hold's Taken fight a player: they were refused there a while ago and haven't paid since. */
    public static boolean refused(ServerLevel level, Player player, int border)
    {
        var until = REFUSE.get(new Key(player.getUUID(), border));
        return until != null && level.getGameTime() < until && !passes(level, player, border);
    }

    /** Forgets what a player paid and was refused at every hold, for review. */
    public static void forget(Player player)
    {
        PAID.keySet().removeIf(key -> key.player().equals(player.getUUID()));
        REFUSE.keySet().removeIf(key -> key.player().equals(player.getUUID()));
        SIDES.keySet().removeIf(key -> key.player().equals(player.getUUID()));
    }

    private static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || level.getGameTime() % EVERY != 0)
            return;
        long now = level.getGameTime();
        PAID.values().removeIf(until -> until <= now);
        REFUSE.values().removeIf(until -> until <= now);
        for (var player : level.players())
        {
            if (player.isSpectator() || player.isCreative())
            {
                // A crossing made while exempt isn't counted against them once they're back in survival
                SIDES.keySet().removeIf(key -> key.player().equals(player.getUUID()));
                continue;
            }
            int border = borderNear(player.getX());
            var key = new Key(player.getUUID(), border);
            var hold = ShoresPlan.of(level.getSeed()).hold(border);
            if (hold == null || !hold.atGate(player.getX(), player.getZ()))
            {
                SIDES.remove(key);
                continue;
            }
            // Through the gate unpaid is refusing the toll
            int side = player.getX() < hold.wall() + 0.5 ? -1 : 1;
            var last = SIDES.put(key, side);
            if (last != null && last != side && !passes(level, player, border))
                refuse(level, player, border);
        }
    }
}
