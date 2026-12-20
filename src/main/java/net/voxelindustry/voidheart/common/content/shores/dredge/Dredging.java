package net.voxelindustry.voidheart.common.content.shores.dredge;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who has a grapnel out, and which stretches of the drift gave up their catch on which tide. Never saved: a stretch dredged before a restart gives again.
 */
public final class Dredging
{
    private static final Map<UUID, Grapnel> OUT    = new HashMap<>();
    private static final Map<Long, Long>    TAKEN  = new HashMap<>();

    private Dredging()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        OUT.clear();
        TAKEN.clear();
    }

    /** The grapnel a player has out, or null. */
    public static @Nullable Grapnel out(Player player)
    {
        var grapnel = OUT.get(player.getUUID());
        if (grapnel != null && grapnel.isRemoved())
        {
            OUT.remove(player.getUUID());
            return null;
        }
        return grapnel;
    }

    static void cast(Player player, Grapnel grapnel)
    {
        var before = OUT.put(player.getUUID(), grapnel);
        if (before != null && before != grapnel)
            before.discard();
    }

    static void drop(Grapnel grapnel)
    {
        OUT.values().remove(grapnel);
    }

    /** Which tide of the coast's clock it is now. */
    public static long tide(MinecraftServer server, long gameTime)
    {
        return ShoresFlotsam.tide(gameTime + ShoresClocks.get(server).tideShift());
    }

    public static boolean taken(long spot, long tide)
    {
        var at = TAKEN.get(spot);
        return at != null && at == tide;
    }

    public static void take(long spot, long tide)
    {
        TAKEN.put(spot, tide);
    }

    /** Lets every stretch give again, for review. */
    public static void forget()
    {
        TAKEN.clear();
    }
}
